package com.tein.ai

import java.util.UUID

enum class AiProvider(
    val id: String,
    val label: String,
    val defaultModel: String,
    val models: List<String>
) {
    GEMINI("gemini", "Gemini", "gemini-2.5-flash", listOf(
        "gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash"
    )),
    GROQ("groq", "Groq", "llama-3.3-70b-versatile", listOf(
        "llama-3.3-70b-versatile", "openai/gpt-oss-20b", "meta-llama/llama-4-scout-17b-16e-instruct"
    )),
    OPENROUTER("openrouter", "OpenRouter", "openrouter/auto", listOf(
        "openrouter/auto", "openai/gpt-4o-mini", "google/gemini-2.5-flash"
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
