package com.novaai.core.util

import kotlinx.coroutines.CancellationException

/**
 * Typed application error surfaced to the UI. Never contains credentials.
 */
sealed class AppError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class Network(message: String = "Network request failed. Check your connection.", cause: Throwable? = null) : AppError(message, cause)
    class InvalidUrl(message: String = "The base URL is not a valid URL.", cause: Throwable? = null) : AppError(message, cause)
    class Auth(message: String = "Authentication failed. Check your API key.", cause: Throwable? = null) : AppError(message, cause)
    class Forbidden(message: String = "Access forbidden by the server (403).", cause: Throwable? = null) : AppError(message, cause)
    class NotFound(message: String = "Resource not found (404). Check the base URL and model name.", cause: Throwable? = null) : AppError(message, cause)
    class RateLimited(message: String = "Rate limited (429). Try again later.", cause: Throwable? = null) : AppError(message, cause)
    class Server(message: String = "Server error (5xx). The provider is having trouble.", cause: Throwable? = null) : AppError(message, cause)
    class BadRequest(message: String = "Bad request (400). Check model name and parameters.", cause: Throwable? = null) : AppError(message, cause)
    class Timeout(message: String = "Request timed out.", cause: Throwable? = null) : AppError(message, cause)
    class Parse(message: String = "Could not parse the provider response.", cause: Throwable? = null) : AppError(message, cause)
    class ProviderDisabled(message: String = "The selected provider is disabled.", cause: Throwable? = null) : AppError(message, cause)
    class NoWorkspace(message: String = "No workspace selected. Pick a project folder first.", cause: Throwable? = null) : AppError(message, cause)
    class File(message: String = "File operation failed.", cause: Throwable? = null) : AppError(message, cause)
    class InvalidToolCall(message: String = "The AI requested an invalid operation and it was blocked.", cause: Throwable? = null) : AppError(message, cause)
    class Cancelled(message: String = "Cancelled.") : AppError(message, null)
    class Unknown(message: String = "Unexpected error.", cause: Throwable? = null) : AppError(message, cause)

    val userMessage: String get() = message ?: "Unexpected error."

    companion object {
        fun fromThrowable(t: Throwable): AppError {
            if (t is CancellationException) return Cancelled()
            if (t is AppError) return t
            return Unknown(t.message ?: "Unexpected error.", t)
        }
    }
}
