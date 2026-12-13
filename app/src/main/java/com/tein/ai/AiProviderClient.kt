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

internal fun conciseProviderErrorDetail(detail: String): String {
    val raw = detail.trim()
    if (raw.isBlank()) return ""
    // Provider error bodies use a nested JSON "message" field. Extract it without
    // depending on Android's org.json implementation so this logic stays unit-testable.
    val encodedMessage = Regex("""\"message\"\s*:\s*\"((?:\\.|[^\"\\])*)\"""")
        .find(raw)
        ?.groupValues
        ?.getOrNull(1)
    val message = encodedMessage
        ?.replace("\\\"", "\"")
        ?.replace("\\n", " ")
        ?.replace("\\r", " ")
        ?.replace("\\t", " ")
        ?.replace("\\\\", "\\")
        ?: raw.lineSequence().firstOrNull().orEmpty()
    return message.replace(Regex("\\s+"), " ").take(260)
}

class ProviderApiException(
    val statusCode: Int,
    val responseBody: String,
    message: String
) : IOException(message)

internal class OutputLimitException : IOException("Batas panjang respons model tercapai.")

internal fun responseOutputTokenLimit(mode: ResponseMode): Int = when (mode) {
    ResponseMode.FAST -> 4096
    ResponseMode.BALANCED -> 8192
    ResponseMode.DEEP -> 12288
}

class AiProviderClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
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
                .url("https://openrouter.ai/api/v1/models?output_modalities=text&endpoints=%2Fapi%2Fv1%2Fchat%2Fcompletions")
                .header("Authorization", "Bearer $apiKey")
                .header("X-Title", "Tein AI")
                .get()
                .build()
            AiProvider.OPENAI -> Request.Builder()
                .url("https://api.openai.com/v1/models")
                .header("Authorization", "Bearer $apiKey")
                .get()
                .build()
            AiProvider.NANOGPT -> Request.Builder()
                .url("https://api.nano-gpt.com/api/subscription/v1/models?detailed=true")
                .header("Authorization", "Bearer $apiKey")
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
                    // Show every model this API key can use for text generation.
                    // Pricing/quota is model- and account-dependent; don't hide new IDs
                    // behind the app's older built-in catalogue.
                    val items = root.optJSONArray("models") ?: JSONArray()
                    buildList {
                        for (i in 0 until items.length()) {
                            val item = items.optJSONObject(i) ?: continue
                            val methods = item.optJSONArray("supportedGenerationMethods") ?: JSONArray()
                            val canGenerate = (0 until methods.length()).any {
                                methods.optString(it) == "generateContent"
                            }
                            val id = item.optString("name").removePrefix("models/")
                            if (canGenerate && id.isNotBlank()) add(id)
                        }
                    }
                }
                AiProvider.GROQ -> {
                    // Groq's /models endpoint is the source of truth. Do not hard-limit
                    // the picker to a short allowlist: new active chat models should appear
                    // without requiring an app update. Exclude endpoints dedicated to
                    // transcription, speech, moderation, embeddings or ranking.
                    val nonChatMarkers = listOf(
                        "whisper", "transcribe", "transcription", "tts", "text-to-speech",
                        "speech", "audio", "embedding", "embed", "rerank", "ranker",
                        "guard", "moderation"
                    )
                    val items = root.optJSONArray("data") ?: JSONArray()
                    buildList {
                        for (i in 0 until items.length()) {
                            val item = items.optJSONObject(i) ?: continue
                            val id = item.optString("id").trim()
                            val active = !item.has("active") || item.optBoolean("active", true)
                            val nonChat = nonChatMarkers.any { id.contains(it, ignoreCase = true) }
                            if (id.isNotBlank() && active && !nonChat) add(id)
                        }
                    }
                }
                AiProvider.OPENROUTER -> {
                    val items = root.optJSONArray("data") ?: JSONArray()
                    buildList {
                        for (i in 0 until items.length()) {
                            val item = items.optJSONObject(i) ?: continue
                            val id = item.optString("id").trim()
                            val architecture = item.optJSONObject("architecture") ?: JSONObject()
                            val input = architecture.optJSONArray("input_modalities") ?: JSONArray()
                            val output = architecture.optJSONArray("output_modalities") ?: JSONArray()
                            val inputModalities = (0 until input.length()).map { input.optString(it) }
                            val outputModalities = (0 until output.length()).map { output.optString(it) }
                            // The request URL already filters to chat-completions endpoints.
                            // Include all text-in/text-out models: free, paid, and newly published.
                            if (isOpenRouterTextChatModel(id, inputModalities, outputModalities)) add(id)
                        }
                        add("openrouter/free")
                    }
                }
                AiProvider.OPENAI -> {
                    val items = root.optJSONArray("data") ?: JSONArray()
                    buildList {
                        for (i in 0 until items.length()) {
                            val id = items.optJSONObject(i)?.optString("id").orEmpty()
                            val nonChat = listOf(
                                "audio", "realtime", "transcribe", "tts",
                                "embedding", "moderation", "image"
                            ).any { id.contains(it, ignoreCase = true) }
                            if (isOpenAiChatModelId(id) && !nonChat) add(id)
                        }
                    }
                }
                AiProvider.NANOGPT -> {
                    // The endpoint is subscription-only and returns text-chat model IDs.
                    // Ignore paused entries and filter descriptors that explicitly advertise restricted variants.
                    val items = root.optJSONArray("data") ?: JSONArray()
                    buildList {
                        for (i in 0 until items.length()) {
                            val item = items.optJSONObject(i) ?: continue
                            val id = item.optString("id").trim()
                            val available = !item.has("available") || item.optBoolean("available", true)
                            val name = item.optString("name")
                            val description = item.optString("description")
                            if (available && isNanoGptCatalogueModelAllowed(id, name, description)) add(id)
                        }
                    }
                }
            }
            when (provider) {
                AiProvider.OPENROUTER -> {
                    val preferred = provider.models.filterNot { it == "openrouter/free" }
                    val discovered = models.distinct().filterNot { it == "openrouter/free" }
                    val ordered = discovered.sortedWith(
                        compareBy<String> { id ->
                            val index = preferred.indexOf(id)
                            if (index < 0) Int.MAX_VALUE else index
                        }.thenBy { it }
                    )
                    ordered + "openrouter/free"
                }
                AiProvider.GEMINI -> {
                    val preferred = provider.models.filter { it in models }
                    (preferred + models.filterNot { it in preferred }.sorted()).distinct()
                }
                AiProvider.OPENAI -> {
                    val preferred = provider.models.filter { it in models }
                    (preferred + models.filterNot { it in preferred }.sortedDescending()).distinct()
                }
                AiProvider.GROQ -> {
                    val preferred = provider.models.filter { it in models }
                    (preferred + models.filterNot { it in preferred }.sorted()).distinct()
                }
                AiProvider.NANOGPT -> models.distinct()
            }
        }
    }

    suspend fun stream(
        provider: AiProvider, apiKey: String, model: String,
        messages: List<ChatMessage>, systemPrompt: String, mode: ResponseMode,
        webSearchEnabled: Boolean = false,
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
            val searchAvailable = webSearchEnabled && supportsWebSearch(provider, model)
            if (searchAvailable) {
                append("\n\nPENCARIAN WEB AKTIF: tool pencarian web native tersedia pada request ini. ")
                append("Gunakan tool untuk permintaan penelusuran eksplisit dan fakta yang dapat berubah. ")
                append("Jangan pernah mengaku tidak ada tool web aktif. Sertakan sumber yang dikembalikan tool.")
            } else if (webSearchEnabled) {
                append("\n\nPENCARIAN WEB: model/provider yang dipilih tidak menyediakan integrasi pencarian pada request ini. ")
                append("Jangan mengarang hasil atau mengaku sudah menelusuri web; jelaskan bahwa pengguna perlu memilih model yang didukung.")
            } else {
                append("\n\nPencarian Web dinonaktifkan oleh pengguna. Jangan mengaku telah melakukan pencarian.")
            }
        }
        val searchAvailable = webSearchEnabled && supportsWebSearch(provider, model)
        val forceSearch = searchAvailable && shouldUseWebSearch(messages.lastOrNull { it.role == "user" }?.content.orEmpty())
        val groqSearchRequest = provider == AiProvider.GROQ && searchAvailable && forceSearch

        val request = when (provider) {
            AiProvider.GEMINI -> geminiRequest(apiKey, model, messages, system, mode, searchAvailable)
            AiProvider.OPENAI -> openAiRequest(apiKey, model, messages, system, mode, searchAvailable, forceSearch)
            AiProvider.GROQ, AiProvider.OPENROUTER, AiProvider.NANOGPT ->
                compatibleRequest(provider, apiKey, model, messages, system, mode, searchAvailable, forceSearch)
        }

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
                throw ProviderApiException(response.code, detail, listOf(message, conciseProviderErrorDetail(detail)).filter { it.isNotBlank() }.distinct().joinToString(" "))
            }
            if (groqSearchRequest) {
                val payload = response.body?.string().orEmpty()
                if (payload.isBlank()) throw IOException("Groq Browser Search mengembalikan respons kosong.")
                val root = try { JSONObject(payload) } catch (e: Exception) {
                    throw IOException("Respons Groq Browser Search tidak valid.", e)
                }
                val message = root.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                val answer = compatibleContentText(message?.opt("content")).trim()
                if (answer.isBlank()) throw IOException("Groq Browser Search tidak mengirim jawaban teks.")
                val sources = linkedMapOf<String, String>()
                collectSourceReferences(root, sources)
                val citationBlock = formatSourceReferences(sources)
                val result = answer + citationBlock
                onDelta(result)
                return@use result
            }

            val source = response.body?.source() ?: throw IOException("Respons kosong dari provider.")
            val output = StringBuilder()
            val sources = linkedMapOf<String, String>()
            var openAiCompleted = false
            var geminiCompleted = false
            var compatibleDone = false
            var outputLimitReached = false
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: continue
                if (!line.startsWith("data:")) continue
                val payload = line.removePrefix("data:").trim()
                if (payload.isBlank()) continue
                if (payload == "[DONE]") { compatibleDone = true; continue }
                val eventJson = try { JSONObject(payload) } catch (e: Exception) {
                    throw IOException("Paket data streaming ${provider.label} tidak valid; respons tidak dianggap selesai.", e)
                }
                collectSourceReferences(eventJson, sources)
                val streamError = eventJson.optJSONObject("error")
                    ?: eventJson.optJSONObject("response")?.optJSONObject("error")
                if (streamError != null) {
                    val codeText = streamError.optString("code")
                    val status = streamError.optInt("code", when {
                        codeText.contains("rate_limit", true) -> 429
                        codeText.contains("quota", true) || codeText.contains("billing", true) -> 402
                        codeText.contains("api_key", true) || codeText.contains("auth", true) -> 401
                        else -> 502
                    })
                    throw ProviderApiException(status, payload, streamError.optString("message", "Provider stream error"))
                }
                when (provider) {
                    AiProvider.GEMINI -> {
                        val reason = eventJson.optJSONArray("candidates")
                            ?.optJSONObject(0)?.optString("finishReason").orEmpty()
                        if (reason.isNotBlank() && !reason.endsWith("UNSPECIFIED", ignoreCase = true)) {
                            val decision = StreamFinishReason.gemini(reason)
                            if (!decision.completed) {
                                if (decision.outputLimit) outputLimitReached = true
                                else throw ProviderApiException(
                                    decision.statusCode, payload,
                                    decision.message.ifBlank { "Stream Gemini berakhir sebelum selesai." }
                                )
                            }
                            geminiCompleted = true
                        }
                    }
                    AiProvider.GROQ, AiProvider.OPENROUTER, AiProvider.NANOGPT -> {
                        val choice = eventJson.optJSONArray("choices")?.optJSONObject(0)
                        val reasonValue = choice?.opt("finish_reason")
                        val reason = if (reasonValue == null || reasonValue == JSONObject.NULL) "" else reasonValue.toString()
                        if (reason.isNotBlank()) {
                            val decision = StreamFinishReason.compatible(reason)
                            if (decision.message.isNotBlank()) {
                                if (decision.outputLimit) outputLimitReached = true
                                else throw ProviderApiException(decision.statusCode, payload, decision.message)
                            }
                        }
                    }
                    AiProvider.OPENAI -> when (eventJson.optString("type")) {
                        "response.completed" -> openAiCompleted = true
                        "response.incomplete" -> {
                            val reason = eventJson.optJSONObject("response")
                                ?.optJSONObject("incomplete_details")?.optString("reason").orEmpty()
                            if (reason.equals("max_output_tokens", ignoreCase = true) ||
                                reason.equals("max_tokens", ignoreCase = true)) {
                                throw OutputLimitException()
                            }
                            throw ProviderApiException(408, payload,
                                if (reason.isNotBlank()) "Respons OpenAI belum lengkap."
                                else "Respons OpenAI terhenti sebelum selesai.")
                        }
                        "response.failed" -> {
                            val detail = eventJson.optJSONObject("response")?.optJSONObject("error")
                            val codeText = detail?.optString("code").orEmpty()
                            val status = when {
                                codeText.contains("rate_limit", true) -> 429
                                codeText.contains("quota", true) || codeText.contains("billing", true) -> 402
                                codeText.contains("api_key", true) || codeText.contains("auth", true) -> 401
                                else -> 502
                            }
                            throw ProviderApiException(status, payload,
                                detail?.optString("message") ?: "OpenAI menghentikan respons sebelum selesai.")
                        }
                    }
                }
                val delta = when (provider) {
                    AiProvider.GEMINI -> parseGeminiDelta(payload)
                    AiProvider.OPENAI -> parseOpenAiDelta(payload)
                    AiProvider.GROQ, AiProvider.OPENROUTER, AiProvider.NANOGPT -> parseCompatibleDelta(payload)
                }
                if (delta.isNotEmpty()) { output.append(delta); onDelta(delta) }
                if (outputLimitReached) throw OutputLimitException()
            }
            when (provider) {
                AiProvider.OPENAI -> if (!openAiCompleted) throw ProviderApiException(
                    408, "", "Koneksi OpenAI terputus sebelum respons selesai.")
                AiProvider.GEMINI -> if (!geminiCompleted) throw ProviderApiException(
                    408, "", "Stream Gemini terputus sebelum mengirim penanda penyelesaian.")
                AiProvider.GROQ, AiProvider.OPENROUTER, AiProvider.NANOGPT -> if (!compatibleDone) throw ProviderApiException(
                    408, "", "Stream provider terputus sebelum penanda [DONE].")
            }
            if (output.isBlank()) throw IOException("Model tidak mengirim teks. Coba model lain atau cek pengaturan API.")
            val citationBlock = formatSourceReferences(sources)
            if (citationBlock.isNotEmpty()) {
                output.append(citationBlock)
                onDelta(citationBlock)
            }
            output.toString()
        }
    }

    private fun geminiRequest(
        key: String, model: String, messages: List<ChatMessage>, system: String, mode: ResponseMode,
        webSearchEnabled: Boolean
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
        val generationConfig = JSONObject()
            .put("temperature", if (mode == ResponseMode.FAST) 0.45 else 0.7)
            .put("maxOutputTokens", responseOutputTokenLimit(mode))
        // Gemini 3+ exposes a native thinking level. Do not send the deprecated thinkingBudget.
        if (mode == ResponseMode.DEEP && model.startsWith("gemini-3")) {
            generationConfig.put("thinkingConfig", JSONObject().put("thinkingLevel", "HIGH"))
        }
        val body = JSONObject().put("contents", contents)
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("generationConfig", generationConfig)
        if (webSearchEnabled) {
            body.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
        }
        val encoded = java.net.URLEncoder.encode(model, "UTF-8")
        return Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$encoded:streamGenerateContent?alt=sse")
            .header("x-goog-api-key", key).header("Content-Type", "application/json")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
    }

    private fun openAiRequest(
        key: String, model: String, messages: List<ChatMessage>, system: String, mode: ResponseMode,
        webSearchEnabled: Boolean, forceWebSearch: Boolean
    ): Request {
        val input = JSONArray()
        messages.filter { it.role == "user" || it.role == "assistant" }.forEach { message ->
            val images = if (message.role == "user") {
                message.attachments.filter { it.mimeType.startsWith("image/") && it.base64Data.isNotBlank() }
            } else emptyList()
            val text = buildString {
                append(message.content)
                message.attachments.filter { it.textContent.isNotBlank() }.forEach {
                    append("\n\n[File: ").append(it.name).append("]\n").append(it.textContent)
                }
                message.attachments.filter { it.mimeType == "application/pdf" && it.base64Data.isNotBlank() }
                    .forEach { append("\n\nPDF ").append(it.name).append(": analisis PDF tersedia melalui Gemini.") }
            }
            val content: Any = if (images.isEmpty()) text else {
                val parts = JSONArray().put(JSONObject().put("type", "input_text").put("text", text))
                images.forEach { attachment ->
                    parts.put(JSONObject().put("type", "input_image").put(
                        "image_url", "data:${attachment.mimeType};base64,${attachment.base64Data}"
                    ))
                }
                parts
            }
            input.put(JSONObject().put("role", message.role).put("content", content))
        }
        val body = JSONObject()
            .put("model", model)
            .put("instructions", system)
            .put("input", input)
            .put("stream", true)
            .put("max_output_tokens", responseOutputTokenLimit(mode))
        if (webSearchEnabled) {
            body.put("tools", JSONArray().put(JSONObject().put("type", "web_search")))
            body.put("tool_choice", if (forceWebSearch) "required" else "auto")
        }
        // Enable native reasoning on the GPT-6 model family; request only a provider summary,
        // never raw private reasoning tokens.
        if (mode == ResponseMode.DEEP && model.startsWith("gpt-6")) {
            body.put("reasoning", JSONObject().put("effort", "high").put("summary", "auto"))
        }
        return Request.Builder()
            .url("https://api.openai.com/v1/responses")
            .header("Authorization", "Bearer $key")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
    }

    private fun compatibleRequest(
        provider: AiProvider, key: String, model: String,
        messages: List<ChatMessage>, system: String, mode: ResponseMode,
        webSearchEnabled: Boolean, forceWebSearch: Boolean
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
            .put("max_tokens", responseOutputTokenLimit(mode))
        if (mode == ResponseMode.DEEP && provider == AiProvider.GROQ &&
            model in setOf("openai/gpt-oss-20b", "openai/gpt-oss-120b")) {
            body.put("reasoning_effort", "high").put("include_reasoning", false)
        }
        if (mode == ResponseMode.DEEP && provider == AiProvider.OPENROUTER &&
            listOf("reason", "nemotron", "deepseek", "qwq", "qwen3", "r1").any { model.contains(it, ignoreCase = true) }) {
            body.put("reasoning", JSONObject().put("effort", "high").put("exclude", true))
        }
        if (provider == AiProvider.OPENROUTER && webSearchEnabled) {
            val searchParameters = JSONObject()
                .put("engine", "auto")
                .put("max_results", 5)
                .put("max_total_results", 10)
                .put("search_context_size", "medium")
                .put("max_uses", 2)
            body.put("tools", JSONArray().put(JSONObject()
                .put("type", "openrouter:web_search")
                .put("parameters", searchParameters)))
            body.put("tool_choice", if (forceWebSearch) "required" else "auto")
        } else if (provider == AiProvider.GROQ && webSearchEnabled && forceWebSearch) {
            // Groq Browser Search is available only on the GPT-OSS model family and uses non-streaming responses.
            body.remove("max_tokens")
            body.put("max_completion_tokens", responseOutputTokenLimit(mode))
                .put("stream", false)
                .put("tools", JSONArray().put(JSONObject().put("type", "browser_search")))
                .put("tool_choice", "required")
        }
        val endpoint = when (provider) {
            AiProvider.GROQ -> "https://api.groq.com/openai/v1/chat/completions"
            AiProvider.OPENROUTER -> "https://openrouter.ai/api/v1/chat/completions"
            AiProvider.NANOGPT -> "https://api.nano-gpt.com/api/subscription/v1/chat/completions"
            else -> throw IllegalArgumentException("Provider kompatibel tidak didukung.")
        }
        val builder = Request.Builder().url(endpoint).header("Authorization", "Bearer $key")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        if (provider == AiProvider.OPENROUTER) builder.header("X-Title", "Tein AI")
        return builder.build()
    }

    private fun compatibleContentText(content: Any?): String = when (content) {
        is String -> content
        is JSONArray -> buildString {
            for (i in 0 until content.length()) append(content.optJSONObject(i)?.optString("text").orEmpty())
        }
        else -> ""
    }

    private fun collectSourceReferences(
        value: Any?,
        sources: LinkedHashMap<String, String>,
        depth: Int = 0
    ) {
        if (depth > 9) return
        when (value) {
            is JSONObject -> {
                val url = value.optString("url").ifBlank { value.optString("uri") }.trim()
                if (url.startsWith("https://", true) || url.startsWith("http://", true)) {
                    val title = value.optString("title").ifBlank { url.substringAfter("://").substringBefore("/") }
                        .replace(Regex("[\\r\\n\\t]+"), " ").take(120)
                    sources.putIfAbsent(url, title)
                }
                val keys = value.keys()
                while (keys.hasNext()) {
                    val child = value.opt(keys.next())
                    if (child is JSONObject || child is JSONArray) collectSourceReferences(child, sources, depth + 1)
                }
            }
            is JSONArray -> for (i in 0 until value.length()) {
                val child = value.opt(i)
                if (child is JSONObject || child is JSONArray) collectSourceReferences(child, sources, depth + 1)
            }
        }
    }

    private fun formatSourceReferences(sources: LinkedHashMap<String, String>): String {
        if (sources.isEmpty()) return ""
        return buildString {
            append("\n\n**Sumber:**")
            sources.entries.take(8).forEach { (url, title) ->
                val safeTitle = title.replace("]", "").ifBlank { "Sumber web" }
                val safeUrl = url.replace(" ", "%20").replace(")", "%29")
                append("\n- [").append(safeTitle).append("](").append(safeUrl).append(")")
            }
        }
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

    private fun parseOpenAiDelta(payload: String): String {
        val event = JSONObject(payload)
        return when (event.optString("type")) {
            "response.output_text.delta", "response.refusal.delta" -> event.optString("delta")
            else -> ""
        }
    }
}
