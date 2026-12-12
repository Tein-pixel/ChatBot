package com.tein.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("tein_ai_local", Context.MODE_PRIVATE)

    fun getProvider() = AiProvider.fromId(prefs.getString("provider", "gemini") ?: "gemini")
    fun setProvider(value: AiProvider) { prefs.edit().putString("provider", value.id).apply() }
    fun getModel() = prefs.getString("model", getProvider().defaultModel) ?: getProvider().defaultModel
    fun setModel(value: String) { prefs.edit().putString("model", value.trim()).apply() }
    fun isAutoFallbackEnabled() = prefs.getBoolean("auto_fallback_enabled", false)
    fun setAutoFallbackEnabled(value: Boolean) {
        prefs.edit().putBoolean("auto_fallback_enabled", value).apply()
    }

    fun getFallbackOrder(): List<String> {
        val stored = prefs.getString("auto_fallback_order", null) ?: return FallbackTarget.defaults.take(12).map { it.id }
        return try {
            val array = JSONArray(stored)
            val ids = (0 until array.length()).map { array.optString(it) }
            val validIds = FallbackTarget.defaults.map { it.id }
            (ids.filter { it in validIds } + validIds.filterNot { it in ids }).distinct().take(12)
        } catch (_: Exception) {
            FallbackTarget.defaults.take(12).map { it.id }
        }
    }

    fun setFallbackOrder(value: List<String>) {
        val validIds = FallbackTarget.defaults.map { it.id }
        val normalized = (value.filter { it in validIds } + validIds.filterNot { it in value }).distinct().take(12)
        val array = JSONArray()
        normalized.forEach { array.put(it) }
        prefs.edit().putString("auto_fallback_order", array.toString()).apply()
    }

    fun getMode() = ResponseMode.fromId(prefs.getString("mode", "balanced") ?: "balanced")
    fun setMode(value: ResponseMode) { prefs.edit().putString("mode", value.id).apply() }
    fun getChatFontScale(): Float =
        normalizeChatFontScale(prefs.getFloat("chat_font_scale", 1.0f))
    fun setChatFontScale(value: Float) {
        prefs.edit().putFloat("chat_font_scale", normalizeChatFontScale(value)).apply()
    }
    fun getSystemPrompt() = prefs.getString("system_prompt", "") ?: ""
    fun setSystemPrompt(value: String) { prefs.edit().putString("system_prompt", value).apply() }
    fun getWebClientId() = prefs.getString("google_web_client_id", "") ?: ""
    fun setWebClientId(value: String) { prefs.edit().putString("google_web_client_id", value.trim()).apply() }

    fun isWebSearchEnabled(): Boolean = prefs.getBoolean("web_search_enabled", true)
    fun setWebSearchEnabled(value: Boolean) {
        prefs.edit().putBoolean("web_search_enabled", value).apply()
    }
    fun getAccountName() = prefs.getString("google_name", "") ?: ""
    fun getAccountEmail() = prefs.getString("google_email", "") ?: ""

    fun setGoogleAccount(name: String, email: String) {
        prefs.edit().putString("google_name", name).putString("google_email", email).apply()
    }
    fun clearGoogleAccount() { prefs.edit().remove("google_name").remove("google_email").apply() }

    fun getSkills(): List<PromptSkill> {
        if (!prefs.contains("skills")) {
            return listOf(
                PromptSkill(
                    id = "builtin-gemini-api-engineer",
                    name = "Gemini API Engineer",
                    instructions = "Bantu merancang integrasi Gemini dengan API key milik pengguna. Gunakan daftar model hasil refresh dan dokumentasi resmi terbaru; jangan menebak model atau kemampuan. Perhatikan streaming, multi-turn context, multimodal input, validasi respons, penanganan kuota, privasi data, dan error yang dapat dipahami pengguna. Jelaskan bila suatu fitur belum didukung."
                ),
                PromptSkill(
                    id = "builtin-android-kotlin-reviewer",
                    name = "Android Kotlin Reviewer",
                    instructions = "Tinjau kode Kotlin dan Jetpack Compose secara teliti. Pertahankan fitur yang sudah ada, cari penyebab bug dari log dan alur state, periksa coroutine lifecycle, permission, kompatibilitas Android, keamanan penyimpanan, dan aksesibilitas. Berikan perubahan minimal yang bisa diuji."
                ),
                PromptSkill(
                    id = "builtin-study-tutor",
                    name = "Study Tutor",
                    instructions = "Jelaskan materi dengan bahasa yang mudah dipahami, runtut, dan tidak bertele-tele. Gunakan contoh sederhana, tanyakan satu pertanyaan latihan bila membantu, dan bedakan fakta yang diketahui dari hal yang belum pasti."
                )
            )
        }
        return try {
            val array = JSONArray(prefs.getString("skills", "[]") ?: "[]")
            (0 until array.length()).mapNotNull { i ->
                array.optJSONObject(i)?.let {
                    PromptSkill(it.optString("id"), it.optString("name"), it.optString("instructions"))
                }
            }
        } catch (_: Exception) { emptyList() }
    }

    fun saveSkill(skill: PromptSkill) {
        val array = JSONArray()
        (getSkills().filterNot { it.id == skill.id } + skill).forEach {
            array.put(JSONObject().put("id", it.id).put("name", it.name).put("instructions", it.instructions))
        }
        prefs.edit().putString("skills", array.toString()).apply()
    }

    fun deleteSkill(id: String) {
        val array = JSONArray()
        getSkills().filterNot { it.id == id }.forEach {
            array.put(JSONObject().put("id", it.id).put("name", it.name).put("instructions", it.instructions))
        }
        prefs.edit().putString("skills", array.toString()).apply()
        if (getActiveSkillId() == id) setActiveSkillId("")
    }

    fun getActiveSkillId() = prefs.getString("active_skill", "") ?: ""
    fun setActiveSkillId(value: String) { prefs.edit().putString("active_skill", value).apply() }

    fun getChats(): List<ChatSession> = try {
        val array = JSONArray(prefs.getString("chat_history", "[]") ?: "[]")
        (0 until array.length()).mapNotNull { array.optJSONObject(it)?.toChatSession() }
            .filter { it.messages.isNotEmpty() }
            .sortedByDescending { it.updatedAt }
    } catch (_: Exception) { emptyList() }

    fun exportChatsJson(chats: List<ChatSession> = getChats()): String {
        val array = JSONArray()
        chats.sortedByDescending { it.updatedAt }.forEach { array.put(it.toJson()) }
        return JSONObject()
            .put("format", "tein-ai-chat-backup")
            .put("version", 1)
            .put("exportedAt", System.currentTimeMillis())
            .put("chats", array)
            .toString(2)
    }

    fun importChatsJson(raw: String): Int {
        require(raw.toByteArray(Charsets.UTF_8).size <= 24 * 1024 * 1024) {
            "File backup maksimal 24 MB."
        }
        val root = JSONObject(raw)
        require(root.optString("format") == "tein-ai-chat-backup" && root.optInt("version") == 1) {
            "Format backup tidak dikenali atau versinya tidak didukung."
        }
        val array = root.optJSONArray("chats")
            ?: throw IllegalArgumentException("Backup tidak berisi daftar percakapan.")
        require(array.length() >= 1) { "Backup tidak berisi percakapan." }

        val imported = buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i)
                    ?: throw IllegalArgumentException("Data percakapan ke-${i + 1} tidak valid.")
                val chat = item.toChatSession()
                require(chat.id.isNotBlank() && chat.id.length <= 128) { "ID percakapan tidak valid." }
                require(chat.title.length <= 256) { "Judul percakapan terlalu panjang." }
                require(chat.messages.isNotEmpty() && chat.messages.size <= 2000) {
                    "Jumlah pesan dalam backup tidak valid."
                }
                chat.messages.forEach { message ->
                    require(message.role == "user" || message.role == "assistant") {
                        "Peran pesan tidak valid dalam backup."
                    }
                    require(message.content.length <= 1_000_000) { "Ada pesan yang terlalu besar." }
                    require(message.attachments.size <= 24) { "Jumlah lampiran tidak valid." }
                    require(message.attachments.all { it.textContent.length <= 120_000 }) {
                        "Teks lampiran melebihi batas."
                    }
                }
                add(chat)
            }
        }

        val merged = getChats().associateBy { it.id }.toMutableMap()
        imported.forEach { merged[it.id] = it }
        persistChats(merged.values.toList())
        return imported.size
    }

    fun saveChat(chat: ChatSession) {
        persistChats(getChats().filterNot { it.id == chat.id } + chat)
    }

    private fun persistChats(chats: List<ChatSession>) {
        val array = JSONArray()
        chats.sortedByDescending { it.updatedAt }.forEach { array.put(it.toJson()) }
        prefs.edit().putString("chat_history", array.toString()).apply()
    }

    fun deleteChat(id: String) {
        val array = JSONArray()
        getChats().filterNot { it.id == id }.forEach { array.put(it.toJson()) }
        prefs.edit().putString("chat_history", array.toString()).apply()
    }

    fun clearChats() {
        prefs.edit().remove("chat_history").apply()
    }

    private fun ChatSession.toJson(): JSONObject {
        val messageArray = JSONArray()
        messages.forEach { m ->
            val attachments = JSONArray()
            m.attachments.forEach { a ->
                // Binary attachments are intentionally not copied into SharedPreferences.
                attachments.put(JSONObject().put("id", a.id).put("name", a.name)
                    .put("mime", a.mimeType).put("text", a.textContent.take(120_000)))
            }
            messageArray.put(JSONObject().put("id", m.id).put("role", m.role)
                .put("content", m.content).put("createdAt", m.createdAt).put("attachments", attachments))
        }
        return JSONObject().put("id", id).put("title", title).put("updatedAt", updatedAt).put("messages", messageArray)
    }

    private fun JSONObject.toChatSession(): ChatSession {
        val array = optJSONArray("messages") ?: JSONArray()
        val parsed = (0 until array.length()).mapNotNull { i ->
            array.optJSONObject(i)?.let { m ->
                val attachmentArray = m.optJSONArray("attachments") ?: JSONArray()
                val attachments = (0 until attachmentArray.length()).mapNotNull { j ->
                    attachmentArray.optJSONObject(j)?.let { a ->
                        ChatAttachment(
                            id = a.optString("id"), name = a.optString("name"),
                            mimeType = a.optString("mime"), textContent = a.optString("text")
                        )
                    }
                }
                ChatMessage(
                    id = m.optString("id"), role = m.optString("role"),
                    content = m.optString("content"), createdAt = m.optLong("createdAt"),
                    attachments = attachments
                )
            }
        }
        return ChatSession(
            id = optString("id"), title = optString("title", "Percakapan"),
            updatedAt = optLong("updatedAt"), messages = parsed
        )
    }
}
