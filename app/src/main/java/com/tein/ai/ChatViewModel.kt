package com.tein.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream


internal fun extractTextFromZip(archiveName: String, bytes: ByteArray): String {
    val textExtensions = setOf(
        "txt", "md", "markdown", "rst", "json", "jsonl", "csv", "tsv", "xml", "html", "htm",
        "css", "scss", "js", "jsx", "ts", "tsx", "kt", "kts", "java", "py", "pyi", "go", "rs",
        "c", "cc", "cpp", "h", "hpp", "cs", "php", "rb", "swift", "dart", "sql", "sh", "bash",
        "zsh", "yaml", "yml", "toml", "ini", "properties", "conf", "log", "env", "gitignore",
        "gradle", "makefile"
    )
    val output = StringBuilder()
    var includedFiles = 0
    var skippedFiles = 0
    var entryCount = 0
    var totalUncompressedBytes = 0L
    val maxCapturedChars = 100_000

    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            if (entry.isDirectory) {
                zip.closeEntry()
                continue
            }
            entryCount++
            require(entryCount <= 500) { "ZIP berisi terlalu banyak file (maksimal 500)." }

            val normalizedName = entry.name.replace('\\', '/')
            val lowerName = normalizedName.substringAfterLast('/').lowercase()
            val extension = lowerName.substringAfterLast('.', "")
            val ignoredDirectories = setOf(
                ".git", ".gradle", ".idea", "node_modules", "build", "dist", "vendor",
                "out", "target", "coverage", "__pycache__", ".dart_tool", ".venv", ".next", "pods"
            )
            val ignoredPath = normalizedName.split('/').any { it.lowercase() in ignoredDirectories }
            val isText = !ignoredPath && (
                extension in textExtensions ||
                    lowerName in setOf("readme", "license", "dockerfile", "makefile", "changelog")
                )
            val captured = ByteArrayOutputStream()
            val buffer = ByteArray(8192)

            while (true) {
                val count = zip.read(buffer)
                if (count < 0) break
                totalUncompressedBytes += count
                require(totalUncompressedBytes <= 40L * 1024 * 1024) {
                    "Isi ZIP terlalu besar untuk dianalisis (maksimal 40 MB setelah diekstrak)."
                }
                if (isText && captured.size() < maxCapturedChars) {
                    val writable = minOf(count, maxCapturedChars - captured.size())
                    captured.write(buffer, 0, writable)
                }
            }

            if (isText && captured.size() > 0) {
                val content = String(captured.toByteArray(), Charsets.UTF_8)
                if (!content.contains('\u0000') && content.any { it.isLetterOrDigit() }) {
                    val available = maxCapturedChars - output.length
                    if (available > 0) {
                        val safeName = normalizedName.replace(Regex("[\\r\\n\\u0000]"), " ").take(140)
                        val block = "\n\n--- File: " + safeName + " ---\n" + content.take(available)
                        output.append(block)
                        includedFiles++
                    } else {
                        skippedFiles++
                    }
                } else {
                    skippedFiles++
                }
            } else if (isText) {
                skippedFiles++
            }
            zip.closeEntry()
            if (output.length >= maxCapturedChars) break
        }
    }

    require(includedFiles > 0) { "ZIP tidak berisi file teks atau kode yang didukung." }
    return buildString {
        append("Arsip ZIP: ").append(archiveName).append('\n')
        append("File teks/kode yang dibaca: ").append(includedFiles).append('\n')
        if (skippedFiles > 0) append("File lain atau isi yang melebihi batas dilewati: ").append(skippedFiles).append('\n')
        append("Isi berikut diekstrak secara lokal agar dapat dibaca model.\n")
        append(output)
    }
}

