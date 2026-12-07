package com.tein.ai

import java.util.UUID

enum class AiProvider(
    val id: String,
    val label: String,
    val defaultModel: String,
    val models: List<String>
) {
    GEMINI("gemini", "Gemini", "gemini-3.8-flash", listOf(
        "gemini-3.8-flash",
        "gemini-3.7-flash"
    )),
    GROQ("groq", "Groq", "openai/gpt-oss-120b", listOf(
        "openai/gpt-oss-120b",
        "openai/gpt-oss-20b",
        "qwen/qwen3.8-27b"
    )),
    OPENROUTER("openrouter", "OpenRouter", "openrouter/free", listOf(
        "openrouter/free",
        "nvidia/nemotron-3-ultra-550b-a55b:free",
        "baidu/ernie-5.5-flash-preview:free",
        "nvidia/nemotron-3.5-super-vl:free",
        "nvidia/nemotron-3.5-lightning:free",
        "particle-ai/particle-1:free",
        "recursive/flint-v1.1:free"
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
