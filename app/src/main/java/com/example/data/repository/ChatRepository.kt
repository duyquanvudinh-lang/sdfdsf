package com.example.data.repository

import com.example.data.local.ChatDao
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ChatRepository(private val chatDao: ChatDao) {

    fun observeConversations(): Flow<List<ConversationEntity>> = chatDao.observeConversations()

    fun observeMessages(conversationId: String): Flow<List<MessageEntity>> =
        chatDao.observeMessages(conversationId)

    suspend fun getMessagesOnce(conversationId: String): List<MessageEntity> =
        chatDao.getMessagesOnce(conversationId)

    suspend fun createConversation(initialTitle: String = "Cuộc trò chuyện mới"): ConversationEntity {
        val now = System.currentTimeMillis()
        val entity = ConversationEntity(
            id = UUID.randomUUID().toString(),
            title = initialTitle,
            createdAt = now,
            updatedAt = now,
            isAutoTitled = false
        )
        chatDao.upsertConversation(entity)
        return entity
    }

    suspend fun renameConversation(
        conversationId: String,
        newTitle: String,
        isAutoTitled: Boolean = false
    ) {
        val cleaned = newTitle.trim().ifBlank { "Cuộc trò chuyện mới" }
        chatDao.renameConversation(
            conversationId = conversationId,
            newTitle = cleaned,
            isAutoTitled = isAutoTitled,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun autoTitleIfNeeded(conversationId: String, firstUserMessage: String) {
        val existing = chatDao.getConversationById(conversationId) ?: return
        if (!existing.isAutoTitled && existing.title == "Cuộc trò chuyện mới") {
            val generatedTitle = buildAutoTitle(firstUserMessage)
            chatDao.renameConversation(
                conversationId = conversationId,
                newTitle = generatedTitle,
                isAutoTitled = true,
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    suspend fun saveMessage(message: MessageEntity) {
        chatDao.upsertMessage(message)
        chatDao.touchConversation(message.conversationId, message.timestamp)
    }

    suspend fun deleteMessage(messageId: String) {
        chatDao.deleteMessageById(messageId)
    }

    suspend fun deleteConversation(conversationId: String) {
        chatDao.deleteConversation(conversationId)
    }

    suspend fun clearAllHistory() {
        chatDao.deleteAllConversations()
    }

    private fun buildAutoTitle(message: String): String {
        val singleLine = message.replace(Regex("\\s+"), " ").trim()
        return if (singleLine.length <= 42) {
            singleLine
        } else {
            singleLine.take(41).trimEnd() + "…"
        }
    }
}
