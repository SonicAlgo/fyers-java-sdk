package io.github.sonicalgo.fyers.websocket.tbt

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.core.client.HttpClient
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConfig
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.config.FyersWebSocketConfig
import io.github.sonicalgo.fyers.proto.FyersProto
import io.github.sonicalgo.fyers.websocket.BaseWebSocketClient
import io.github.sonicalgo.fyers.websocket.marketFeed.MarketFeedClient
import okhttp3.OkHttpClient
import okio.ByteString
import java.io.Closeable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * TBT (Tick-By-Tick) WebSocket client for 50-level market depth data.
 *
 * This client provides real-time 50-level market depth via protobuf binary protocol.
 * Uses wss://rtsocket-api.fyers.in/versova.
 *
 * **Note**: For LTP, quotes, and 5-level depth, use [MarketFeedClient] instead (recommended).
 * This client is specifically for 50-level depth which is not available via HSM.
 *
 * ## Features
 * - 50-level bid/ask depth data
 * - Protobuf binary protocol for efficiency
 * - Auto-reconnection with exponential backoff
 * - Subscription tracking with auto-restore on reconnect
 * - Thread-safe operations
 *
 * ## Usage
 *
 * **Kotlin:**
 * ```kotlin
 * val client = fyers.createTbtStreamClient()
 * client.addListener(object : TbtStreamListener {
 *     override fun onConnected() {
 *         client.subscribe(listOf("NSE:SBIN-EQ"))
 *     }
 *     override fun onDepthUpdate(update: WsDepthUpdate) {
 *         println("${update.symbol}: ${update.bids.size} bid levels")
 *     }
 *     override fun onDisconnected(code: Int, reason: String) { }
 *     override fun onError(error: Throwable) { error.printStackTrace() }
 * })
 * client.connect()
 * ```
 *
 * **Java:**
 * ```java
 * TbtStreamClient client = fyers.createTbtStreamClient();
 * client.addListener(new TbtStreamListener() {
 *     @Override public void onConnected() {
 *         client.subscribe(List.of("NSE:SBIN-EQ"));
 *     }
 *     @Override public void onDepthUpdate(WsDepthUpdate update) {
 *         System.out.println(update.getSymbol() + ": " + update.getBids().size() + " levels");
 *     }
 *     @Override public void onDisconnected(int code, String reason) { }
 *     @Override public void onError(Throwable error) { error.printStackTrace(); }
 * });
 * client.connect();
 * ```
 *
 * @see MarketFeedClient For LTP, quotes, and 5-level depth (recommended for most use cases)
 */
