package io.github.sonicalgo.fyers.config

/**
 * Constants used by the Fyers SDK.
 */
internal object FyersConstants {
    /** Base URL for Fyers API v3 endpoints. */
    const val BASE_URL_V3 = "https://api-t1.fyers.in/api/v3"

    /** Base URL for Fyers Data API endpoints. */
    const val BASE_URL_DATA = "https://api-t1.fyers.in/data"

    /** Base URL for Fyers API v2 endpoints (SPAN margin, eDIS). */
    const val BASE_URL_V2 = "https://api.fyers.in/api/v2"

    /** Base URL for Fyers Auth API (auto-login flow). */
    const val BASE_URL_AUTH = "https://api-t2.fyers.in/vagator/v2"

    /** Base URL for Symbol Master JSON files. */
    const val SYMBOL_MASTER_BASE_URL = "https://public.fyers.in/sym_details"

    /** Endpoints that don't require authentication header. */
    val AUTH_EXEMPT_ENDPOINTS = setOf(
        "/send_login_otp_v2",
        "/verify_otp",
        "/verify_pin_v2",
        "/validate-authcode"
    )

    /** Endpoints that use Bearer token authentication. */
    val BEARER_TOKEN_ENDPOINTS = setOf(
        "/token"
    )

    /** WebSocket URL for order updates. */
    const val WS_ORDER_URL = "wss://socket.fyers.in/trade/v3"

    /** WebSocket URL for TBT market data (50-level depth) - fallback URL. */
    const val WS_MARKET_DATA_URL = "wss://rtsocket-api.fyers.in/versova"

    /** Endpoint to get dynamic TBT WebSocket URL. */
    const val TBT_SOCKET_URL_ENDPOINT = "https://api-t1.fyers.in/indus/home/tbtws"

    /** WebSocket URL for HSM market data (LTP, OHLC, 5-level depth). */
    const val WS_HSM_DATA_URL = "wss://socket.fyers.in/hsm/v1-5/prod"

    /** Endpoint for converting symbols to HSM tokens. */
    const val SYMBOL_TOKEN_ENDPOINT = "/symbol-token"

    /** App type suffix for web applications (used in auth format: appId-100:accessToken). */
    const val APP_TYPE_WEB = "100"

    /** Connection timeout in milliseconds (10 seconds). */
    const val CONNECT_TIMEOUT_MS = 10_000L

    /** Read timeout in milliseconds (30 seconds). */
    const val READ_TIMEOUT_MS = 30_000L

    /** Write timeout in milliseconds (30 seconds). */
    const val WRITE_TIMEOUT_MS = 30_000L

    /** WebSocket ping interval in milliseconds (10 seconds). */
    const val WEBSOCKET_PING_INTERVAL_MS = 10_000L

    /** Initial delay for WebSocket reconnection in milliseconds (1 second). */
    const val WEBSOCKET_RECONNECT_INITIAL_DELAY_MS = 1_000L

    /** Maximum delay for WebSocket reconnection in milliseconds (30 seconds). */
    const val WEBSOCKET_RECONNECT_MAX_DELAY_MS = 30_000L

    /** Default maximum number of WebSocket reconnection attempts. */
    const val WEBSOCKET_DEFAULT_MAX_RECONNECT_ATTEMPTS = 5

    /** Timeout in seconds for HTTP client shutdown. */
    const val SHUTDOWN_TIMEOUT_SECONDS = 5L

    /** Rate limits: requests per second. */
    const val RATE_LIMIT_PER_SECOND = 10

    /** Rate limits: requests per minute. */
    const val RATE_LIMIT_PER_MINUTE = 200

    /** Rate limits: requests per day. */
    const val RATE_LIMIT_PER_DAY = 100_000
}
