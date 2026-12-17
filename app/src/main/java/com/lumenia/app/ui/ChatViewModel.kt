package com.lumenia.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumenia.app.data.AppPreferences
import com.lumenia.app.data.ConversationRepository
import com.lumenia.app.model.ChatMessage
import com.lumenia.app.model.Conversation
import com.lumenia.app.model.ConversationSummary
import com.lumenia.app.model.MessageRole
import com.lumenia.app.network.AiClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.util.UUID

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    val preferences = AppPreferences(application)
    val repository = ConversationRepository(application)
    val aiClient = AiClient()

    private val _currentConversation = MutableStateFlow<Conversation?>(null)
    val currentConversation: StateFlow<Conversation?> = _currentConversation.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _summaries = MutableStateFlow<List<ConversationSummary>>(emptyList())
    val summaries: StateFlow<List<ConversationSummary>> = _summaries.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var activeJob: Job? = null

    init {
        loadSummaries()
        startNewConversation()
    }

    fun loadSummaries() {
        viewModelScope.launch {
            _summaries.value = repository.getAllSummaries()
        }
    }

    fun startNewConversation() {
        val provider = preferences.currentProvider
        val model = preferences.getSelectedModel(provider)
        val newConv = Conversation(
            id = UUID.randomUUID().toString(),
            title = "Nueva Conversación",
            systemPrompt = preferences.defaultSystemPrompt,
            provider = provider,
            model = model
        )
        _currentConversation.value = newConv
        _messages.value = emptyList()
        _errorMessage.value = null
    }

    fun selectConversation(conversationId: String) {
        viewModelScope.launch {
            val conv = repository.getConversation(conversationId) ?: return@launch
            _currentConversation.value = conv
            _messages.value = repository.getMessages(conversationId)
            _errorMessage.value = null
        }
    }

    fun sendMessage(userText: String) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _isGenerating.value) return

        val provider = preferences.currentProvider
        val apiKey = preferences.getApiKey(provider)
        val model = preferences.getSelectedModel(provider)
        val baseUrl = preferences.getBaseUrl(provider)
        val systemPrompt = _currentConversation.value?.systemPrompt ?: preferences.defaultSystemPrompt

        if (apiKey.isBlank()) {
            _errorMessage.value = "Por favor ingresa tu API KEY en la Configuración (⚙) para poder consultar a la IA."
            return
        }

        var conv = _currentConversation.value
        if (conv == null) {
            startNewConversation()
            conv = _currentConversation.value!!
        }

        // If conversation is brand new, persist it and give it a title based on the first prompt
        val currentMsgs = _messages.value
        if (currentMsgs.isEmpty()) {
            val autoTitle = if (trimmed.length > 36) trimmed.take(33) + "..." else trimmed
            conv = conv.copy(
                title = autoTitle,
                provider = provider,
                model = model,
                systemPrompt = systemPrompt
            )
            repository.createConversation(conv)
            _currentConversation.value = conv
        }

        val userMessage = ChatMessage(
            conversationId = conv.id,
            role = MessageRole.USER,
            content = trimmed
        )
        repository.saveMessage(userMessage)

        val assistantMessageId = UUID.randomUUID().toString()
        val initialAssistantMessage = ChatMessage(
            id = assistantMessageId,
            conversationId = conv.id,
            role = MessageRole.ASSISTANT,
            content = "",
            isStreaming = true
        )

        val updatedList = currentMsgs + userMessage + initialAssistantMessage
        _messages.value = updatedList
        _isGenerating.value = true
        _errorMessage.value = null

        activeJob = viewModelScope.launch {
            val streamBuilder = StringBuilder()

            aiClient.streamChat(
                provider = provider,
                apiKey = apiKey,
                model = model,
                baseUrl = baseUrl,
                systemPrompt = systemPrompt,
                history = updatedList.dropLast(1), // Exclude the placeholder assistant message
                userPrompt = trimmed,
                temperature = preferences.temperature
            ).catch { e ->
                _isGenerating.value = false
                val errorMsg = e.message ?: "Ocurrió un error inesperado al procesar la respuesta."
                _errorMessage.value = errorMsg

                val finalAssistantMsg = ChatMessage(
                    id = assistantMessageId,
                    conversationId = conv.id,
                    role = MessageRole.ASSISTANT,
                    content = if (streamBuilder.isNotEmpty()) streamBuilder.toString() else "⚠️ $errorMsg",
                    isStreaming = false,
                    errorMessage = errorMsg
                )
                repository.saveMessage(finalAssistantMsg)
                updateAssistantMessageInList(finalAssistantMsg)
                loadSummaries()
            }.collect { chunk ->
                streamBuilder.append(chunk)
                val currentText = streamBuilder.toString()
                val liveAssistantMsg = ChatMessage(
                    id = assistantMessageId,
                    conversationId = conv.id,
                    role = MessageRole.ASSISTANT,
                    content = currentText,
                    isStreaming = true
                )
                updateAssistantMessageInList(liveAssistantMsg)
            }

            // Completed streaming
            _isGenerating.value = false
            val finalText = streamBuilder.toString().ifEmpty { "(Sin respuesta del modelo)" }
            val completedAssistantMsg = ChatMessage(
                id = assistantMessageId,
                conversationId = conv.id,
                role = MessageRole.ASSISTANT,
                content = finalText,
                isStreaming = false
            )
            repository.saveMessage(completedAssistantMsg)
            updateAssistantMessageInList(completedAssistantMsg)
            loadSummaries()
        }
    }

    private fun updateAssistantMessageInList(msg: ChatMessage) {
        val current = _messages.value.toMutableList()
        val index = current.indexOfFirst { it.id == msg.id }
        if (index != -1) {
            current[index] = msg
            _messages.value = current
        }
    }

    fun stopGenerating() {
        activeJob?.cancel()
        _isGenerating.value = false

        // Mark current streaming message as finished
        val current = _messages.value.toMutableList()
        val lastIdx = current.lastIndex
        if (lastIdx >= 0 && current[lastIdx].isStreaming) {
            val finished = current[lastIdx].copy(isStreaming = false)
            current[lastIdx] = finished
            _messages.value = current
            repository.saveMessage(finished)
        }
        loadSummaries()
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            repository.deleteConversation(id)
            loadSummaries()
            if (_currentConversation.value?.id == id) {
                startNewConversation()
            }
        }
    }

    fun deleteAllConversations() {
        viewModelScope.launch {
            repository.deleteAllConversations()
            loadSummaries()
            startNewConversation()
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }
}
