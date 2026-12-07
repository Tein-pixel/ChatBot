package com.tein.ai

import java.util.UUID

enum class AiProvider(
    val id: String,
    val label: String,
    val defaultModel: String,
    val models: List<String>
) {
    GEMINI("gemini", "Gemini", "gemini-3.5-flash", listOf(
        "gemini-3.5-flash",
        "gemini-3.8-flash",
        "gemini-3.7-flash"
    )),
    GROQ("groq", "Groq", "openai/gpt-oss-20b", listOf(
        "openai/gpt-oss-20b",
        "openai/gpt-oss-120b"
    )),
    OPENROUTER("openrouter", "OpenRouter", "nvidia/nemotron-3.5-lightning:free", listOf(
        "nvidia/nemotron-3.5-lightning:free",
        "google/gemma-4-31b-it:free",
        "openrouter/free",
        "nvidia/nemotron-3.5-super-vl:free",
        "baidu/ernie-5.5-flash-preview-20261110:free"
    ));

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
        val defaults = listOf(
            FallbackTarget(AiProvider.GROQ, "openai/gpt-oss-20b", "Groq · GPT-OSS 20B", "Prioritas cepat · penggunaan mengikuti kuota/billing akun Groq", false),
            FallbackTarget(AiProvider.GROQ, "openai/gpt-oss-120b", "Groq · GPT-OSS 120B", "Kualitas lebih tinggi · penggunaan mengikuti kuota/billing akun Groq", false),
            FallbackTarget(AiProvider.OPENROUTER, "nvidia/nemotron-3.5-lightning:free", "Nemotron 3.5 Lightning", "Gratis · jalur cepat untuk tugas agentic", true),
            FallbackTarget(AiProvider.OPENROUTER, "google/gemma-4-31b-it:free", "Gemma 4 31B IT", "Gratis · kuat untuk coding dan analisis", true),
            FallbackTarget(AiProvider.GEMINI, "gemini-3.8-flash", "Gemini 3.8 Flash", "Cadangan Gemini · lebih kuat untuk tugas panjang", true),
            FallbackTarget(AiProvider.OPENROUTER, "openrouter/free", "OpenRouter Free Router", "Penyelamat terakhir · memilih model gratis yang tersedia", true)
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
