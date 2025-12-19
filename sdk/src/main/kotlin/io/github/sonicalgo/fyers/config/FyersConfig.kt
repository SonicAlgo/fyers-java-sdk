package io.github.sonicalgo.fyers.config

import io.github.sonicalgo.core.config.HttpSdkConfig

/**
 * Configuration for a Fyers SDK instance.
 *
 * Created via [io.github.sonicalgo.fyers.Fyers.Builder] and holds all configuration
 * for a single SDK instance.
 *
 * ## Thread Safety
 *
 * The [appId] and [accessToken] properties are marked `@Volatile` to ensure visibility
 * across threads. However, this class is NOT fully thread-safe. If you need to update
 * both properties atomically, you must provide external synchronization.
 *
 * For typical usage patterns (setting token once after login, or refreshing token),
 * the `@Volatile` annotation provides sufficient thread safety.
 *
 * @property appId App ID (client_id) for Fyers API (mutable for late configuration)
 * @property accessToken OAuth access token (mutable for token refresh)
 * @property loggingEnabled Enable HTTP request/response logging
 * @property rateLimitRetries Number of retries on rate limit (0-5)
 * @property connectTimeoutMs Connection timeout in milliseconds
 * @property readTimeoutMs Read timeout in milliseconds
 * @property writeTimeoutMs Write timeout in milliseconds
 */
class FyersConfig internal constructor(
    @Volatile var appId: String = "",
    @Volatile var accessToken: String = "",
    override val loggingEnabled: Boolean = false,
    override val rateLimitRetries: Int = 0,
    override val connectTimeoutMs: Long = FyersConstants.CONNECT_TIMEOUT_MS,
    override val readTimeoutMs: Long = FyersConstants.READ_TIMEOUT_MS,
    override val writeTimeoutMs: Long = FyersConstants.WRITE_TIMEOUT_MS
) : HttpSdkConfig {
    init {
        require(rateLimitRetries in 0..5) { "rateLimitRetries must be between 0 and 5" }
    }
}
