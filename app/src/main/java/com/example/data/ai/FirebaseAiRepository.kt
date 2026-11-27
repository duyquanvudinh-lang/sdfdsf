package com.example.data.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.ThinkingLevel as FirebaseThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.UnknownHostException

private const val TAG = "FirebaseAiRepository"
private const val INFERENCE_TIMEOUT_MS = 60_000L

/**
 * Production implementation of [AiRepository] powered by Firebase AI Logic (`Firebase.ai`).
 * Uses App Check attestation (configured in MainActivity) — no API key required.
 */
class FirebaseAiRepository(
    private val context: Context
) : AiRepository {

    override val isPreviewMode: Boolean = false

    override fun streamResponse(
        history: List<ChatTurn>,
        prompt: String,
        config: AiGenerationConfig
    ): Flow<AiStreamEvent> = flow {
        val trimmedPrompt = prompt.trim()
        if (trimmedPrompt.isEmpty()) return@flow

        if (!isNetworkAvailable()) {
            emit(
                AiStreamEvent.Error(
                    errorType = ChatErrorType.NETWORK,
                    message = "Không có kết nối mạng. Vui lòng kiểm tra Wi-Fi hoặc dữ liệu di động rồi nhấn \"Thử lại\"."
                )
            )
            return@flow
        }

        emit(AiStreamEvent.ThinkingStarted)

        val accumulatedThinking = StringBuilder()
        val accumulatedContent = StringBuilder()

        try {
            // Initialize model lazily at inference time with current settings & system instruction
            val model = buildGenerativeModel(config)
            val sanitizedHistory = sanitizeChatHistory(history)
            val chat = model.startChat(history = sanitizedHistory)

            withTimeout(INFERENCE_TIMEOUT_MS) {
                chat.sendMessageStream(trimmedPrompt).collect { chunk ->
                    val thoughtDelta = chunk.thoughtSummary
                    if (!thoughtDelta.isNullOrEmpty()) {
                        accumulatedThinking.append(thoughtDelta)
                        emit(AiStreamEvent.ThinkingDelta(thoughtDelta))
                    }

                    val textDelta = chunk.text
                    if (!textDelta.isNullOrEmpty()) {
                        accumulatedContent.append(textDelta)
                        emit(AiStreamEvent.ContentDelta(textDelta))
                    }
                }
            }

            if (accumulatedContent.isNotBlank()) {
                emit(
                    AiStreamEvent.Completed(
                        fullContent = accumulatedContent.toString(),
                        fullThinking = accumulatedThinking.toString().takeIf { it.isNotBlank() }
                    )
                )
            } else {
                emit(
                    AiStreamEvent.Error(
                        errorType = ChatErrorType.UNKNOWN,
                        message = "Mô hình không trả về nội dung nào. Vui lòng thử lại."
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out after ${INFERENCE_TIMEOUT_MS}ms", e)
            emit(
                AiStreamEvent.Error(
                    errorType = ChatErrorType.NETWORK,
                    message = "Phản hồi quá thời gian chờ (60 giây). Vui lòng kiểm tra mạng và nhấn \"Thử lại\"."
                )
            )
        } catch (e: CancellationException) {
            // Preserve cooperative coroutine cancellation when user taps "Dừng"
            throw e
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Gemini API quota exceeded", e)
            emit(
                AiStreamEvent.Error(
                    errorType = ChatErrorType.QUOTA,
                    message = "Đã vượt hạn mức sử dụng tạm thời (Quota exceeded). Vui lòng đợi một lát hoặc chọn mô hình khác rồi thử lại."
                )
            )
        } catch (e: PromptBlockedException) {
            Log.e(TAG, "Prompt blocked by safety filters", e)
            emit(
                AiStreamEvent.Error(
                    errorType = ChatErrorType.SAFETY,
                    message = "Câu hỏi của bạn bị chặn bởi bộ lọc an toàn nội dung. Hãy diễn đạt lại rồi thử lại."
                )
            )
        } catch (e: ResponseStoppedException) {
            Log.e(TAG, "Response stopped by safety or finish reason", e)
            emit(
                AiStreamEvent.Error(
                    errorType = ChatErrorType.SAFETY,
                    message = "Phản hồi bị dừng giữa chừng do chính sách an toàn nội dung. Bạn có thể thử diễn đạt lại câu hỏi."
                )
            )
        } catch (e: UnknownHostException) {
            Log.e(TAG, "Network unreachable during Gemini call", e)
            emit(
                AiStreamEvent.Error(
                    errorType = ChatErrorType.NETWORK,
                    message = "Không thể kết nối máy chủ Gemini. Vui lòng kiểm tra kết nối Internet rồi nhấn \"Thử lại\"."
                )
            )
        } catch (e: IOException) {
            Log.e(TAG, "IO failure during Gemini call", e)
            emit(
                AiStreamEvent.Error(
                    errorType = ChatErrorType.NETWORK,
                    message = "Kết nối mạng bị gián đoạn trong khi nhận phản hồi. Vui lòng nhấn \"Thử lại\"."
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            val rawMessage = e.localizedMessage.orEmpty()
            val (errorType, messageVi) = classifyGeneralException(rawMessage)
            emit(AiStreamEvent.Error(errorType = errorType, message = messageVi))
        }
    }

    private fun buildGenerativeModel(config: AiGenerationConfig): GenerativeModel {
        val isHighThinking = config.thinkingLevel == ThinkingLevel.HIGH ||
            config.modelId == AiModel.GEMINI_4_CARBON.modelId

        // Never set maxOutputTokens so high-thinking reasoning responses are not truncated
        val genConfig = generationConfig {
            temperature = config.temperature
            if (isHighThinking) {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = FirebaseThinkingLevel.HIGH
                    includeThoughts = true
                }
            }
        }

        val systemContent = config.systemInstruction
            .trim()
            .takeIf { it.isNotEmpty() }
            ?.let { instruction -> content { text(instruction) } }

        return Firebase.ai.generativeModel(
            modelName = config.modelId,
            generationConfig = genConfig,
            systemInstruction = systemContent
        )
    }

    /**
     * Ensures multi-turn history starts with "user" and alternates cleanly between
     * "user" and "model" turns as required by Gemini chat sessions.
     */
    private fun sanitizeChatHistory(turns: List<ChatTurn>): List<Content> {
        val nonEmpty = turns.filter { it.content.isNotBlank() }
        val firstUserIdx = nonEmpty.indexOfFirst { it.role == "user" }
        if (firstUserIdx == -1) return emptyList()

        val merged = mutableListOf<ChatTurn>()
        for (turn in nonEmpty.subList(firstUserIdx, nonEmpty.size)) {
            val normalizedRole = if (turn.role == "user") "user" else "model"
            val last = merged.lastOrNull()
            if (last != null && last.role == normalizedRole) {
                merged[merged.lastIndex] = last.copy(
                    content = last.content + "\n\n" + turn.content
                )
            } else {
                merged.add(ChatTurn(role = normalizedRole, content = turn.content))
            }
        }

        // Chat history sent to startChat should end on a "model" turn before sendMessageStream(prompt)
        if (merged.lastOrNull()?.role == "user") {
            merged.removeAt(merged.lastIndex)
        }

        return merged.map { turn ->
            content(role = turn.role) { text(turn.content) }
        }
    }

    private fun classifyGeneralException(rawMessage: String): Pair<ChatErrorType, String> {
        val lower = rawMessage.lowercase()
        return when {
            lower.contains("429") || lower.contains("quota") || lower.contains("resource_exhausted") ->
                ChatErrorType.QUOTA to "Đã vượt hạn mức API tạm thời (429). Vui lòng đợi một lát rồi thử lại.\n($rawMessage)"

            lower.contains("safety") || lower.contains("blocked") ->
                ChatErrorType.SAFETY to "Nội dung bị chặn bởi bộ lọc an toàn.\n($rawMessage)"

            lower.contains("unable to resolve host") || lower.contains("timeout") || lower.contains("network") ->
                ChatErrorType.NETWORK to "Lỗi kết nối mạng tới máy chủ AI. Vui lòng kiểm tra kết nối rồi thử lại.\n($rawMessage)"

            else ->
                ChatErrorType.UNKNOWN to (
                    if (rawMessage.isNotBlank()) {
                        "Không thể gọi Gemini API: $rawMessage"
                    } else {
                        "Đã xảy ra lỗi không xác định khi gọi Gemini API. Vui lòng thử lại."
                    }
                    )
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
