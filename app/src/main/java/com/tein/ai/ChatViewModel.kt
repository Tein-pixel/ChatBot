package com.tein.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.app.Application
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

data class ChatUiState(
    val chats: List<ChatSession> = emptyList(),
    val currentChatId: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val provider: AiProvider = AiProvider.GEMINI,
    val model: String = AiProvider.GEMINI.defaultModel,
    val mode: ResponseMode = ResponseMode.BALANCED,
    val pendingAttachments: List<ChatAttachment> = emptyList(),
    val isStreaming: Boolean = false,
    val error: String = "",
    val editingMessageId: String = "",
    val hasApiKey: Boolean = false,
    val skills: List<PromptSkill> = emptyList(),
    val activeSkillId: String = "",
    val systemPrompt: String = "",
    val webClientId: String = "",
    val googleName: String = "",
    val googleEmail: String = "",
    val availableModels: List<String> = emptyList(),
    val availableModelsProvider: AiProvider? = null,
    val isLoadingModels: Boolean = false,
    val modelListError: String = ""
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val local = LocalStore(application)
    private val secrets = SecureKeyStore(application)
    private val api = AiProviderClient()
    private val activeChatStreams = mutableSetOf<String>()
    private val invalidatedChatStreams = mutableSetOf<String>()
    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private fun initialState(): ChatUiState {
        val saved = local.getChats()
        val current = saved.firstOrNull()
        val provider = local.getProvider()
        return ChatUiState(
            chats = saved,
            currentChatId = current?.id.orEmpty(),
            messages = current?.messages.orEmpty(),
            provider = provider,
            model = resolveSavedModel(provider),
            mode = local.getMode(),
            hasApiKey = secrets.has(provider),
            skills = local.getSkills(),
            activeSkillId = local.getActiveSkillId(),
            systemPrompt = local.getSystemPrompt(),
            webClientId = local.getWebClientId(),
            googleName = local.getAccountName(),
            googleEmail = local.getAccountEmail(),
            availableModels = provider.models,
            availableModelsProvider = provider
        )
    }

    private fun resolveSavedModel(provider: AiProvider): String {
        val saved = local.getModel().trim()
        val obsoleteIds = setOf(
            "gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash",
            "llama-3.3-70b-versatile", "openrouter/auto",
            "openai/gpt-4o-mini", "google/gemini-2.5-flash"
        )
        val resolved = if (saved.isBlank() || saved in obsoleteIds) provider.defaultModel else saved
        if (resolved != saved) local.setModel(resolved)
        return resolved
    }

    private fun currentSession(): ChatSession =
        _state.value.chats.firstOrNull { it.id == _state.value.currentChatId }
            ?: ChatSession(id = _state.value.currentChatId.ifBlank { UUID.randomUUID().toString() })

    private fun updateChatMessages(chatId: String, messages: List<ChatMessage>) {
        val old = _state.value.chats.firstOrNull { it.id == chatId }
            ?: ChatSession(id = chatId)
        val title = if (old.title == "Percakapan baru") {
            messages.firstOrNull { it.role == "user" }?.content?.take(42)?.ifBlank { old.title } ?: old.title
        } else old.title
        val updated = old.copy(title = title, updatedAt = System.currentTimeMillis(), messages = messages)
        local.saveChat(updated)
        val chats = (listOf(updated) + _state.value.chats.filterNot { it.id == updated.id })
            .sortedByDescending { it.updatedAt }
        val isCurrent = _state.value.currentChatId.isBlank() || _state.value.currentChatId == chatId
        _state.value = if (isCurrent) {
            _state.value.copy(chats = chats, currentChatId = chatId, messages = messages)
        } else {
            _state.value.copy(chats = chats)
        }
    }

    private fun updateMessages(messages: List<ChatMessage>) {
        updateChatMessages(currentSession().id, messages)
    }

    fun newChat() {
        val chat = ChatSession()
        _state.value = _state.value.copy(
            currentChatId = chat.id,
            messages = emptyList(),
            pendingAttachments = emptyList(),
            editingMessageId = "",
            isStreaming = activeChatStreams.contains(chat.id),
            error = ""
        )
    }

    fun loadChat(id: String) {
        val chat = _state.value.chats.firstOrNull { it.id == id } ?: return
        _state.value = _state.value.copy(
            currentChatId = chat.id,
            messages = chat.messages,
            pendingAttachments = emptyList(),
            editingMessageId = "",
            isStreaming = activeChatStreams.contains(chat.id),
            error = ""
        )
    }

    fun deleteChat(id: String) {
        if (activeChatStreams.remove(id)) invalidatedChatStreams.add(id)
        local.deleteChat(id)
        val remaining = _state.value.chats.filterNot { it.id == id }
        val next = remaining.firstOrNull()
        val wasCurrent = _state.value.currentChatId == id
        _state.value = _state.value.copy(
            chats = remaining,
            currentChatId = if (wasCurrent) next?.id.orEmpty() else _state.value.currentChatId,
            messages = if (wasCurrent) next?.messages.orEmpty() else _state.value.messages,
            isStreaming = if (wasCurrent) next?.let { activeChatStreams.contains(it.id) } ?: false else _state.value.isStreaming
        )
    }

    fun setProvider(provider: AiProvider) {
        local.setProvider(provider)
        val model = if (_state.value.provider == provider) _state.value.model else provider.defaultModel
        local.setModel(model)
        _state.value = _state.value.copy(
            provider = provider, model = model, hasApiKey = secrets.has(provider), error = "",
            availableModels = provider.models, availableModelsProvider = provider, modelListError = ""
        )
    }

    fun setModel(value: String) {
        local.setModel(value)
        _state.value = _state.value.copy(model = value.trim())
    }

    fun setMode(value: ResponseMode) {
        local.setMode(value)
        _state.value = _state.value.copy(mode = value)
    }

    fun clearAllChats() {
        invalidatedChatStreams.addAll(activeChatStreams)
        activeChatStreams.clear()
        local.clearChats()
        _state.value = _state.value.copy(
            chats = emptyList(),
            currentChatId = "",
            messages = emptyList(),
            pendingAttachments = emptyList(),
            editingMessageId = "",
            isStreaming = false,
            error = ""
        )
    }

    fun refreshModels(provider: AiProvider, enteredApiKey: String) {
        val key = enteredApiKey.trim().ifBlank { secrets.read(provider).orEmpty() }
        if (key.isBlank()) {
            _state.value = _state.value.copy(modelListError = "Masukkan API Key ${provider.label} terlebih dahulu.")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoadingModels = true, modelListError = "")
            try {
                val models = api.listModels(provider, key)
                _state.value = _state.value.copy(
                    availableModels = models.ifEmpty { provider.models },
                    availableModelsProvider = provider,
                    isLoadingModels = false,
                    modelListError = if (models.isEmpty()) "Provider tidak mengembalikan daftar model; gunakan ID model manual." else ""
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    availableModels = provider.models,
                    availableModelsProvider = provider,
                    isLoadingModels = false,
                    modelListError = e.message ?: "Daftar model gagal dimuat."
                )
            }
        }
    }

    fun saveApiKey(value: String) {
        secrets.save(_state.value.provider, value)
        _state.value = _state.value.copy(hasApiKey = secrets.has(_state.value.provider), error = "")
    }

    fun addAttachment(uri: Uri) {
        viewModelScope.launch {
            try {
                val attachment = withContext(Dispatchers.IO) { readAttachment(uri) }
                _state.value = _state.value.copy(
                    pendingAttachments = _state.value.pendingAttachments + attachment, error = ""
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message ?: "File tidak dapat dibaca.")
            }
        }
    }

    private fun readAttachment(uri: Uri): ChatAttachment {
        val context = getApplication<Application>()
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        var name = "lampiran"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) name = cursor.getString(0) ?: name
        }
        val bytes = resolver.openInputStream(uri)?.use {
            val data = it.readBytes()
            require(data.size <= 12 * 1024 * 1024) { "Ukuran file maksimal 12 MB." }
            data
        } ?: throw IllegalArgumentException("File tidak dapat dibuka.")

        return when {
            mime.startsWith("image/") -> {
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw IllegalArgumentException("Format gambar tidak didukung.")
                val scaled = scaleBitmap(bitmap, 1400)
                val output = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 78, output)
                if (scaled !== bitmap) scaled.recycle()
                bitmap.recycle()
                ChatAttachment(name = name, mimeType = "image/jpeg", base64Data = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP))
            }
            mime == "application/pdf" -> {
                require(bytes.size <= 8 * 1024 * 1024) { "PDF maksimal 8 MB." }
                ChatAttachment(name = name, mimeType = mime, base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP))
            }
            mime.startsWith("text/") || name.substringAfterLast('.', "").lowercase() in
                setOf("txt", "md", "markdown", "json", "csv", "xml", "html", "log", "kt", "java", "js", "py", "yaml", "yml") -> {
                ChatAttachment(name = name, mimeType = mime, textContent = String(bytes, Charsets.UTF_8).take(120_000))
            }
            else -> throw IllegalArgumentException("Format belum didukung. Gunakan gambar, PDF, atau file teks.")
        }
    }

    private fun scaleBitmap(source: Bitmap, maxSize: Int): Bitmap {
        val longest = maxOf(source.width, source.height)
        if (longest <= maxSize) return source
        val scale = maxSize.toFloat() / longest
        return Bitmap.createScaledBitmap(
            source, (source.width * scale).toInt().coerceAtLeast(1),
            (source.height * scale).toInt().coerceAtLeast(1), true
        )
    }

    fun removeAttachment(id: String) {
        _state.value = _state.value.copy(pendingAttachments = _state.value.pendingAttachments.filterNot { it.id == id })
    }

    fun editMessage(message: ChatMessage) {
        _state.value = _state.value.copy(editingMessageId = message.id, pendingAttachments = message.attachments, error = "")
    }

    fun cancelEdit() {
        _state.value = _state.value.copy(editingMessageId = "", pendingAttachments = emptyList())
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        val current = _state.value
        if (current.isStreaming || (text.isBlank() && current.pendingAttachments.isEmpty())) return
        if (!current.hasApiKey) {
            _state.value = current.copy(error = "Masukkan API Key ${current.provider.label} melalui Kelola API & Model.")
            return
        }

        val messages = current.messages.toMutableList()
        val editIndex = messages.indexOfFirst { it.id == current.editingMessageId && it.role == "user" }
        val userMessage = ChatMessage(
            id = if (editIndex >= 0) messages[editIndex].id else UUID.randomUUID().toString(),
            role = "user",
            content = text,
            attachments = current.pendingAttachments
        )
        if (editIndex >= 0) {
            while (messages.size > editIndex) messages.removeAt(messages.lastIndex)
        }
        messages.add(userMessage)
        messages.add(ChatMessage(role = "assistant", content = ""))

        _state.value = current.copy(
            messages = messages,
            pendingAttachments = emptyList(),
            editingMessageId = "",
            isStreaming = true,
            error = ""
        )
        updateMessages(messages)

        // Freeze request data. Navigating to another conversation must not alter this stream.
        val requestState = _state.value
        val targetChatId = requestState.currentChatId
        activeChatStreams.add(targetChatId)
        val requestMessages = messages.dropLast(1)
        val requestProvider = requestState.provider
        val requestModel = requestState.model
        val requestApiKey = secrets.read(requestProvider).orEmpty()
        val skill = requestState.skills.firstOrNull { it.id == requestState.activeSkillId }
        val requestPrompt = buildString {
            append(requestState.systemPrompt)
            if (skill != null) append("\n\nSkill aktif: ").append(skill.name)
                .append("\n").append(skill.instructions)
        }
        val requestMode = requestState.mode
        var streamedMessages = messages.toMutableList()

        viewModelScope.launch {
            try {
                val answer = api.stream(
                    provider = requestProvider,
                    apiKey = requestApiKey,
                    model = requestModel,
                    messages = requestMessages,
                    systemPrompt = requestPrompt,
                    mode = requestMode
                ) { delta ->
                    val index = streamedMessages.indexOfLast { it.role == "assistant" }
                    if (index >= 0) {
                        streamedMessages[index] = streamedMessages[index].copy(
                            content = streamedMessages[index].content + delta
                        )
                        if (targetChatId !in invalidatedChatStreams) {
                            updateChatMessages(targetChatId, streamedMessages)
                        }
                    }
                }

                val finalMessages = streamedMessages.toMutableList()
                val assistantIndex = finalMessages.indexOfLast { it.role == "assistant" }
                if (assistantIndex >= 0) finalMessages[assistantIndex] =
                    finalMessages[assistantIndex].copy(content = answer)
                if (targetChatId !in invalidatedChatStreams) {
                    updateChatMessages(targetChatId, finalMessages)
                }
                activeChatStreams.remove(targetChatId)
                invalidatedChatStreams.remove(targetChatId)
                if (_state.value.currentChatId == targetChatId) {
                    _state.value = _state.value.copy(isStreaming = false, error = "")
                }
            } catch (e: Exception) {
                val finalMessages = streamedMessages.toMutableList()
                val assistantIndex = finalMessages.indexOfLast { it.role == "assistant" }
                if (assistantIndex >= 0 && finalMessages[assistantIndex].content.isBlank()) {
                    finalMessages.removeAt(assistantIndex)
                }
                if (targetChatId !in invalidatedChatStreams) {
                    updateChatMessages(targetChatId, finalMessages)
                }
                activeChatStreams.remove(targetChatId)
                invalidatedChatStreams.remove(targetChatId)
                if (_state.value.currentChatId == targetChatId) {
                    _state.value = _state.value.copy(
                        isStreaming = false,
                        error = e.message ?: "Terjadi kesalahan saat menghubungi AI."
                    )
                }
            }
        }
    }

    fun saveSystemPrompt(value: String) {
        local.setSystemPrompt(value)
        _state.value = _state.value.copy(systemPrompt = value)
    }
    fun saveWebClientId(value: String) {
        local.setWebClientId(value)
        _state.value = _state.value.copy(webClientId = value)
    }
    fun saveSkill(name: String, instructions: String) {
        if (name.isBlank() || instructions.isBlank()) return
        val skill = PromptSkill(name = name.trim(), instructions = instructions.trim())
        local.saveSkill(skill)
        local.setActiveSkillId(skill.id)
        _state.value = _state.value.copy(skills = local.getSkills(), activeSkillId = skill.id)
    }
    fun setActiveSkill(id: String) {
        local.setActiveSkillId(id)
        _state.value = _state.value.copy(activeSkillId = id)
    }
    fun deleteSkill(id: String) {
        local.deleteSkill(id)
        _state.value = _state.value.copy(skills = local.getSkills(), activeSkillId = local.getActiveSkillId())
    }
    fun onGoogleSignedIn(name: String, email: String) {
        local.setGoogleAccount(name, email)
        _state.value = _state.value.copy(googleName = name, googleEmail = email)
    }
    fun googleSignOut() {
        local.clearGoogleAccount()
        _state.value = _state.value.copy(googleName = "", googleEmail = "")
    }
    fun clearError() { _state.value = _state.value.copy(error = "") }
}
