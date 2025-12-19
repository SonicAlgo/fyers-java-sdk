package io.github.sonicalgo.fyers.websocket

import io.github.sonicalgo.fyers.config.FyersConfig
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.config.FyersWebSocketConfig
import okhttp3.OkHttpClient
import io.github.sonicalgo.core.websocket.BaseWebSocketClient as CoreBaseWebSocketClient

/**
 * Base class for Fyers WebSocket clients.
 *
 * Provides Fyers-specific WebSocket functionality:
 * - Access to [FyersConfig] for credentials (appId, accessToken)
 * - Credential validation helper
 * - Fyers-specific reconnection delays
 *
 * @param httpClient OkHttpClient configured for WebSocket connections
 * @param fyersConfig Fyers configuration for credentials
 * @param wsConfig WebSocket-specific configuration
 * @param clientName Name used for the reconnection thread
 */
abstract class BaseWebSocketClient(
    httpClient: OkHttpClient,
    protected val fyersConfig: FyersConfig,
    protected val wsConfig: FyersWebSocketConfig,
    clientName: String
) : CoreBaseWebSocketClient(
    httpClient = httpClient,
    config = wsConfig,
    clientName = clientName,
    initialReconnectDelayMs = FyersConstants.WEBSOCKET_RECONNECT_INITIAL_DELAY_MS,
    maxReconnectDelayMs = FyersConstants.WEBSOCKET_RECONNECT_MAX_DELAY_MS
) {

    /**
     * Checks if credentials (appId and accessToken) are missing or blank.
     *
     * @return true if credentials are missing, false if valid
     */
    protected fun hasCredentialsError(): Boolean {
        return fyersConfig.appId.isBlank() || fyersConfig.accessToken.isBlank()
    }

    /**
     * Returns Authorization header for WebSocket handshake.
     * Fyers requires the access token in the Authorization header during connection.
     */
    override fun getHeaders(): Map<String, String> {
        return mapOf("Authorization" to fyersConfig.accessToken)
    }
}