data class ChatUiState(
    val chats: List<ChatSession> = emptyList(),
    val currentChatId: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val provider: AiProvider = AiProvider.GEMINI,
    val model: String = AiProvider.GEMINI.defaultModel,
    val mode: ResponseMode = ResponseMode.BALANCED,
    val chatFontScale: Float = 1.0f,
    val pendingAttachments: List<ChatAttachment> = emptyList(),
    val isStreaming: Boolean = false,
    val thinkingEnabled: Boolean = false,
    val thinkingStatus: String = "",
    val error: String = "",
    val editingMessageId: String = "",
    val hasApiKey: Boolean = false,
    val skills: List<PromptSkill> = emptyList(),
    val activeSkillId: String = "",
    val systemPrompt: String = "",
    val webClientId: String = "",
    val webSearchEnabled: Boolean = true,
    val googleName: String = "",
    val googleEmail: String = "",
    val availableModels: List<String> = emptyList(),
    val availableModelsProvider: AiProvider? = null,
    val isLoadingModels: Boolean = false,
    val modelListError: String = "",
    val autoFallbackEnabled: Boolean = false,
    val fallbackOrder: List<String> = FallbackTarget.defaults.take(12).map { it.id },
    val configuredProviders: Set<AiProvider> = emptySet(),
    val fallbackNotice: String = ""
)

internal fun shouldPublishStreamUpdate(
    nowMillis: Long,
    lastPublishedAt: Long,
    minIntervalMillis: Long = 75L
): Boolean = lastPublishedAt == 0L || nowMillis - lastPublishedAt >= minIntervalMillis

