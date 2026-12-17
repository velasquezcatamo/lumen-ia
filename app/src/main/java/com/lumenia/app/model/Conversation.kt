package com.lumenia.app.model

import java.util.UUID

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val conversationId: String,
    val role: MessageRole,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false,
    val errorMessage: String? = null
)

enum class MessageRole(val roleName: String) {
    USER("user"),
    ASSISTANT("assistant"),
    SYSTEM("system");

    companion object {
        fun fromString(value: String): MessageRole {
            return entries.firstOrNull { it.roleName.equals(value, ignoreCase = true) } ?: USER
        }
    }
}

data class Conversation(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val systemPrompt: String? = null,
    val provider: ApiProvider = ApiProvider.GEMINI,
    val model: String = ApiProvider.GEMINI.defaultModel,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class ConversationSummary(
    val id: String,
    val title: String,
    val provider: ApiProvider,
    val model: String,
    val lastMessagePreview: String?,
    val messageCount: Int,
    val updatedAt: Long
)
