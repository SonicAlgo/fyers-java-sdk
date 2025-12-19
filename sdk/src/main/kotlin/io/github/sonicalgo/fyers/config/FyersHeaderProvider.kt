package io.github.sonicalgo.fyers.config

import io.github.sonicalgo.core.client.HeaderProvider

/**
 * Header provider for Fyers API requests.
 *
 * This is a minimal implementation since [FyersHttpClientProvider] handles
 * endpoint-aware authentication with support for:
 * - Auth-exempt endpoints (login, OTP verification)
 * - Bearer token endpoints (token exchange)
 * - Standard appId:accessToken authentication
 *
 * @see FyersHttpClientProvider
 */
internal class FyersHeaderProvider : HeaderProvider {

    /**
     * Returns empty headers.
     *
     * Authentication headers are handled by [FyersHttpClientProvider]'s
     * endpoint-aware interceptor which supports auth-exempt endpoints
     * and bearer token authentication.
     *
     * @return Empty map (headers added by interceptor)
     */
    override fun getHeaders(): Map<String, String> = emptyMap()
}
