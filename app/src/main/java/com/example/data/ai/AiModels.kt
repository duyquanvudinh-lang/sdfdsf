package com.example.data.ai

enum class AiModel(
    val modelId: String,
    val displayName: String,
    val shortBadge: String,
    val descriptionVi: String
) {
    GEMINI_3_8_FLASH(
        modelId = "gemini-3.8-flash",
        displayName = "Gemini 3.8 Flash",
        shortBadge = "3.8 Flash",
        descriptionVi = "Mặc định · Toàn diện, phản hồi nhanh cho hầu hết tác vụ"
    ),
    GEMINI_3_5_FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        displayName = "Gemini 3.5 Flash-Lite",
        shortBadge = "3.5 Lite",
        descriptionVi = "Siêu nhanh · Tối ưu độ trễ thấp cho hỏi đáp gọn nhẹ"
    ),
    GEMINI_4_CARBON(
        modelId = "gemini-4-carbon",
        displayName = "Gemini 4 Carbon",
        shortBadge = "4 Carbon",
        descriptionVi = "Suy luận nâng cao (ThinkingLevel.HIGH) cho bài toán phức tạp"
    );

    companion object {
        fun fromId(id: String?): AiModel =
            entries.firstOrNull { it.modelId == id } ?: GEMINI_3_8_FLASH
    }
}

enum class ThinkingLevel {
    LOW,
    MEDIUM,
    HIGH
}

/**
 * Unified generation configuration passed to [AiRepository].
 * Note: Intentionally omits maxOutputTokens so high-thinking reasoning responses
 * are never artificially truncated.
 */
data class AiGenerationConfig(
    val modelId: String,
    val systemInstruction: String,
    val temperature: Float,
    val thinkingLevel: ThinkingLevel? = null
)

data class ChatTurn(
    val role: String, // "user" or "model"
    val content: String
)

enum class ChatErrorType(val titleVi: String) {
    NETWORK("Mất kết nối mạng"),
    QUOTA("Vượt hạn mức sử dụng"),
    SAFETY("Nội dung bị chặn"),
    UNKNOWN("Đã xảy ra lỗi")
}

sealed interface AiStreamEvent {
    data object ThinkingStarted : AiStreamEvent
    data class ThinkingDelta(val text: String) : AiStreamEvent
    data class ContentDelta(val text: String) : AiStreamEvent
    data class Completed(
        val fullContent: String,
        val fullThinking: String?
    ) : AiStreamEvent
    data class Error(
        val errorType: ChatErrorType,
        val message: String
    ) : AiStreamEvent
}
