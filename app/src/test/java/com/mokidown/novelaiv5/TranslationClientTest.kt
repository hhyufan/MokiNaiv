package com.mokidown.novelaiv5

import com.mokidown.novelaiv5.data.GoogleTranslationClient
import com.mokidown.novelaiv5.data.GoogleTranslationException
import com.mokidown.novelaiv5.data.TranslationLengthException
import com.mokidown.novelaiv5.data.TranslationProvider
import com.mokidown.novelaiv5.data.TranslationSettings
import com.mokidown.novelaiv5.parser.PromptLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

class TranslationClientTest {
    @Test
    fun defaultGoogleBatchesInOneRequestWithoutAKey() {
        lateinit var request: Stub
        val translated = GoogleTranslationClient.translate(TranslationSettings(), PromptLanguage.ENGLISH, listOf("晨光", "温室")) { url ->
            assertEquals("translate.googleapis.com", url.host)
            assertEquals("/translate_a/t", url.path)
            assertTrue("sl=zh-CN&tl=en" in url.query)
            assertTrue("q=%E6%99%A8%E5%85%89&q=%E6%B8%A9%E5%AE%A4" in url.query)
            Stub(url, """["Morning light",["Greenhouse","zh-CN"]]""").also { request = it }
        }
        assertEquals(listOf("Morning light", "Greenhouse"), translated)
        assertEquals("GET", request.requestMethod)
        assertEquals("MokiNaiv/Android", request.getRequestProperty("User-Agent"))
        assertNull(request.getRequestProperty("X-Goog-Api-Key"))
    }

    @Test
    fun rateLimitReturnsRetryAfterWithoutParsingTheHtmlBlockPage() {
        val error = assertThrows(GoogleTranslationException::class.java) {
            GoogleTranslationClient.translate(TranslationSettings(), PromptLanguage.ENGLISH, listOf("晨光")) { url ->
                Stub(url, "<html>Too many requests</html>", status = 429, retryAfter = "120")
            }
        }
        assertEquals(429, error.status)
        assertEquals(120_000L, error.retryAfterMillis)
    }

    @Test
    fun webBatchBudgetAccountsForPercentEncodedChinese() {
        val line = "雨".repeat(400)
        assertEquals(listOf(listOf(line), listOf(line)), GoogleTranslationClient.batches(listOf(line, line), web = true))
        assertThrows(TranslationLengthException::class.java) {
            GoogleTranslationClient.batches(listOf("雨".repeat(700)), web = true)
        }
    }

    @Test
    fun configuredCompatibleEndpointsSendOrderedJsonAndCredentials() {
        val supplied = listOf("one", "two")
        lateinit var request: Stub
        val cloud = TranslationSettings(TranslationProvider.GOOGLE_COMPATIBLE, "https://example.test/translate", apiKey = "test-key")
        val result = GoogleTranslationClient.translate(cloud, PromptLanguage.CHINESE, supplied) { url ->
            Stub(url, """{"data":{"translations":[{"translatedText":"一"},{"translatedText":"二 &amp; 三"}]}}""").also { request = it }
        }
        assertEquals(listOf("一", "二 & 三"), result)
        assertEquals("test-key", request.getRequestProperty("X-Goog-Api-Key"))
        assertTrue(""""q":["one","two"]""" in request.body.toString("UTF-8"))

        val chat = TranslationSettings(TranslationProvider.CHAT_COMPATIBLE, "https://example.test/v1", "test-model", "test-key")
        val chatResult = GoogleTranslationClient.translate(chat, PromptLanguage.CHINESE, supplied) { url ->
            assertEquals("/v1/chat/completions", url.path)
            Stub(url, """{"choices":[{"message":{"content":"[\"一\",\"二\"]"}}]}""").also { request = it }
        }
        assertEquals(listOf("一", "二"), chatResult)
        assertEquals("Bearer test-key", request.getRequestProperty("Authorization"))
        assertTrue(""""model":"test-model"""" in request.body.toString("UTF-8"))
    }

    private class Stub(
        url: URL,
        private val response: String,
        private val status: Int = HTTP_OK,
        private val retryAfter: String? = null,
    ) : HttpURLConnection(url) {
        val body = ByteArrayOutputStream()
        override fun disconnect() = Unit
        override fun usingProxy() = false
        override fun connect() = Unit
        override fun getResponseCode() = status
        override fun getHeaderField(name: String?) = if (name == "Retry-After") retryAfter else null
        override fun getOutputStream() = body
        override fun getInputStream() = response.byteInputStream()
    }
}
