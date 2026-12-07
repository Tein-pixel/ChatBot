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
        "gemini-3.8-flash",
        "gemini-3.6-flash",
        "gemini-3.5-flash",
        "gemini-3.5-flash-lite",
        "gemini-3-flash-preview"
    ), true),
    GROQ("groq", "Groq", "openai/gpt-oss-20b", listOf(
        "openai/gpt-oss-20b",
        "openai/gpt-oss-120b"
    ), false),
    OPENROUTER("openrouter", "OpenRouter", "nvidia/nemotron-3-ultra-550b-a55b:free", listOf(
        "nvidia/nemotron-3-ultra-550b-a55b:free",
        "baidu/ernie-5.5-flash-preview:free",
        "nvidia/nemotron-3.5-super-vl:free",
        "nvidia/nemotron-3.5-lightning:free",
        "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free",
        "recursive/flint-v1.1:free",
        "google/gemma-4-26b-a4b-it:free",
        "openrouter/free"
    ), true),
    OPENAI("openai", "OpenAI", "gpt-6.1-terra", listOf(
        "gpt-6.2-astra",
        "gpt-6.2-sol",
        "gpt-6.1-terra",
        "gpt-6-luna"
    ), false);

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
            FallbackTarget(AiProvider.GEMINI, "gemini-3.8-flash", "Gemini 3.8 Flash", "Prioritas utama · Flash terbaru dengan Free Tier", true),
            FallbackTarget(AiProvider.GEMINI, "gemini-3.6-flash", "Gemini 3.6 Flash", "Cadangan Gemini · Free Tier", true),
            FallbackTarget(AiProvider.OPENROUTER, "nvidia/nemotron-3-ultra-550b-a55b:free", "Nemotron 3 Ultra", "Reasoning/coding panjang · gratis dengan rate limit", true),
            FallbackTarget(AiProvider.OPENROUTER, "baidu/ernie-5.5-flash-preview:free", "ERNIE 5.5 Flash Preview", "Model cepat coding/agent · masih Preview", true),
            FallbackTarget(AiProvider.OPENROUTER, "nvidia/nemotron-3.5-super-vl:free", "Nemotron 3.5 Super VL", "Multimodal · input gambar/dokumen", true),
            FallbackTarget(AiProvider.OPENROUTER, "nvidia/nemotron-3.5-lightning:free", "Nemotron 3.5 Lightning", "Prioritas throughput dan respons cepat", true),
            FallbackTarget(AiProvider.OPENROUTER, "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free", "Nemotron 3 Nano Omni", "Multimodal ringan · availability dapat berubah", true),
            FallbackTarget(AiProvider.OPENROUTER, "recursive/flint-v1.1:free", "Flint 1.1", "Spesialis coding agent · masih baru", true),
            FallbackTarget(AiProvider.OPENROUTER, "google/gemma-4-26b-a4b-it:free", "Gemma 4 26B A4B IT", "Model umum multimodal · gratis", true),
            FallbackTarget(AiProvider.GEMINI, "gemini-3.5-flash", "Gemini 3.5 Flash", "Cadangan generasi sebelumnya · Free Tier", true),
            FallbackTarget(AiProvider.GEMINI, "gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "Ringan untuk tugas sederhana", true),
            FallbackTarget(AiProvider.GEMINI, "gemini-3-flash-preview", "Gemini 3 Flash Preview", "Model preview lama · prioritas rendah", true),
            FallbackTarget(AiProvider.OPENROUTER, "openrouter/free", "OpenRouter Free Router", "Penyelamat terakhir · router memilih model gratis yang cocok", true)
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