class TbtStreamClient internal constructor(
    httpClient: OkHttpClient,
    fyersConfig: FyersConfig,
    wsConfig: FyersWebSocketConfig,
    private val apiClient: ApiClient
) : BaseWebSocketClient(httpClient, fyersConfig, wsConfig, "TbtStream"), Closeable {

    private val listeners = CopyOnWriteArrayList<TbtStreamListener>()
    private val objectMapper = HttpClient.objectMapper

    // Subscription tracking for auto-restore on reconnect
    private val subscriptions = ConcurrentHashMap.newKeySet<String>()

    // Pending subscriptions - buffered before connection is ready
    private val pendingSubscriptions = ConcurrentHashMap.newKeySet<String>()

    // Default channel for subscriptions (simplified single-channel mode)
    private val defaultChannel = "11"

    // Cached WebSocket URL from API
    @Volatile
    private var cachedSocketUrl: String? = null

    // State management for 50-level depth (maintains complete view from snapshots + diffs)
    private val depthStates = ConcurrentHashMap<String, DepthState>()

    /**
     * Returns Authorization header for WebSocket handshake.
     * TBT requires format: appId-100:accessToken
     */
    override fun getHeaders(): Map<String, String> {
        val authValue = "${fyersConfig.appId}-${FyersConstants.APP_TYPE_WEB}:${fyersConfig.accessToken}"
        return mapOf("Authorization" to authValue)
    }

    /**
     * Adds a listener for depth updates.
     *
     * Must be called before [connect]. Multiple listeners can be added.
     *
     * @param listener Listener to add
     */
    fun addListener(listener: TbtStreamListener) {
        listeners.add(listener)
    }

    /**
     * Removes a listener.
     *
     * @param listener Listener to remove
     */
    fun removeListener(listener: TbtStreamListener) {
        listeners.remove(listener)
    }

    /**
     * Connects to the TBT market data WebSocket.
     *
     * Call [addListener] before connecting to receive updates.
     */
    fun connect() {
        initiateConnection()
    }

    /**
     * Gets the WebSocket URL dynamically from Fyers API.
     * Caches the URL after first successful fetch.
     * Falls back to hardcoded URL if API call fails.
     */
    override fun getWebSocketUrl(): String {
        // Return cached URL if available
        cachedSocketUrl?.let { return it }

        // Fetch from API
        return try {
            val response = apiClient.get<TbtSocketUrlResponse>(FyersConstants.TBT_SOCKET_URL_ENDPOINT)
            val socketUrl = response.data?.socketUrl
            if (socketUrl != null) {
                cachedSocketUrl = socketUrl
                socketUrl
            } else {
                FyersConstants.WS_MARKET_DATA_URL
            }
        } catch (_: Exception) {
            // Fall back to hardcoded URL on error
            FyersConstants.WS_MARKET_DATA_URL
        }
    }

    override fun onConnectionEstablished(isReconnect: Boolean) {
        // Validate credentials
        if (hasCredentialsError()) {
            notifyListeners { it.onError(IllegalStateException("Access token not set")) }
            return
        }

        notifyListeners { it.onConnected() }

        if (isReconnect) {
            notifyListeners { it.onReconnected() }
            // Restore subscriptions on reconnect
            if (wsConfig.autoResubscribeEnabled && subscriptions.isNotEmpty()) {
                restoreSubscriptions()
            }
        }

        // Process pending subscriptions
        processPendingSubscriptions()
    }

    /**
     * Subscribe to 50-level depth for the given symbols.
     *
     * If connected, subscriptions are sent immediately.
     * Otherwise, they are buffered and sent when connection is established.
     *
     * @param symbols List of Fyers symbols (e.g., ["NSE:SBIN-EQ", "NSE:RELIANCE-EQ"])
     * @return true if sent immediately, false if buffered
     */
    fun subscribe(symbols: List<String>): Boolean {
        if (isConnected) {
            subscriptions.addAll(symbols)
            sendSubscribeMessage(symbols, subscribe = true)
            return true
        } else {
            pendingSubscriptions.addAll(symbols)
            return false
        }
    }

    /**
     * Unsubscribe from depth updates for the given symbols.
     *
     * @param symbols List of Fyers symbols to unsubscribe
     * @return true if sent, false if not connected
     */
    fun unsubscribe(symbols: List<String>): Boolean {
        subscriptions.removeAll(symbols.toSet())
        pendingSubscriptions.removeAll(symbols.toSet())

        // Clear state for unsubscribed symbols
        symbols.forEach { depthStates.remove(it) }

        if (isConnected) {
            sendSubscribeMessage(symbols, subscribe = false)
            return true
        }
        return false
    }

    /**
     * Unsubscribe from all currently subscribed symbols.
     *
     * @return true if sent, false if not connected or no subscriptions
     */
    fun unsubscribeAll(): Boolean {
        return if (subscriptions.isNotEmpty()) {
            unsubscribe(subscriptions.toList())
        } else {
            true
        }
    }

    /**
     * Gets the set of currently subscribed symbols.
     */
    fun getSubscriptions(): Set<String> = subscriptions.toSet()

    /**
     * Gets the count of currently subscribed symbols.
     */
    val subscriptionCount: Int
        get() = subscriptions.size

    override fun onWebSocketMessage(text: String) {
        // Ignore pong responses
        if (text == "pong") return

        // TBT uses binary messages, but may receive error messages as text
        try {
            val json = objectMapper.readTree(text)
            if (json.has("error") && json.get("error").asBoolean()) {
                val errorMsg = json.get("msg")?.asText() ?: "Unknown error"
                notifyListeners { it.onError(RuntimeException("Server error: $errorMsg")) }
            }
        } catch (_: Exception) {
            // Ignore non-JSON text messages
        }
    }

    override fun onWebSocketBinaryMessage(bytes: ByteString) {
        try {
            val message = FyersProto.SocketMessage.parseFrom(bytes.toByteArray())

            // Check for error
            if (message.error) {
                notifyListeners { it.onError(RuntimeException("Server error: ${message.msg}")) }
                return
            }

            // Process feeds
            message.feedsMap.forEach { (_, feed) ->
                val symbol = feed.ticker

                if (feed.hasDepth()) {
                    // Get or create state for this symbol
                    val state = depthStates.getOrPut(symbol) { DepthState() }

                    // Apply update (snapshot or diff) to state
                    state.applyUpdate(feed, message.snapshot)

                    // Build complete 50-level depth from state and notify
                    val update = state.toWsDepthUpdate(symbol)
                    notifyListeners { it.onDepthUpdate(update) }
                }

                // Also emit symbol update if quote data is present
                if (feed.hasQuote()) {
                    val quote = feed.quote
                    val symbolUpdate = WsSymbolUpdate(
                        symbol = symbol,
                        ltp = if (quote.hasLtp()) quote.ltp.value / 100.0 else 0.0,
                        volume = if (quote.hasVtt()) quote.vtt.value else 0L,
                        openInterest = if (quote.hasOi()) quote.oi.value else 0L,
                        change = if (quote.hasLtpc()) quote.ltpc.value / 100.0 else 0.0,
                        lastTradedQty = if (quote.hasLtq()) quote.ltq.value else 0,
                        lastTradedTime = if (quote.hasLtt()) quote.ltt.value.toLong() else 0L,
                        timestamp = if (feed.hasFeedTime()) feed.feedTime.value else 0L
                    )
                    notifyListeners { it.onSymbolUpdate(symbolUpdate) }
                }
            }
        } catch (e: Exception) {
            notifyListeners { it.onError(e) }
        }
    }

    override fun onWebSocketDisconnected(code: Int, reason: String) {
        notifyListeners { it.onDisconnected(code, reason) }
    }

    override fun onWebSocketReconnecting(attempt: Int, delayMs: Long) {
        notifyListeners { it.onReconnecting(attempt, delayMs) }
    }

    override fun onWebSocketError(error: Throwable) {
        notifyListeners { it.onError(error) }
    }

    /**
     * Restores subscriptions after reconnection.
     */
    private fun restoreSubscriptions() {
        if (subscriptions.isNotEmpty()) {
            sendSubscribeMessage(subscriptions.toList(), subscribe = true)
        }
    }

    /**
     * Processes pending subscriptions after connection is established.
     */
    @Synchronized
    private fun processPendingSubscriptions() {
        if (pendingSubscriptions.isEmpty()) return

        subscriptions.addAll(pendingSubscriptions)
        sendSubscribeMessage(pendingSubscriptions.toList(), subscribe = true)
        pendingSubscriptions.clear()
    }

    /**
     * Sends subscription or unsubscription message.
     *
     * TBT subscription message format:
     * {"type": 1, "data": {"subs": 1/-1, "symbols": [...], "mode": "depth", "channel": "11"}}
     *
     * After subscribing, a switchChannel message is sent to resume the channel
     * and start data flow (required by Fyers TBT protocol).
     */
    private fun sendSubscribeMessage(symbols: List<String>, subscribe: Boolean) {
        val message = TbtSubscriptionMessage(
            type = 1,
            data = TbtSubscriptionData(
                subs = if (subscribe) 1 else -1,
                symbols = symbols,
                mode = "depth",
                channel = defaultChannel
            )
        )
        val json = objectMapper.writeValueAsString(message)
        sendTextMessage(json)

        // Resume channel after subscribe (required for data to flow)
        if (subscribe) {
            sendSwitchChannelMessage(
                resumeChannels = listOf(defaultChannel),
                pauseChannels = emptyList()
            )
        }
    }

    /**
     * Sends a switchChannel message to resume or pause channels.
     *
     * TBT requires channels to be explicitly resumed after subscription
     * for data to start flowing.
     */
    private fun sendSwitchChannelMessage(resumeChannels: List<String>, pauseChannels: List<String>) {
        val message = SwitchChannelMessage(
            data = SwitchChannelData(
                resumeChannels = resumeChannels,
                pauseChannels = pauseChannels
            )
        )
        val json = objectMapper.writeValueAsString(message)
        sendTextMessage(json)
    }

    /**
     * Notifies all listeners with exception guarding.
     */
    private inline fun notifyListeners(action: (TbtStreamListener) -> Unit) {
        listeners.forEach { listener ->
            try {
                action(listener)
            } catch (e: Exception) {
                try {
                    listener.onError(e)
                } catch (_: Exception) {
                    // Ignore errors from error handler
                }
            }
        }
    }

    /**
     * Closes the client and releases resources.
     */
    override fun close() {
        subscriptions.clear()
        pendingSubscriptions.clear()
        depthStates.clear()
        super.close()
        listeners.clear()
    }
}

