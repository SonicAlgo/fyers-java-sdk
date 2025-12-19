package io.github.sonicalgo.fyers.exception

import io.github.sonicalgo.core.exception.SdkException

/**
 * Exception for Fyers HTTP API errors.
 *
 * Extends [SdkException] to provide common error categorization methods
 * like [isRateLimitError], [isAuthenticationError], [isValidationError], etc.
 *
 * The message contains the raw response body from the API for debugging.
 *
 * Example usage:
 * ```kotlin
 * try {
 *     fyers.getProfile()
 * } catch (e: FyersApiException) {
 *     when {
 *         e.isRateLimitError -> println("Rate limited, retry later")
 *         e.isAuthenticationError -> println("Invalid credentials")
 *         e.isValidationError -> println("Bad request parameters")
 *         e.isServerError -> println("Server error, try again")
 *         else -> println("Error: ${e.message}")
 *     }
 * }
 * ```
 *
 * @property httpStatusCode HTTP status code returned by the API
 * @param message Raw response body from the API
 */
class FyersApiException(
    message: String?,
    httpStatusCode: Int? = null,
    cause: Throwable? = null
) : SdkException(message, httpStatusCode, cause)
