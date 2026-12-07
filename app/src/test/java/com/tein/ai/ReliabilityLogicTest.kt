package com.tein.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReliabilityLogicTest {
    @Test
    fun selectedResponseModeIsPreserved() {
        assertEquals(ResponseMode.FAST, effectiveRequestMode(ResponseMode.FAST, false))
        assertEquals(ResponseMode.BALANCED, effectiveRequestMode(ResponseMode.BALANCED, false))
        assertEquals(ResponseMode.DEEP, effectiveRequestMode(ResponseMode.DEEP, false))
    }

    @Test
    fun thinkingChipOverridesToDeepMode() {
        assertEquals(ResponseMode.DEEP, effectiveRequestMode(ResponseMode.FAST, true))
        assertEquals(ResponseMode.DEEP, effectiveRequestMode(ResponseMode.BALANCED, true))
    }

    @Test
    fun geminiStopIsACompletedResponse() {
        assertTrue(StreamFinishReason.gemini("STOP").completed)
    }

    @Test
    fun geminiMaxTokensIsNotACompletedResponse() {
        val result = StreamFinishReason.gemini("MAX_TOKENS")
        assertFalse(result.completed)
        assertEquals(408, result.statusCode)
        assertTrue(result.message.contains("belum lengkap"))
        assertFalse(StreamFinishReason.gemini("FINISH_REASON_MAX_TOKENS").completed)
    }

    @Test
    fun geminiContinuationIsNotACompletedResponse() {
        assertFalse(StreamFinishReason.gemini("FINISH_REASON_CONTINUATION").completed)
    }

    @Test
    fun compatibleStopIsCompleteAndLengthIsTruncated() {
        assertTrue(StreamFinishReason.compatible("stop").completed)
        val result = StreamFinishReason.compatible("length")
        assertFalse(result.completed)
        assertEquals(408, result.statusCode)
    }

    @Test
    fun unsupportedToolCallsAreNotReportedAsCompleteText() {
        val result = StreamFinishReason.compatible("tool_calls")
        assertFalse(result.completed)
        assertEquals(422, result.statusCode)
    }
}
