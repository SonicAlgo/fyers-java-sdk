package io.github.sonicalgo.fyers.config

import io.github.sonicalgo.core.config.WebSocketSdkConfig

/**
 * WebSocket configuration for Fyers SDK.
 *
 * Created via [io.github.sonicalgo.fyers.Fyers.createMarketFeedClient],
 * [io.github.sonicalgo.fyers.Fyers.createTbtStreamClient], or
 * [io.github.sonicalgo.fyers.Fyers.createOrderStreamClient] with custom settings.
 *
 * @property maxReconnectAttempts Maximum reconnection attempts (1-20)
 * @property autoReconnectEnabled Enable automatic reconnection on disconnect
 * @property pingIntervalMs Ping interval in milliseconds for keepalive
 * @property autoResubscribeEnabled Enable auto-resubscription after reconnect (market data only)
 */
class FyersWebSocketConfig internal constructor(
    override val maxReconnectAttempts: Int,
    override val autoReconnectEnabled: Boolean,
    override val pingIntervalMs: Long = FyersConstants.WEBSOCKET_PING_INTERVAL_MS,
    val autoResubscribeEnabled: Boolean = true
) : WebSocketSdkConfig {
    init {
        require(maxReconnectAttempts in 1..20) { "maxReconnectAttempts must be between 1 and 20" }
    }
}
