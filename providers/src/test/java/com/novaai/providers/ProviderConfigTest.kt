package com.novaai.providers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderConfigTest {

    @Test
    fun `chat completions url normalizes trailing slash`() {
        val endpoint = ProviderConfig(
            name = "x", baseUrl = "https://example.com/v1/", model = "m",
        ).toEndpoint("sk-1")
        assertEquals("https://example.com/v1/chat/completions", endpoint.chatCompletionsUrl)
    }

    @Test
    fun `url already ending in chat completions is kept`() {
        val endpoint = ProviderConfig(
            name = "x", baseUrl = "https://example.com/v1/chat/completions", model = "m",
        ).toEndpoint("sk-1")
        assertEquals("https://example.com/v1/chat/completions", endpoint.chatCompletionsUrl)
    }

    @Test
    fun `endpoint carries model temperature and headers`() {
        val endpoint = ProviderConfig(
            name = "x",
            baseUrl = "https://example.com/v1",
            model = "model-x",
            temperature = 1.1,
            maxTokens = 500,
            customHeaders = mapOf("X-Test" to "yes"),
        ).toEndpoint("sk-secret")
        assertEquals("model-x", endpoint.model)
        assertEquals(1.1, endpoint.temperature, 0.001)
        assertEquals(500, endpoint.maxTokens)
        assertEquals("sk-secret", endpoint.apiKey)
        assertEquals("yes", endpoint.extraHeaders["X-Test"])
    }
}
