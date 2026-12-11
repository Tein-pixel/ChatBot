package com.tein.ai

internal data class FinishDecision(
    val completed: Boolean,
    val statusCode: Int = 0,
    val message: String = "",
    val outputLimit: Boolean = false)

internal object StreamFinishReason {
    fun gemini(reason: String): FinishDecision {
        val normalized = reason.trim().uppercase().removePrefix("FINISH_REASON_")
        return when (normalized) {
            "", "UNSPECIFIED" -> FinishDecision(completed = false)
            "STOP" -> FinishDecision(completed = true)
            "MAX_TOKENS", "CONTINUATION" -> FinishDecision(
                completed = false,
                statusCode = 408,
                message = "Batas panjang respons tercapai.",
                outputLimit = true
            )
            else -> FinishDecision(false, 422,
                "Gemini menghentikan respons dengan alasan $normalized.")
        }
    }

    fun compatible(reason: String): FinishDecision = when (reason.trim().lowercase()) {
        "", "null" -> FinishDecision(completed = false)
        "stop", "eos_token", "end_turn", "completed" -> FinishDecision(completed = true)
        "length", "max_tokens" -> FinishDecision(
            completed = false,
            statusCode = 408,
            message = "Batas panjang respons tercapai.",
            outputLimit = true
        )
        "content_filter" -> FinishDecision(false, 422,
            "Provider menghentikan keluaran karena filter konten.")
        "tool_calls", "function_call" -> FinishDecision(false, 422,
            "Model meminta pemanggilan tool/function yang belum didukung oleh Tein AI.")
        else -> FinishDecision(completed = false)
    }
}