// Internal subscription message classes

private data class TbtSubscriptionMessage(
    @JsonProperty("type") val type: Int,
    @JsonProperty("data") val data: TbtSubscriptionData
)

private data class TbtSubscriptionData(
    @JsonProperty("subs") val subs: Int,
    @JsonProperty("symbols") val symbols: List<String>,
    @JsonProperty("mode") val mode: String,
    @JsonProperty("channel") val channel: String
)

// Response models for TBT socket URL API

private data class TbtSocketUrlResponse(
    @JsonProperty("s") val status: String?,
    @JsonProperty("code") val code: Int?,
    @JsonProperty("message") val message: String?,
    @JsonProperty("data") val data: TbtSocketUrlData?
)

private data class TbtSocketUrlData(
    @JsonProperty("socket_url") val socketUrl: String?
)

// SwitchChannel message classes for resuming/pausing channels

private data class SwitchChannelMessage(
    @JsonProperty("type") val type: Int = 2,
    @JsonProperty("data") val data: SwitchChannelData
)

private data class SwitchChannelData(
    @JsonProperty("resumeChannels") val resumeChannels: List<String>,
    @JsonProperty("pauseChannels") val pauseChannels: List<String>
)

/**
 * Maintains 50-level depth state for a symbol.
 *
 * TBT sends an initial snapshot with all 50 levels, followed by differential
 * updates containing only changed levels. This class maintains the complete
 * state and applies diffs to provide a consistent 50-level view.
 */
