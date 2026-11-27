package com.example.data.ai

import kotlinx.coroutines.flow.Flow

/**
 * Single abstraction for all AI inference calls in the app.
 *
 * When Firebase AI Logic is enabled, replace [PlaceholderAiRepository] with a
 * Firebase.ai-backed implementation using the same streaming contract.
 */
interface AiRepository {
    val isPreviewMode: Boolean

    fun streamResponse(
        history: List<ChatTurn>,
        prompt: String,
        config: AiGenerationConfig
    ): Flow<AiStreamEvent>
}
