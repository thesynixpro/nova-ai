package com.novaai.network

import com.novaai.core.util.AppError
import com.novaai.network.model.ChatMessage
import com.novaai.network.model.OpenAIEndpoint
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * Verifies the OpenAI-compatible client against a mock server: JSON responses,
 * SSE streaming, tool-call deltas, error mapping and timeout handling.
 */
class OpenAIClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: OpenAIClient

    private val endpoint: OpenAIEndpoint
        get() = OpenAIEndpoint(
            baseUrl = server.url("/v1").toString().trimEnd('/'),
            apiKey = "sk-test",
            model = "mock-model",
            temperature = 0.2,
            timeoutSeconds = 10,
            stream = true,
        )

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = OpenAIClient()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `non-streaming completion parses response`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("""{"id":"chatcmpl-1","choices":[{"index":0,"message":{"role":"assistant","content":"Hello from mock"},"finish_reason":"stop"}],"usage":{"total_tokens":10}}"""),
        )
        val response = client.chat(
            endpoint = endpoint,
            messages = listOf(ChatMessage.user("hi")),
        )
        assertEquals("Hello from mock", response.choices.first().message?.content)
        val recorded = server.takeRequest()
        assertEquals("Bearer sk-test", recorded.getHeader("Authorization"))
        assertTrue(recorded.body.readUtf8().contains("\"model\":\"mock-model\""))
    }

    @Test
    fun `streaming parses SSE chunks and tool call deltas`() = runBlocking {
        val sse = buildString {
            append("data: {\"choices\":[{\"delta\":{\"role\":\"assistant\",\"content\":\"Let\"}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{\"content\":\" me\"}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{\"tool_calls\":[{\"index\":0,\"id\":\"call_1\",\"function\":{\"name\":\"list_files\",\"arguments\":\"{\\\"path\\\":\\\"\\\"}\"}}]}}]}\n\n")
            append("data: [DONE]\n\n")
        }
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody(sse),
        )

        val collected = StringBuilder()
        val outcome = client.streamChat(
            endpoint = endpoint,
            messages = listOf(ChatMessage.user("list files")),
            onDelta = { collected.append(it) },
        )
        assertEquals("Let me", collected.toString())
        assertEquals("Let me", outcome.content)
        assertEquals(1, outcome.toolCalls?.size)
        assertEquals("list_files", outcome.toolCalls!![0].function.name)
        assertEquals("""{"path":""}""", outcome.toolCalls!![0].function.arguments)
    }

    @Test
    fun `partial tool call arguments are accumulated across deltas`() = runBlocking {
        val sse = buildString {
            append("data: {\"choices\":[{\"delta\":{\"tool_calls\":[{\"index\":0,\"id\":\"c1\",\"function\":{\"name\":\"edit_file\",\"arguments\":\"{\\\"path\\\":\\\"a.txt\\\",\\\"old\\\":\\\"x\\\"\"}}]}}]}\n\n")
            append("data: {\"choices\":[{\"delta\":{\"tool_calls\":[{\"index\":0,\"function\":{\"arguments\":\"\\\",\\\"new\\\":\\\"y\\\"}\"}}]}}]}\n\n")
            append("data: [DONE]\n\n")
        }
        server.enqueue(MockResponse().setBody(sse))
        val outcome = client.streamChat(endpoint = endpoint, messages = listOf(ChatMessage.user("edit")))
        val args = outcome.toolCalls!![0].function.arguments
        assertTrue(args.contains("\"path\":\"a.txt\""))
        assertTrue(args.contains("\"new\":\"y\""))
    }

    @Test
    fun `401 maps to Auth error`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"error":{"message":"Incorrect API key","type":"invalid_request_error","code":"invalid_api_key"}}"""),
        )
        try {
            client.chat(endpoint = endpoint, messages = listOf(ChatMessage.user("x")))
            fail("expected AppError.Auth")
        } catch (e: AppError.Auth) {
            assertTrue(e.userMessage.contains("Incorrect API key"))
        }
    }

    @Test
    fun `429 maps to RateLimited`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429).setBody("""{"error":{"message":"rate limited"}}"""))
        try {
            client.chat(endpoint = endpoint, messages = listOf(ChatMessage.user("x")))
            fail("expected AppError.RateLimited")
        } catch (e: AppError.RateLimited) {
            // ok
        }
    }

    @Test
    fun `timeout produces typed timeout error`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setSocketPolicy(SocketPolicy.NO_RESPONSE),
        )
        try {
            client.chat(
                endpoint = endpoint.copy(timeoutSeconds = 1),
                messages = listOf(ChatMessage.user("x")),
            )
            fail("expected AppError.Timeout")
        } catch (e: AppError.Timeout) {
            // ok
        }
    }

    @Test
    fun `streaming interruption recovers as cancel-able`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody("data: {\"choices\":[{\"delta\":{\"content\":\"partial\"}}]}\n\n"),
        )
        val outcome = client.streamChat(endpoint = endpoint, messages = listOf(ChatMessage.user("x")))
        assertEquals("partial", outcome.content)
    }
}
