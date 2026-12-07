package com.tein.ai

/**
 * Bounds the amount of conversation sent to a provider while preserving the full
 * local transcript. The newest message is always retained so a new prompt or
 * its current attachments are never silently discarded.
 */
internal object ContextWindowManager {
    const val MAX_MESSAGES = 16
    const val MAX_HISTORY_CHARACTERS = 48_000

    fun select(messages: List<ChatMessage>): List<ChatMessage> {
        val eligible = messages.filter { it.role == "user" || it.role == "assistant" }
        if (eligible.isEmpty()) return emptyList()

        val recent = eligible.takeLast(MAX_MESSAGES)
        val selected = mutableListOf<ChatMessage>()
        var usedCharacters = 0

        for (message in recent.asReversed()) {
            if (selected.size >= MAX_MESSAGES) break
            val messageSize = message.content.length + message.attachments.sumOf { attachment ->
                attachment.name.length + attachment.textContent.length
            }
            // Always keep the newest user message, including its image/file attachments.
            if (selected.isNotEmpty() &&
                usedCharacters + messageSize > MAX_HISTORY_CHARACTERS
            ) break

            selected.add(message)
            usedCharacters += messageSize
        }

        return selected.asReversed().dropWhile { it.role == "assistant" }
    }
}
