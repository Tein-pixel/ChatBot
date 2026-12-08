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

    @Test
    fun streamingUiUpdatesAreThrottledWithoutDroppingFirstUpdate() {
        assertTrue(shouldPublishStreamUpdate(nowMillis = 100L, lastPublishedAt = 0L))
        assertFalse(shouldPublishStreamUpdate(nowMillis = 140L, lastPublishedAt = 100L))
        assertTrue(shouldPublishStreamUpdate(nowMillis = 175L, lastPublishedAt = 100L))
    }

    @Test
    fun fallbackBackoffIsExponentialForTransientFailuresOnly() {
        assertEquals(1_000L, fallbackRetryDelayMillis(ProviderApiException(429, "", "rate limit"), 0))
        assertEquals(2_000L, fallbackRetryDelayMillis(ProviderApiException(429, "", "rate limit"), 1))
        assertEquals(4_000L, fallbackRetryDelayMillis(ProviderApiException(429, "", "rate limit"), 2))
        assertEquals(500L, fallbackRetryDelayMillis(ProviderApiException(503, "", "unavailable"), 0))
        assertEquals(1_000L, fallbackRetryDelayMillis(ProviderApiException(503, "", "unavailable"), 1))
        assertEquals(0L, fallbackRetryDelayMillis(ProviderApiException(400, "", "bad request"), 0))
    }

    @Test
    fun providerErrorJsonIsShownAsReadableMessage() {
        val detail = """{"error":{"code":503,"message":"This model is currently experiencing high demand. Please try again later.","status":"UNAVAILABLE"}}"""
        assertEquals(
            "This model is currently experiencing high demand. Please try again later.",
            conciseProviderErrorDetail(detail)
        )
    }

    @Test
    fun malformedProviderErrorFallsBackToFirstUsefulLine() {
        assertEquals("temporary upstream failure", conciseProviderErrorDetail("temporary upstream failure\\nmore detail"))
        assertEquals("", conciseProviderErrorDetail("  "))
    }
}
