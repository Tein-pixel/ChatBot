package com.tein.ai

import java.util.UUID

enum class AiProvider(
    val id: String,
    val label: String,
    val defaultModel: String,
    val models: List<String>,
    val freeTierAvailable: Boolean
) {
    GEMINI("gemini", "Gemini", "gemini-3.8-flash", listOf(
        "gemini-4-hydrogen",
        "gemini-3.8-flash",
        "gemini-3.6-flash",
        "gemini-3.5-flash",
        "gemini-3.5-flash-lite",
        "gemini-3.1-flash-lite",
        "gemini-omni-1.2-flash"
    ), true),
    GROQ("groq", "Groq", "openai/gpt-oss-20b", listOf(
        "openai/gpt-oss-20b",
        "openai/gpt-oss-120b",
        "qwen/qwen3.8-27b",
        "meta-llama/llama-3.3-70b-versatile"
    ), false),
    OPENROUTER("openrouter", "OpenRouter", "openrouter/free", listOf(
        "cognitivecomputations/dolphin-mistral-24b-venice-edition",
        "nousresearch/hermes-4-405b",
        "sao10k/l3.1-euryale-70b",
        "thedrummer/cydonia-24b-v4.1",
        "thedrummer/skyfall-36b-v2",
        "anthracite-org/magnum-v4-72b",
        "meta-llama/llama-3.3-70b-instruct",
        "huihui-ai/qwen3-16b-abliterated",
        "cognitivecomputations/dolphin-mixtral-8x22b",
        "cognitivecomputations/dolphin-2.9.1-llama-3-70b",
        "deepseek/deepseek-v4.1-flash-1017",
        "deepseek/deepseek-v4.1-flash-abliterated",
        "deepseek/deepseek-v4.1-flash-1017-abliterated",
        "deepseek/deepseek-r1:free",
        "deepseek/deepseek-chat:free",
        "deepseek/deepseek-r1-0528:free",
        "deepseek/deepseek-r1-0528-qwen3-8b:free",
        "deepseek/deepseek-r1-distill-llama-70b:free",
        "deepseek/deepseek-r1-distill-qwen-14b:free",
        "deepseek/deepseek-v3-base:free",
        "deepseek/deepseek-v4-flash:free",
        "deepseek/deepseek-v4-flash-0731:free",
        "tngtech/deepseek-r1t2-chimera:free",
        "qwen/qwen3.6-plus:free",
        "qwen/qwen3-coder:free",
        "qwen/qwen3-next-80b-a3b-instruct:free",
        "qwen/qwen2.5-vl-72b-instruct:free",
        "minimax/minimax-m2.5:free",
        "nvidia/nemotron-3-super-120b-a12b:free",
        "nvidia/nemotron-3-ultra-550b-a55b:free",
        "nvidia/nemotron-3.5-super-vl:free",
        "nvidia/nemotron-3.5-lightning:free",
        "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free",
        "nvidia/nemotron-nano-12b-v2-vl:free",
        "openai/gpt-oss-120b:free",
        "openai/gpt-oss-20b:free",
        "stepfun/step-3.5-flash:free",
        "z-ai/glm-4.5-air:free",
        "arcee-ai/trinity-large-preview:free",
        "arcee-ai/trinity-mini:free",
        "google/gemma-4-26b-a4b-it:free",
        "google/gemma-4-31b-it:free",
        "google/gemma-3-27b-it:free",
        "baidu/ernie-5.5-flash-preview:free",
        "cohere/north-mini-code:free",
        "microsoft/mai-ds-r1:free",
        "recursive/flint-v1.0:free",
        "dots-studio/dots-3-note-preview:free",
        "thinkingmachines/inkling-2-small:free",
        "inclusionai/ling-3.0-flash:free",
        "openrouter/free"
    ), true),
    OPENAI("openai", "OpenAI", "gpt-6.1-terra", listOf(
        "gpt-6.2-astra",
        "gpt-6.2-sol",
        "gpt-6.1-terra",
        "gpt-6-luna"
    ), false),
    NANOGPT("nanogpt", "Nano-GPT", "", emptyList(), false);

    val freeFallbackAllowed: Boolean get() = freeTierAvailable

    companion object {
        fun fromId(id: String): AiProvider = entries.firstOrNull { it.id == id } ?: GEMINI
    }
}