private class DepthState {
    private val bidPrice = DoubleArray(50)
    private val askPrice = DoubleArray(50)
    private val bidQty = LongArray(50)
    private val askQty = LongArray(50)
    private val bidOrders = IntArray(50)
    private val askOrders = IntArray(50)
    private var totalBuyQty: Long = 0
    private var totalSellQty: Long = 0
    private var timestamp: Long = 0
    private var isSnapshot: Boolean = false

    /**
     * Applies a depth update (snapshot or diff) to this state.
     *
     * For snapshots, all 50 levels are populated in order.
     * For diffs, only the changed levels are updated using the 'num' field as index.
     */
    fun applyUpdate(feed: FyersProto.MarketFeed, snapshot: Boolean) {
        if (!feed.hasDepth()) return

        val depth = feed.depth
        isSnapshot = snapshot

        // Update total buy/sell quantities if present
        if (depth.hasTbq()) totalBuyQty = depth.tbq.value
        if (depth.hasTsq()) totalSellQty = depth.tsq.value

        // Update timestamp if present
        if (feed.hasFeedTime()) timestamp = feed.feedTime.value

        // Apply bid and ask updates
        applyLevelUpdates(depth.bidsList, snapshot, bidPrice, bidQty, bidOrders)
        applyLevelUpdates(depth.asksList, snapshot, askPrice, askQty, askOrders)
    }

    /**
     * Applies level updates from protobuf to the price/qty/orders arrays.
     */
    private fun applyLevelUpdates(
        levels: List<FyersProto.MarketLevel>,
        snapshot: Boolean,
        priceArray: DoubleArray,
        qtyArray: LongArray,
        ordersArray: IntArray
    ) {
        levels.forEachIndexed { index, level ->
            val levelIndex = if (snapshot) index else (if (level.hasNum()) level.num.value else index)
            if (levelIndex in 0..49) {
                if (level.hasPrice()) priceArray[levelIndex] = level.price.value / 100.0
                if (level.hasQty()) qtyArray[levelIndex] = level.qty.value.toLong()
                if (level.hasNord()) ordersArray[levelIndex] = level.nord.value
            }
        }
    }

    /**
     * Builds a complete WsDepthUpdate from current state.
     * Always returns all 50 levels with their current values.
     */
    fun toWsDepthUpdate(symbol: String): WsDepthUpdate {
        return WsDepthUpdate(
            symbol = symbol,
            bids = (0 until 50).map { i ->
                WsDepthLevel(
                    price = bidPrice[i],
                    quantity = bidQty[i],
                    orders = bidOrders[i],
                    level = i
                )
            },
            asks = (0 until 50).map { i ->
                WsDepthLevel(
                    price = askPrice[i],
                    quantity = askQty[i],
                    orders = askOrders[i],
                    level = i
                )
            },
            totalBuyQty = totalBuyQty,
            totalSellQty = totalSellQty,
            timestamp = timestamp,
            isSnapshot = isSnapshot
        )
    }
}
