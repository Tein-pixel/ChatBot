package com.tein.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class ProviderApiException(
    val statusCode: Int,
    val responseBody: String,
    message: String
) : IOException(message)

class AiProviderClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun listModels(provider: AiProvider, apiKey: String): List<String> = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "API Key belum diatur untuk ${provider.label}." }
        val request = when (provider) {
            AiProvider.GEMINI -> Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=1000")
                .header("x-goog-api-key", apiKey)
                .get()
                .build()
            AiProvider.GROQ -> Request.Builder()
                .url("https://api.groq.com/openai/v1/models")
                .header("Authorization", "Bearer $apiKey")
                .get()
                .build()
            AiProvider.OPENROUTER -> Request.Builder()
                .url("https://openrouter.ai/api/v1/models?output_modalities=text")
                .header("Authorization", "Bearer $apiKey")
                .header("X-Title", "Tein AI")
                .get()
                .build()
        }

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val detail = response.body?.string()?.take(500).orEmpty()
                throw IOException("Gagal mengambil model ${provider.label} (HTTP ${response.code}). $detail")
            }
            val root = JSONObject(response.body?.string().orEmpty())
            val models = when (provider) {
                AiProvider.GEMINI -> {
                    val freeTierIds = setOf("gemini-3.5-flash", "gemini-3.8-flash", "gemini-3.7-flash")
                    val items = root.optJSONArray("models") ?: JSONArray()
                    buildList {
                        for (i in 0 until items.length()) {
                            val item = items.optJSONObject(i) ?: continue
                            val methods = item.optJSONArray("supportedGenerationMethods") ?: JSONArray()
                            val canGenerate = (0 until methods.length()).any {
                                methods.optString(it) == "generateContent"
                            }
                            val id = item.optString("name").removePrefix("models/")
                            if (canGenerate && id in freeTierIds) add(id)
                        }
                    }
                }
                AiProvider.GROQ -> {
                    // Keep the two requested GPT-OSS chat models in the picker.
                    // Groq documents per-token pricing; do not label them as free.
                    val supportedChatIds = setOf(
                        "openai/gpt-oss-120b",
                        "openai/gpt-oss-20b"
                    )
                    val items = root.optJSONArray("data") ?: JSONArray()
                    buildList {
                        for (i in 0 until items.length()) {
                            val item = items.optJSONObject(i) ?: continue
                            val id = item.optString("id")
                            val active = !item.has("active") || item.optBoolean("active", true)
                            if (active && id in supportedChatIds) add(id)
                        }
                    }
                }
                AiProvider.OPENROUTER -> {
                    val items = root.optJSONArray("data") ?: JSONArray()
                    buildList {
                        for (i in 0 until items.length()) {
                            val item = items.optJSONObject(i) ?: continue
                            val id = item.optString("id")
                            val pricing = item.optJSONObject("pricing") ?: JSONObject()
                            val architecture = item.optJSONObject("architecture") ?: JSONObject()
                            val input = architecture.optJSONArray("input_modalities") ?: JSONArray()
                            val output = architecture.optJSONArray("output_modalities") ?: JSONArray()
                            val acceptsText = (0 until input.length()).any { input.optString(it) == "text" }
                            val returnsText = (0 until output.length()).any { output.optString(it) == "text" }
                            val zeroPriced = (pricing.optString("prompt").toDoubleOrNull() ?: -1.0) == 0.0 &&
                                (pricing.optString("completion").toDoubleOrNull() ?: -1.0) == 0.0
                            val freeVariant = id.endsWith(":free")
                            val nonChat = listOf("embed", "rerank", "decider", "toolcall", "transcribe", "tts", "audio")
                                .any { id.contains(it, ignoreCase = true) }
                            if (id.isNotBlank() && freeVariant && zeroPriced &&
                                acceptsText && returnsText && !nonChat) add(id)
                        }
                        add("openrouter/free")
                    }
                }
            }
            when (provider) {
                AiProvider.OPENROUTER -> listOf("openrouter/free") +
                    models.filterNot { it == "openrouter/free" }.distinct().sorted()
                else -> models.distinct().sorted()
            }
        }
    }

    suspend fun stream(
        provider: AiProvider, apiKey: String, model: String,
        messages: List<ChatMessage>, systemPrompt: String, mode: ResponseMode,
        onDelta: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "API Key belum diatur." }
        require(model.isNotBlank()) { "Model belum dipilih." }

        val system = buildString {
            append("Kamu adalah Tein AI, asisten yang akurat, jelas, dan membantu. ")
            append("Jawab dalam bahasa pengguna kecuali diminta lain. Jaga format teks, daftar, tabel, dan kode agar rapi. ")
            append("Untuk tugas kompleks, periksa jawaban dengan cermat; jangan mengungkap penalaran internal tersembunyi.\n\n")
            append("Mode respons: ").append(mode.instruction)
            if (systemPrompt.isNotBlank()) append("\n\nInstruksi pengguna:\n").append(systemPrompt)
        }

        val request = if (provider == AiProvider.GEMINI) {
            geminiRequest(apiKey, model, messages, system, mode)
        } else compatibleRequest(provider, apiKey, model, messages, system, mode)

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val detail = response.body?.string()?.take(700).orEmpty()
                val message = when (response.code) {
                    401, 403 -> "API Key ditolak (HTTP ${response.code}). Periksa key dan provider."
                    402 -> "Kuota kredit atau billing provider tidak mencukupi."
                    404 -> "Model atau endpoint tidak ditemukan. Periksa ID model."
                    408 -> "Provider terlalu lama merespons."
                    413 -> "Ukuran permintaan terlalu besar."
                    429 -> "Batas rate limit atau kuota token tercapai."
                    in 500..599 -> "Provider sedang bermasalah (HTTP ${response.code})."
                    else -> "Permintaan gagal (HTTP ${response.code})."
                }
                throw ProviderApiException(response.code, detail, "$message ${detail}".trim())
            }
            val source = response.body?.source() ?: throw IOException("Respons kosong dari provider.")
            val output = StringBuilder()
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: continue
                if (!line.startsWith("data:")) continue
                val payload = line.removePrefix("data:").trim()
                if (payload.isBlank() || payload == "[DONE]") continue
                val eventJson = try { JSONObject(payload) } catch (_: Exception) { null }
                val streamError = eventJson?.optJSONObject("error")
                if (streamError != null) {
                    val code = streamError.optInt("code", 502)
                    val detail = streamError.optString("message", "Provider stream error")
                    throw ProviderApiException(code, payload, detail)
                }
                val delta = if (provider == AiProvider.GEMINI) parseGeminiDelta(payload) else parseCompatibleDelta(payload)
                if (delta.isNotEmpty()) { output.append(delta); onDelta(delta) }
            }
            if (output.isBlank()) throw IOException("Model tidak mengirim teks. Coba model lain atau cek pengaturan API.")
            output.toString()
        }
    }

    private fun geminiRequest(
        key: String, model: String, messages: List<ChatMessage>, system: String, mode: ResponseMode
    ): Request {
        val contents = JSONArray()
        messages.filter { it.role == "user" || it.role == "assistant" }.forEach { message ->
            val parts = JSONArray()
            if (message.content.isNotBlank()) parts.put(JSONObject().put("text", message.content))
            message.attachments.forEach { a ->
                if (a.textContent.isNotBlank()) {
                    parts.put(JSONObject().put("text", "\n\n[File: ${a.name}]\n${a.textContent}"))
                } else if (a.base64Data.isNotBlank() &&
                    (a.mimeType.startsWith("image/") || a.mimeType == "application/pdf")) {
                    parts.put(JSONObject().put("inline_data", JSONObject()
                        .put("mime_type", a.mimeType).put("data", a.base64Data)))
                }
            }
            contents.put(JSONObject().put("role", if (message.role == "assistant") "model" else "user").put("parts", parts))
        }
        val body = JSONObject().put("contents", contents)
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("generationConfig", JSONObject()
                .put("temperature", if (mode == ResponseMode.FAST) 0.45 else 0.7)
                .put("maxOutputTokens", if (mode == ResponseMode.DEEP) 4096 else 2048))
        val encoded = java.net.URLEncoder.encode(model, "UTF-8")
        return Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$encoded:streamGenerateContent?alt=sse")
            .header("x-goog-api-key", key).header("Content-Type", "application/json")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
    }

    private fun compatibleRequest(
        provider: AiProvider, key: String, model: String,
        messages: List<ChatMessage>, system: String, mode: ResponseMode
    ): Request {
        val list = JSONArray().put(JSONObject().put("role", "system").put("content", system))
        messages.filter { it.role == "user" || it.role == "assistant" }.forEach { m ->
            val images = m.attachments.filter { it.mimeType.startsWith("image/") && it.base64Data.isNotBlank() }
            val text = buildString {
                append(m.content)
                m.attachments.filter { it.textContent.isNotBlank() }.forEach {
                    append("\n\n[File: ").append(it.name).append("]\n").append(it.textContent)
                }
                m.attachments.filter { it.mimeType == "application/pdf" && it.base64Data.isNotBlank() }
                    .forEach { append("\n\nPDF ${it.name}: gunakan Gemini untuk analisis PDF pada versi ini.") }
            }
            val content: Any = if (images.isEmpty()) text else {
                val parts = JSONArray().put(JSONObject().put("type", "text").put("text", text))
                images.forEach { a ->
                    parts.put(JSONObject().put("type", "image_url").put("image_url",
                        JSONObject().put("url", "data:${a.mimeType};base64,${a.base64Data}")))
                }
                parts
            }
            list.put(JSONObject().put("role", m.role).put("content", content))
        }
        val body = JSONObject().put("model", model).put("messages", list).put("stream", true)
            .put("temperature", if (mode == ResponseMode.FAST) 0.45 else 0.7)
            .put("max_tokens", if (mode == ResponseMode.DEEP) 4096 else 2048)
        val endpoint = if (provider == AiProvider.GROQ)
            "https://api.groq.com/openai/v1/chat/completions"
        else "https://openrouter.ai/api/v1/chat/completions"
        val builder = Request.Builder().url(endpoint).header("Authorization", "Bearer $key")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        if (provider == AiProvider.OPENROUTER) builder.header("X-Title", "Tein AI")
        return builder.build()
    }

    private fun parseGeminiDelta(payload: String): String {
        val parts = JSONObject(payload).optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts") ?: return ""
        return buildString { for (i in 0 until parts.length()) append(parts.optJSONObject(i)?.optString("text").orEmpty()) }
    }

    private fun parseCompatibleDelta(payload: String): String {
        val content = JSONObject(payload).optJSONArray("choices")?.optJSONObject(0)
            ?.optJSONObject("delta")?.opt("content") ?: return ""
        return when (content) {
            is String -> content
            is JSONArray -> buildString {
                for (i in 0 until content.length()) append(content.optJSONObject(i)?.optString("text").orEmpty())
            }
            else -> ""
        }
    }
}
