package com.novaai.network

import com.novaai.core.util.AppError
import okhttp3.Response
import okhttp3.ResponseBody
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.job

/**
 * Server-Sent-Events reader for /chat/completions streaming.
 *
 * Handles the standard OpenAI format (`data: {...}` / `data: [DONE]`) and
 * tolerates providers that emit raw JSON lines without the `data:` prefix.
 * Blocking reads are unblocked by cancelling the OkHttp call when the calling
 * coroutine is cancelled.
 */
object SseParser {

    /** Reads all SSE events from [body], invoking [onData] for every JSON payload. */
    suspend fun read(body: ResponseBody, onData: (String) -> Unit) {
        withContext(Dispatchers.IO) {
            val source = body.source()
            while (currentCoroutineContext().isActive) {
                val line = source.readUtf8Line() ?: break
                val trimmed = line.trim()
                if (trimmed.isEmpty()) continue
                val data: String? = when {
                    trimmed.startsWith("data:") -> trimmed.removePrefix("data:").trim()
                    trimmed.startsWith('{') -> trimmed // lenient: raw JSON line
                    else -> null // event:, id:, retry: fields - ignore
                }
                if (data == null) continue
                if (data == "[DONE]") break
                if (data.isEmpty()) continue // keep-alive
                onData(data)
            }
        }
    }

    /** Maps an IOException thrown while streaming into a typed error. */
    fun mapIoError(e: IOException): AppError {
        val message = e.message?.lowercase() ?: ""
        return when {
            "timeout" in message -> AppError.Timeout(cause = e)
            "cancel" in message || "closed" in message -> AppError.Cancelled()
            else -> AppError.Network(cause = e)
        }
    }
}

/**
 * Executes an OkHttp [okhttp3.Call] and cancels it the moment the calling
 * coroutine is cancelled, so blocking reads return promptly.
 */
suspend fun <T> okhttp3.Call.executeWithCancellation(block: suspend (Response) -> T): T {
    val job = currentCoroutineContext().job
    val watcher = CoroutineScope(Dispatchers.IO).launch {
        job.join()
        cancel()
    }
    try {
        return withContext(Dispatchers.IO) {
            currentCoroutineContext().ensureActive()
            try {
                execute().use { block(it) }
            } catch (e: IOException) {
                if (!job.isActive) throw CancellationException("cancelled", e)
                throw e
            }
        }
    } finally {
        watcher.cancel()
    }
}