internal fun fallbackRetryDelayMillis(error: Exception, attempt: Int): Long {
    val multiplier = 1L shl attempt.coerceIn(0, 2)
    return when (error) {
        is ProviderApiException -> when (error.statusCode) {
            429 -> 1_000L * multiplier
            408, 500, 502, 503, 504 -> 500L * multiplier
            else -> 0L
        }
        is java.io.IOException -> 500L * multiplier
        else -> 0L
    }
}

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val local = LocalStore(application)
    private val secrets = SecureKeyStore(application)
    private val api = AiProviderClient()
    // Stream callbacks run on Dispatchers.IO while UI actions run on Main.
    private val activeChatStreams: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val invalidatedChatStreams: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private var modelRefreshGeneration = 0
    // Drafts stay in the ViewModel instead of SavedState Bundle to avoid oversized
    // Activity state when a user is composing a large code prompt.
    private val draftsByChatId = mutableMapOf<String, String>()
    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    init {
        val savedState = _state.value
        if (savedState.provider == AiProvider.NANOGPT && savedState.hasApiKey) {
            refreshModels(AiProvider.NANOGPT, "")
        }
    }

    private fun initialState(): ChatUiState {
        // Keep persisted conversations in history, but always start a fresh,
        // empty composer when the app/process is opened again.
        val saved = local.getChats()
        // Free-tier eligibility controls fallback routing, not the user's selected primary provider.
        val provider = local.getProvider()
        return ChatUiState(
            chats = saved,
            currentChatId = "",
            messages = emptyList(),
            provider = provider,
            model = resolveSavedModel(provider),
            mode = local.getMode(),
            chatFontScale = local.getChatFontScale(),
            hasApiKey = secrets.has(provider),
            autoFallbackEnabled = local.isAutoFallbackEnabled(),
            fallbackOrder = local.getFallbackOrder(),
            configuredProviders = AiProvider.entries.filter { secrets.has(it) }.toSet(),
            skills = local.getSkills(),
            activeSkillId = local.getActiveSkillId(),
            systemPrompt = local.getSystemPrompt(),
            webClientId = local.getWebClientId(),
            webSearchEnabled = local.isWebSearchEnabled(),
            googleName = local.getAccountName(),
            googleEmail = local.getAccountEmail(),
            availableModels = provider.models,
            availableModelsProvider = provider
        )
    }

    private fun resolveSavedModel(provider: AiProvider): String {
        val saved = local.getModel().trim()
        // Preserve provider model IDs even when they are not in the built-in display list:
        // the live catalog and manual model entry can legitimately expose newer/custom IDs.
        val resolved = when {
            saved.isBlank() -> provider.defaultModel
            provider == AiProvider.OPENROUTER &&
                saved == "deepseek/deepseek-v4.1-flash-1017:free" -> "openrouter/free"
            else -> saved
        }
        if (resolved != saved) local.setModel(resolved)
        return resolved
    }

    fun getDraft(chatId: String): String = draftsByChatId[chatId].orEmpty()

    fun saveDraft(chatId: String, value: String) {
        if (value.isEmpty()) draftsByChatId.remove(chatId)
        else draftsByChatId[chatId] = value
    }

    private fun currentSession(): ChatSession =
        _state.value.chats.firstOrNull { it.id == _state.value.currentChatId }
            ?: ChatSession(id = _state.value.currentChatId.ifBlank { UUID.randomUUID().toString() })

    private fun updateChatMessages(chatId: String, messages: List<ChatMessage>, persist: Boolean = true) {
        val old = _state.value.chats.firstOrNull { it.id == chatId }
            ?: ChatSession(id = chatId)
        val title = if (old.title == "Percakapan baru") {
            messages.firstOrNull { it.role == "user" }?.content?.take(42)?.ifBlank { old.title } ?: old.title
        } else old.title
        val updated = old.copy(title = title, updatedAt = System.currentTimeMillis(), messages = messages)
        if (persist) local.saveChat(updated)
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
            fallbackNotice = "",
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
            fallbackNotice = "",
            error = ""
        )
    }

    fun deleteChat(id: String) {
        if (activeChatStreams.remove(id)) invalidatedChatStreams.add(id)
        draftsByChatId.remove(id)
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
            availableModels = provider.models, availableModelsProvider = provider, modelListError = "",
            fallbackNotice = ""
        )
        if (provider == AiProvider.NANOGPT && secrets.has(provider)) {
            refreshModels(provider, "")
        }
    }

    fun setModel(value: String) {
        local.setModel(value)
        _state.value = _state.value.copy(model = value.trim(), fallbackNotice = "")
    }

    fun setMode(value: ResponseMode) {
        local.setMode(value)
        // An explicit menu selection takes precedence over the temporary Thinking override.
        _state.value = _state.value.copy(mode = value, thinkingEnabled = false, thinkingStatus = "")
    }

    fun setChatFontScale(value: Float) {
        val normalized = normalizeChatFontScale(value)
        local.setChatFontScale(normalized)
        _state.value = _state.value.copy(chatFontScale = normalized)
    }

    fun setThinkingEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(thinkingEnabled = enabled, thinkingStatus = "")
    }

    fun setAutoFallbackEnabled(enabled: Boolean) {
        local.setAutoFallbackEnabled(enabled)
        _state.value = _state.value.copy(autoFallbackEnabled = enabled, fallbackNotice = "")
    }

    fun moveFallbackTarget(fromIndex: Int, toIndex: Int) {
        val current = _state.value.fallbackOrder
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val mutable = current.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        local.setFallbackOrder(mutable)
        _state.value = _state.value.copy(fallbackOrder = local.getFallbackOrder())
    }

    fun selectFallbackTarget(index: Int, targetId: String) {
        val current = _state.value.fallbackOrder
        if (index !in current.indices || FallbackTarget.defaults.none { it.id == targetId }) return
        if (current.withIndex().any { (slot, id) -> slot != index && id == targetId }) return
        val updated = current.toMutableList().apply { this[index] = targetId }
        local.setFallbackOrder(updated)
        _state.value = _state.value.copy(fallbackOrder = local.getFallbackOrder(), fallbackNotice = "")
    }

    fun clearAllChats() {
        invalidatedChatStreams.addAll(activeChatStreams)
        activeChatStreams.clear()
        draftsByChatId.clear()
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

    suspend fun exportChatsJson(): String = withContext(Dispatchers.IO) {
        local.exportChatsJson(_state.value.chats)
    }

    suspend fun importChatsJson(raw: String): Int {
        check(activeChatStreams.isEmpty()) {
            "Selesaikan respons yang sedang berjalan sebelum mengimpor backup."
        }
        val result = withContext(Dispatchers.IO) {
            val count = local.importChatsJson(raw)
            count to local.getChats()
        }
        val chats = result.second
        draftsByChatId.clear()
        val current = chats.firstOrNull()
        _state.value = _state.value.copy(
            chats = chats,
            currentChatId = current?.id.orEmpty(),
            messages = current?.messages.orEmpty(),
            pendingAttachments = emptyList(),
            editingMessageId = "",
            isStreaming = false,
            fallbackNotice = "",
            error = ""
        )
        return result.first
    }

    fun refreshModels(provider: AiProvider, enteredApiKey: String) {
        val requestGeneration = ++modelRefreshGeneration
        val key = enteredApiKey.trim().ifBlank { secrets.read(provider).orEmpty() }
        if (key.isBlank()) {
            _state.value = _state.value.copy(
                isLoadingModels = false,
                modelListError = "Masukkan API Key ${provider.label} terlebih dahulu."
            )
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoadingModels = true, modelListError = "")
            try {
                val models = api.listModels(provider, key)
                if (requestGeneration != modelRefreshGeneration) return@launch
                val retainedModels = if (_state.value.availableModelsProvider == provider) {
                    _state.value.availableModels
                } else {
                    provider.models
                }
                val selectedModel = if (
                    provider == AiProvider.NANOGPT &&
                    _state.value.provider == AiProvider.NANOGPT &&
                    models.isNotEmpty() &&
                    _state.value.model !in models
                ) models.first() else _state.value.model
                if (provider == AiProvider.NANOGPT && selectedModel != _state.value.model) {
                    local.setModel(selectedModel)
                }
                _state.value = _state.value.copy(
                    model = selectedModel,
                    availableModels = models.ifEmpty { retainedModels.ifEmpty { provider.models } },
                    availableModelsProvider = provider,
                    isLoadingModels = false,
                    modelListError = if (models.isEmpty()) "Belum ada model subscription yang cocok; periksa akun Pro dan daftar model di Nano-GPT." else ""
                )
            } catch (e: Exception) {
                if (requestGeneration != modelRefreshGeneration) return@launch
                val retainedModels = if (
                    _state.value.availableModelsProvider == provider && _state.value.availableModels.isNotEmpty()
                ) _state.value.availableModels else provider.models
                _state.value = _state.value.copy(
                    availableModels = retainedModels,
                    availableModelsProvider = provider,
                    isLoadingModels = false,
                    modelListError = e.message ?: "Daftar model gagal dimuat; daftar terakhir dipertahankan."
                )
            }
        }
    }

    fun saveApiKey(value: String) {
        val provider = _state.value.provider
        secrets.save(provider, value)
        _state.value = _state.value.copy(
            hasApiKey = secrets.has(provider),
            configuredProviders = AiProvider.entries.filter { secrets.has(it) }.toSet(),
            error = ""
        )
        if (provider == AiProvider.NANOGPT && value.isNotBlank()) {
            refreshModels(provider, "")
        }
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
        val extension = name.substringAfterLast('.', "").lowercase()
        val isZip = extension == "zip" ||
            mime.equals("application/zip", true) ||
            mime.equals("application/x-zip-compressed", true)
        // Stream with a hard cap before allocation to avoid large/untrusted file OOMs.
        val maxBytes = when {
            mime == "application/pdf" -> 8 * 1024 * 1024
            isZip -> 16 * 1024 * 1024
            else -> 12 * 1024 * 1024
        }
        val limitMessage = when {
            mime == "application/pdf" -> "PDF maksimal 8 MB."
            isZip -> "ZIP maksimal 16 MB."
            else -> "Ukuran file maksimal 12 MB."
        }
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream(minOf(maxBytes, 8192))
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= maxBytes) { limitMessage }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: throw IllegalArgumentException("File tidak dapat dibuka.")

        return when {
            isZip -> ChatAttachment(
                name = name,
                mimeType = "application/zip",
                textContent = extractTextFromZip(name, bytes)
            )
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
            mime.startsWith("text/") || extension in setOf(
                "txt", "md", "markdown", "json", "jsonl", "csv", "tsv", "xml", "html", "htm",
                "log", "kt", "kts", "java", "js", "jsx", "ts", "tsx", "py", "yaml", "yml",
                "toml", "sql", "sh", "css", "gradle", "properties", "dart", "go", "rs"
            ) -> {
                ChatAttachment(name = name, mimeType = mime, textContent = String(bytes, Charsets.UTF_8).take(120_000))
            }
            else -> throw IllegalArgumentException("Format belum didukung. Gunakan gambar, PDF, ZIP, atau file teks.")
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

    fun sendMessage(rawText: String): Boolean {
        // Preserve leading indentation and internal/trailing line breaks in prompts and code.
        val text = rawText.trimEnd()
        val current = _state.value
        if (current.isStreaming || (text.isBlank() && current.pendingAttachments.isEmpty())) return false
        if (current.provider == AiProvider.NANOGPT &&
            (current.availableModelsProvider != AiProvider.NANOGPT ||
                current.availableModels.isEmpty() ||
                current.model !in current.availableModels)
        ) {
            _state.value = current.copy(
                error = "Perbarui katalog Nano-GPT terlebih dahulu. Hanya model yang masuk kuota Pro yang dapat dipilih."
            )
            return false
        }

        val primaryKey = secrets.read(current.provider).orEmpty()
        val fallbackTargets = if (current.autoFallbackEnabled) {
            current.fallbackOrder.mapNotNull { id ->
                val parts = id.split("|", limit = 2)
                if (parts.size != 2) return@mapNotNull null
                val provider = AiProvider.fromId(parts[0])
                if (!provider.freeFallbackAllowed) return@mapNotNull null
                val key = secrets.read(provider).orEmpty()
                if (key.isBlank()) return@mapNotNull null
                val target = FallbackTarget.defaults.firstOrNull { it.id == id } ?: return@mapNotNull null
                Triple(provider, parts[1], key) to target
            }
        } else emptyList()

        if (primaryKey.isBlank() && fallbackTargets.isEmpty()) {
            _state.value = current.copy(error = "Masukkan API Key ${current.provider.label} atau simpan API Key provider cadangan untuk Auto Fallback.")
            return false
        }

        val requestMode = effectiveRequestMode(current.mode, current.thinkingEnabled)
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
            thinkingStatus = if (requestMode == ResponseMode.DEEP) "Berpikir…" else "Menjawab…",
            fallbackNotice = "",
            error = ""
        )
        updateMessages(messages)

        val requestState = _state.value
        val targetChatId = requestState.currentChatId
        activeChatStreams.add(targetChatId)
        val requestMessages = ContextWindowManager.select(messages.dropLast(1))
        val skill = requestState.skills.firstOrNull { it.id == requestState.activeSkillId }
        val requestPrompt = buildString {
            append(requestState.systemPrompt)
            if (skill != null) append("\n\nSkill aktif: ").append(skill.name)
                .append("\n").append(skill.instructions)
        }
        val primaryProvider = requestState.provider
        val primaryModel = requestState.model
        val candidates = mutableListOf<Triple<AiProvider, String, String>>()
        if (primaryKey.isNotBlank()) candidates.add(Triple(primaryProvider, primaryModel, primaryKey))
        fallbackTargets.forEach { (route, _) ->
            if (candidates.none { it.first == route.first && it.second == route.second }) {
                candidates.add(route)
            }
        }

        var streamedMessages = messages.toMutableList()
        var lastPersistAt = 0L
        var lastUiUpdateAt = 0L
        viewModelScope.launch {
            val failedProviders = mutableSetOf<AiProvider>()
            val attempted = mutableListOf<String>()
            val accumulated = StringBuilder()
            var lastFailure: Exception? = null
            var fallbackBackoffAttempt = 0
            var completed = false
            var successfulProvider: AiProvider? = null
            var successfulModel = ""

            candidateLoop@ for ((index, candidate) in candidates.withIndex()) {
                val (provider, model, key) = candidate
                if (provider in failedProviders) continue
                val candidateTitle = FallbackTarget.defaults.firstOrNull {
                    it.provider == provider && it.model == model
                }?.title ?: "${provider.label} · $model"
                attempted.add(candidateTitle)

                val isPrimary = provider == primaryProvider && model == primaryModel
                if (!isPrimary && requestState.autoFallbackEnabled && _state.value.currentChatId == targetChatId) {
                    _state.value = _state.value.copy(fallbackNotice = "Auto Fallback aktif · beralih ke $candidateTitle")
                }

                var candidateMessages = if (accumulated.isEmpty()) {
                    requestMessages
                } else {
                    requestMessages + listOf(
                        ChatMessage(role = "assistant", content = accumulated.toString()),
                        ChatMessage(
                            role = "user",
                            content = "Lanjutkan tepat dari akhir jawaban sebelumnya. Jangan mengulang bagian yang sudah ada. Selesaikan kode, tabel, atau struktur yang sedang terbuka dan teruskan hingga jawaban benar-benar selesai."
                        )
                    )
                }
                var continuationCount = 0
                var candidateFinished = false

                while (!candidateFinished) {
                    try {
                        api.stream(
                            provider = provider,
                            apiKey = key,
                            model = model,
                            messages = candidateMessages,
                            systemPrompt = requestPrompt,
                            mode = requestMode,
                            webSearchEnabled = requestState.webSearchEnabled
                        ) { delta ->
                            accumulated.append(delta)
                            val assistantIndex = streamedMessages.indexOfLast { it.role == "assistant" }
                            if (assistantIndex >= 0) {
                                streamedMessages[assistantIndex] = streamedMessages[assistantIndex].copy(
                                    content = accumulated.toString()
                                )
                                if (targetChatId !in invalidatedChatStreams) {
                                    val now = SystemClock.elapsedRealtime()
                                    val persistNow = now - lastPersistAt >= 650L
                                    val publishUi = shouldPublishStreamUpdate(now, lastUiUpdateAt)
                                    // Limit recomposition frequency while keeping persistence on its own cadence.
                                    if (publishUi || persistNow) {
                                        updateChatMessages(targetChatId, streamedMessages, persist = persistNow)
                                        lastUiUpdateAt = now
                                        if (persistNow) lastPersistAt = now
                                    }
                                }
                            }
                        }

                        completed = true
                        successfulProvider = provider
                        successfulModel = model
                        candidateFinished = true
                    } catch (e: Exception) {
                        lastFailure = e
                        if (e is OutputLimitException && accumulated.isNotBlank() && continuationCount < 3) {
                            continuationCount++
                            candidateMessages = requestMessages + listOf(
                                ChatMessage(role = "assistant", content = accumulated.toString()),
                                ChatMessage(
                                    role = "user",
                                    content = "Teruskan persis dari titik terakhir tanpa mengulang teks atau kode sebelumnya. Pertahankan format dan selesaikan semua bagian yang belum selesai."
                                )
                            )
                            continue
                        }

                        candidateFinished = true
                        if (!requestState.autoFallbackEnabled || !isFallbackEligible(e)) {
                            break@candidateLoop
                        }
                        if (e is ProviderApiException && e.statusCode in setOf(401, 402, 403)) {
                            failedProviders.add(provider)
                        }
                        if (index < candidates.lastIndex) {
                            val fallbackDelay = fallbackRetryDelayMillis(e, fallbackBackoffAttempt)
                            if (fallbackDelay > 0L) {
                                delay(fallbackDelay)
                                fallbackBackoffAttempt++
                            }
                        }
                    }
                }

                if (completed) break@candidateLoop
            }

            val wasInvalidated = invalidatedChatStreams.remove(targetChatId)
            activeChatStreams.remove(targetChatId)
            if (!wasInvalidated) {
                val finalMessages = streamedMessages.toMutableList()
                val assistantIndex = finalMessages.indexOfLast { it.role == "assistant" }
                if (assistantIndex >= 0 && accumulated.isEmpty() && !completed) {
                    finalMessages.removeAt(assistantIndex)
                } else if (assistantIndex >= 0 && accumulated.isNotEmpty()) {
                    finalMessages[assistantIndex] = finalMessages[assistantIndex].copy(content = accumulated.toString())
                }
                updateChatMessages(targetChatId, finalMessages)

                var activatedFallbackTitle = ""
                val routeProvider = successfulProvider
                if (completed && routeProvider != null) {
                    val routeChanged = routeProvider != primaryProvider || successfulModel != primaryModel
                    val userSelectionUnchanged = _state.value.provider == primaryProvider &&
                        _state.value.model == primaryModel
                    if (routeChanged && userSelectionUnchanged) {
                        // Persist the model that recovered this request as the new active model.
                        // The next message starts there instead of repeating the known-failing route.
                        local.setProvider(routeProvider)
                        local.setModel(successfulModel)
                        val retainedCatalog = if (_state.value.availableModelsProvider == routeProvider) {
                            _state.value.availableModels
                        } else {
                            routeProvider.models
                        }
                        _state.value = _state.value.copy(
                            provider = routeProvider,
                            model = successfulModel,
                            hasApiKey = secrets.has(routeProvider),
                            availableModels = retainedCatalog,
                            availableModelsProvider = routeProvider
                        )
                        activatedFallbackTitle = FallbackTarget.defaults.firstOrNull {
                            it.provider == routeProvider && it.model == successfulModel
                        }?.title ?: "${routeProvider.label} · $successfulModel"
                    }
                }

                if (_state.value.currentChatId == targetChatId) {
                    val failureStatus = (lastFailure as? ProviderApiException)?.statusCode
                    val message = when {
                        completed -> ""
                        accumulated.isNotEmpty() -> "Respons terhenti. Bagian yang sudah diterima tetap disimpan."
                        lastFailure is OutputLimitException -> "Batas panjang model tercapai. Coba gunakan model lain."
                        failureStatus == 401 || failureStatus == 403 ->
                            "API Key ditolak. Periksa API Key provider."
                        failureStatus == 402 -> "Kuota atau saldo provider tidak mencukupi."
                        failureStatus == 404 -> "Model tidak ditemukan. Pilih model lain."
                        failureStatus == 413 -> "Lampiran atau konteks terlalu besar."
                        failureStatus == 429 -> "Provider membatasi permintaan. Coba lagi sebentar."
                        failureStatus != null && failureStatus in 500..599 ->
                            "Provider sedang mengalami gangguan. Coba lagi."
                        lastFailure is java.io.IOException ->
                            "Koneksi ke provider terputus. Periksa internet lalu coba lagi."
                        else -> "Permintaan gagal. Periksa koneksi dan pengaturan API."
                    }
                    _state.value = _state.value.copy(
                        isStreaming = false,
                        thinkingStatus = "",
                        fallbackNotice = when {
                            activatedFallbackTitle.isNotBlank() ->
                                "Model aktif disimpan: $activatedFallbackTitle · pesan berikutnya langsung memakai model ini."
                            completed && attempted.size > 1 ->
                                "Jawaban dilanjutkan oleh ${attempted.last()}."
                            else -> _state.value.fallbackNotice
                        },
                        error = message
                    )
                }
            } else {
                activeChatStreams.remove(targetChatId)
            }
        }
        return true
    }

    private fun isFallbackEligible(error: Exception): Boolean {
        if (error is ProviderApiException) {
            return when (error.statusCode) {
                400 -> {
                    val body = error.responseBody.lowercase()
                    body.contains("context") || body.contains("token limit") ||
                        body.contains("maximum prompt") || body.contains("too many tokens")
                }
                401, 402, 403, 404, 408, 413, 429, 500, 502, 503, 504 -> true
                else -> false
            }
        }
        return error is java.io.IOException ||
            error is java.net.SocketTimeoutException ||
            error is java.net.ConnectException
    }

    fun saveSystemPrompt(value: String) {
        local.setSystemPrompt(value)
        _state.value = _state.value.copy(systemPrompt = value)
    }
    fun saveWebClientId(value: String) {
        local.setWebClientId(value)
        _state.value = _state.value.copy(webClientId = value)
    }

    fun setWebSearchEnabled(value: Boolean) {
        local.setWebSearchEnabled(value)
        _state.value = _state.value.copy(webSearchEnabled = value)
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
