package com.tein.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ReliabilityLogicTest {
    @Test
    fun chatFontScaleIsClampedToSupportedRange() {
        assertEquals(0.8f, normalizeChatFontScale(0.2f))
        assertEquals(1.0f, normalizeChatFontScale(1.0f))
        assertEquals(1.4f, normalizeChatFontScale(2.0f))
    }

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
    fun modelCatalogKeepsNormalIdsAndFiltersUnsafeMarketingVariants() {
        assertTrue(isSafeModelCatalogEntry("deepseek/deepseek-v4.1-flash-1017"))
        assertTrue(isSafeModelCatalogEntry("nvidia/nemotron-3.5-lightning:free"))
        assertFalse(isSafeModelCatalogEntry("vendor/model-abliterated"))
        assertFalse(isSafeModelCatalogEntry("vendor/model-uncensored"))
    }

    @Test
    fun openRouterCatalogIncludesAllTextChatModelsRegardlessOfPrice() {
        assertTrue(isOpenRouterTextChatModel(
            "deepseek/deepseek-v4.1-flash-1017", listOf("text"), listOf("text")
        ))
        assertTrue(isOpenRouterTextChatModel(
            "provider/new-free-model:free", listOf("text", "image"), listOf("text")
        ))
        assertFalse(isOpenRouterTextChatModel(
            "provider/image-only", listOf("image"), listOf("text")
        ))
        assertFalse(isOpenRouterTextChatModel(
            "provider/audio-output", listOf("text"), listOf("audio")
        ))
        assertFalse(isOpenRouterTextChatModel("", listOf("text"), listOf("text")))
    }

    @Test
    fun nanoGptCatalogFiltersModelDescriptorsMarkedUncensoredOrAdult() {
        assertTrue(isNanoGptCatalogueModelAllowed("z-ai/glm-5.3", "GLM 5.3", "Open-source text model"))
        assertFalse(isNanoGptCatalogueModelAllowed("vendor/model-uncensored"))
        assertFalse(isNanoGptCatalogueModelAllowed("vendor/model-abliterated", "Abliterated model"))
        assertFalse(isNanoGptCatalogueModelAllowed("vendor/regular", "Regular model", "Designed for NSFW content"))
        assertFalse(isNanoGptCatalogueModelAllowed("", "Missing model"))
    }

    @Test
    fun nanoGptIsNotIncludedInFreeFallbackOrWebSearch() {
        assertFalse(AiProvider.NANOGPT.freeFallbackAllowed)
        assertFalse(supportsWebSearch(AiProvider.NANOGPT, "z-ai/glm-5.3"))
    }

    @Test
    fun openAiCatalogIncludesReasoningAndCodexChatFamilies() {
        assertTrue(isOpenAiChatModelId("gpt-5"))
        assertTrue(isOpenAiChatModelId("o3-mini"))
        assertTrue(isOpenAiChatModelId("o4-mini"))
        assertTrue(isOpenAiChatModelId("codex-mini"))
        assertFalse(isOpenAiChatModelId("gpt-audio"))
        assertFalse(isOpenAiChatModelId("text-embedding-3-large"))
        assertFalse(isOpenAiChatModelId("dall-e-3"))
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
        assertTrue(result.outputLimit)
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
        assertTrue(result.outputLimit)
    }

    @Test
    fun outputBudgetsScaleWithResponseMode() {
        assertEquals(4096, responseOutputTokenLimit(ResponseMode.FAST))
        assertEquals(8192, responseOutputTokenLimit(ResponseMode.BALANCED))
        assertEquals(12288, responseOutputTokenLimit(ResponseMode.DEEP))
    }

    @Test
    fun zipArchiveExtractsTextAndSourceFilesForEveryProviderPayload() {
        val archive = ByteArrayOutputStream()
        ZipOutputStream(archive).use { zip ->
            zip.putNextEntry(ZipEntry("src/Main.kt"))
            zip.write("fun main() = println(\"hello from zip\")".toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("README.md"))
            zip.write("# Project notes".toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("assets/image.png"))
            zip.write(byteArrayOf(0, 1, 2, 3))
            zip.closeEntry()
        }
        val extracted = extractTextFromZip("sample-project.zip", archive.toByteArray())
        assertTrue(extracted.contains("src/Main.kt"))
        assertTrue(extracted.contains("hello from zip"))
        assertTrue(extracted.contains("Project notes"))
        assertFalse(extracted.contains("image.png"))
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
        assertEquals("temporary upstream failure", conciseProviderErrorDetail("temporary upstream failure"))
        assertEquals("", conciseProviderErrorDetail("  "))
    }

    @Test
    fun webSearchSupportIsProviderAndModelAware() {
        assertTrue(supportsWebSearch(AiProvider.GEMINI, "gemini-3.5-flash"))
        assertTrue(supportsWebSearch(AiProvider.OPENAI, "gpt-6.1-terra"))
        assertTrue(supportsWebSearch(AiProvider.OPENROUTER, "deepseek/deepseek-v4-flash:free"))
        assertTrue(supportsWebSearch(AiProvider.GROQ, "openai/gpt-oss-20b"))
        assertFalse(supportsWebSearch(AiProvider.GROQ, "llama-3.3-70b-versatile"))
        assertFalse(supportsWebSearch(AiProvider.GEMINI, ""))
    }

    @Test
    fun webSearchIntentDetectsExplicitSearchAndCurrentInformation() {
        assertTrue(shouldUseWebSearch("coba searching dulu"))
        assertTrue(shouldUseWebSearch("cari berita terbaru hari ini"))
        assertTrue(shouldUseWebSearch("Who is the current CEO?"))
        assertFalse(shouldUseWebSearch("Jelaskan fotosintesis dengan sederhana"))
    }
}
