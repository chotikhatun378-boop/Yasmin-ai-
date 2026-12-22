package com.example.data.repository

import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.YesminDao
import kotlinx.coroutines.flow.Flow

class ConversationManager(private val dao: YesminDao) {
    val conversations: Flow<List<ConversationEntity>> = dao.observeConversations()

    fun observeMessages(conversationId: Long): Flow<List<ChatMessageEntity>> =
        dao.observeMessages(conversationId)

    suspend fun getMessagesOnce(conversationId: Long): List<ChatMessageEntity> =
        dao.getMessagesOnce(conversationId)

    suspend fun createConversation(initialTitle: String = "New Session"): Long {
        val now = System.currentTimeMillis()
        return dao.insertConversation(
            ConversationEntity(
                title = initialTitle.take(42).ifBlank { "New Session" },
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun addMessage(
        conversationId: Long,
        role: String,
        content: String,
        hasImage: Boolean = false,
        isError: Boolean = false,
        updateTitleIfFirst: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val id = dao.insertMessage(
            ChatMessageEntity(
                conversationId = conversationId,
                role = role,
                content = content,
                hasImageAttachment = hasImage,
                isError = isError,
                timestamp = now
            )
        )
        if (updateTitleIfFirst && role == "user") {
            val cleanTitle = content.replace('\n', ' ').trim().take(38)
            dao.updateConversationMeta(conversationId, cleanTitle.ifBlank { "Voice Session" }, now)
        } else {
            dao.touchConversation(conversationId, now)
        }
        return id
    }

    suspend fun deleteConversation(conversationId: Long) {
        dao.deleteConversation(conversationId)
    }

    suspend fun clearAll() {
        dao.clearAllConversations()
    }
}