enum class ResponseMode(val id: String, val label: String, val instruction: String) {
    FAST("fast", "Cepat", "Utamakan jawaban langsung, ringkas, dan cepat."),
    BALANCED("balanced", "Berpikir", "Analisis permintaan dengan cermat dan berikan jawaban seimbang."),
    DEEP("deep", "Berpikir lebih keras", "Tangani tugas kompleks dengan pemeriksaan menyeluruh. Berikan kesimpulan, langkah penting, dan alasan ringkas; jangan tampilkan penalaran internal tersembunyi.");

    companion object {
        fun fromId(id: String): ResponseMode = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

data class FallbackTarget(
    val provider: AiProvider,
    val model: String,
    val title: String,
    val detail: String,
    val free: Boolean
) {
    val id: String get() = "${provider.id}|$model"

    companion object {
        // Ordered for quick recovery first; OpenRouter's free router is the final safety net.
        // Free-tier routes only. Paid Groq/OpenAI API routes are never auto-selected.
        val defaults = listOf(
            FallbackTarget(AiProvider.GEMINI, "gemini-3.8-flash", "Gemini 3.8 Flash", "Cepat · prioritas utama", true),
            FallbackTarget(AiProvider.GEMINI, "gemini-4-hydrogen", "Gemini 4 Hydrogen", "Model generasi baru · periksa kuota API", true),
            FallbackTarget(AiProvider.GEMINI, "gemini-3.6-flash", "Gemini 3.6 Flash", "Cadangan Gemini", true),
            FallbackTarget(AiProvider.GEMINI, "gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "Ringan untuk tugas sederhana", true),
            FallbackTarget(AiProvider.OPENROUTER, "deepseek/deepseek-v4-flash:free", "DeepSeek V4 Flash", "Reasoning dan coding · free tier", true),
            FallbackTarget(AiProvider.OPENROUTER, "deepseek/deepseek-r1:free", "DeepSeek R1", "Reasoning · free tier", true),
            FallbackTarget(AiProvider.OPENROUTER, "qwen/qwen3.6-plus:free", "Qwen 3.6 Plus", "Coding dan agentic workflow · free tier", true),
            FallbackTarget(AiProvider.OPENROUTER, "minimax/minimax-m2.5:free", "MiniMax M2.5", "Coding dan produktivitas · free tier", true),
            FallbackTarget(AiProvider.OPENROUTER, "nvidia/nemotron-3-ultra-550b-a55b:free", "Nemotron 3 Ultra", "Reasoning panjang · free tier", true),
            FallbackTarget(AiProvider.OPENROUTER, "nvidia/nemotron-3.5-lightning:free", "Nemotron 3.5 Lightning", "Respons cepat · free tier", true),
            FallbackTarget(AiProvider.OPENROUTER, "openai/gpt-oss-120b:free", "GPT-OSS 120B", "Model umum dan reasoning · free route", true),
            FallbackTarget(AiProvider.OPENROUTER, "openrouter/free", "OpenRouter Free Router", "Router memilih model gratis yang tersedia", true)
        )
    }
}

data class ChatAttachment(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val mimeType: String,
    val base64Data: String = "",
    val textContent: String = ""
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
    val attachments: List<ChatAttachment> = emptyList()
)

data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Percakapan baru",
    val updatedAt: Long = System.currentTimeMillis(),
    val messages: List<ChatMessage> = emptyList()
)

data class PromptSkill(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val instructions: String
)

internal fun normalizeChatFontScale(value: Float): Float =
    value.coerceIn(0.8f, 1.4f)

internal fun effectiveRequestMode(selectedMode: ResponseMode, thinkingEnabled: Boolean): ResponseMode =
    if (thinkingEnabled) ResponseMode.DEEP else selectedMode

/** Keep entries suitable for the supported model catalogue. */
internal fun isSafeModelCatalogEntry(modelId: String): Boolean {
    val id = modelId.trim().lowercase()
    val excludedMarkers = listOf("abliterated", "uncensored", "unfiltered", "jailbreak")
    return id.isNotBlank() && excludedMarkers.none { id.contains(it) }
}

/** OpenRouter is queried for chat-completions endpoints; retain text-in/text-out models. */
internal fun isOpenRouterTextChatModel(
    modelId: String,
    inputModalities: List<String>,
    outputModalities: List<String>
): Boolean = isSafeModelCatalogEntry(modelId) &&
    inputModalities.any { it.equals("text", ignoreCase = true) } &&
    outputModalities.any { it.equals("text", ignoreCase = true) }

/** Exclude model listings that explicitly advertise unsafe bypass/adult variants. */
internal fun isNanoGptCatalogueModelAllowed(
    modelId: String,
    displayName: String = "",
    description: String = ""
): Boolean {
    val searchable = "$modelId $displayName $description".lowercase()
    val excludedMarkers = listOf(
        "abliterated", "uncensored", "unfiltered", "jailbreak",
        "nsfw", "porn", "hentai", "erotic", "sexual content"
    )
    return modelId.isNotBlank() && excludedMarkers.none { searchable.contains(it) }
}

/** Chat-capable OpenAI model families exposed by the account's /v1/models endpoint. */
internal fun isOpenAiChatModelId(modelId: String): Boolean {
    val id = modelId.trim().lowercase()
    val nonChatMarkers = listOf("audio", "realtime", "transcribe", "tts", "embedding", "moderation", "image")
    val chatFamily = id.startsWith("gpt-") ||
        id.startsWith("o1") ||
        id.startsWith("o3") ||
        id.startsWith("o4") ||
        id.startsWith("codex-") ||
        id.startsWith("chatgpt-")
    return isSafeModelCatalogEntry(id) && chatFamily && nonChatMarkers.none { id.contains(it) }
}

/** Provider/model combinations that expose a native server-side web search tool. */
internal fun supportsWebSearch(provider: AiProvider, model: String): Boolean {
    val id = model.trim()
    if (id.isBlank()) return false
    return when (provider) {
        AiProvider.GEMINI -> id.startsWith("gemini-", ignoreCase = true)
        AiProvider.OPENAI -> id.startsWith("gpt-", ignoreCase = true)
        AiProvider.OPENROUTER -> true // OpenRouter validates tool support on the selected model endpoint.
        AiProvider.GROQ -> id in setOf(
            "openai/gpt-oss-20b",
            "openai/gpt-oss-120b",
            "openai/gpt-oss-safeguard-20b"
        )
        AiProvider.NANOGPT -> false
    }
}

/** Detect explicit search requests and questions whose answers are time-sensitive. */
internal fun shouldUseWebSearch(prompt: String): Boolean {
    val normalized = prompt.lowercase().replace(Regex("\\s+"), " ")
    val triggers = listOf(
        "search", "searching", "browse", "browsing", "web search", "internet",
        "cari", "carikan", "cari di web", "cari di internet", "telusuri", "penelusuran",
        "terbaru", "terkini", "saat ini", "hari ini", "sekarang", "minggu ini", "bulan ini",
        "latest", "recent", "current", "currently", "today", "right now", "this week", "this month",
        "berita", "news", "harga", "kurs", "nilai tukar", "jadwal", "skor", "klasemen",
        "cuaca", "versi baru", "versi terbaru", "rilis terbaru", "update terbaru"
    )
    return triggers.any { trigger -> normalized.contains(trigger) }
}
