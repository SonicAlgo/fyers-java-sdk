package io.github.sonicalgo.fyers.websocket.marketFeed

import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConfig
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.config.FyersWebSocketConfig
import io.github.sonicalgo.fyers.websocket.BaseWebSocketClient
import io.github.sonicalgo.fyers.websocket.marketFeed.hsm.HsmProtocol
import io.github.sonicalgo.fyers.websocket.marketFeed.hsm.HsmResponseParser
import io.github.sonicalgo.fyers.websocket.marketFeed.hsm.SubscriptionType
import io.github.sonicalgo.fyers.websocket.marketFeed.hsm.SymbolTokenConverter
import io.github.sonicalgo.fyers.websocket.tbt.TbtStreamClient
import okhttp3.OkHttpClient
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.io.Closeable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Type of data subscription.
 */
enum class DataType {
    /** Quote/scrip feed (LTP, OHLC, volume, bid/ask) */
    QUOTE,
    /** 5-level market depth */
    DEPTH
}

/**
 * Data mode for market feed.
 */
enum class DataMode {
    /** LTP only - reduced bandwidth */
    LITE,
    /** Full OHLC + bid/ask data */
    FULL
}

/**
 * HSM WebSocket client for real-time market data (LTP, OHLC, 5-level depth).
 *
 * **RECOMMENDED** for most market data use cases. Uses Fyers binary HSM protocol
 * at wss://socket.fyers.in/hsm/v1-5/prod.
 *
 * For 50-level depth, use [TbtStreamClient] instead.
 *
 * ## Features
 * - Real-time quotes with LTP, OHLC, bid/ask, volume, OI
 * - 5-level market depth
 * - Index data (NIFTY, BANKNIFTY, etc.)
 * - Lite mode (LTP only) for reduced bandwidth
 * - Auto-reconnection with subscription restoration
 * - Thread-safe operations
 *
 * ## Usage
 *
 * **Kotlin (FULL mode - default):**
 * ```kotlin
 * val client = fyers.createMarketFeedClient()
 * client.addListener(object : MarketFeedListener {
 *     override fun onConnected() {
 *         // Subscribe to quotes (default)
 *         client.subscribe(listOf("NSE:SBIN-EQ", "NSE:RELIANCE-EQ"))
 *
 *         // Subscribe to 5-level depth
 *         client.subscribe(listOf("NSE:SBIN-EQ"), DataType.DEPTH)
 *
 *         // Subscribe to index
 *         client.subscribe(listOf("NSE:NIFTY50-INDEX"))
 *     }
 *     override fun onFullQuoteUpdate(update: MarketQuoteUpdate) {
 *         println("${update.symbol}: LTP=${update.ltp}, Vol=${update.volume}")
 *     }
 *     override fun onFullIndexUpdate(update: MarketIndexUpdate) {
 *         println("${update.symbol}: ${update.ltp}")
 *     }
 *     override fun onDepthUpdate(update: MarketDepthUpdate) {
 *         println("${update.symbol}: ${update.bids.size} bid levels")
 *     }
 *     override fun onDisconnected(code: Int, reason: String) { }
 *     override fun onError(error: Throwable) { error.printStackTrace() }
 * })
 * client.connect()
 * ```
 *
 * **Kotlin (LITE mode - minimal bandwidth):**
 * ```kotlin
 * val client = fyers.createMarketFeedClient()
 * client.addListener(object : MarketFeedListener {
 *     override fun onConnected() {
 *         client.setMode(DataMode.LITE)
 *         client.subscribe(listOf("NSE:SBIN-EQ"))
 *     }
 *     override fun onLiteQuoteUpdate(update: LiteQuoteUpdate) {
 *         println("${update.symbol}: LTP=${update.ltp}, Change=${update.changePercent}%")
 *     }
 * })
 * client.connect()
 * ```
 *
 * **Java:**
 * ```java
 * MarketFeedClient client = fyers.createMarketFeedClient();
 * client.addListener(new MarketFeedListener() {
 *     @Override public void onConnected() {
 *         client.subscribe(List.of("NSE:SBIN-EQ"));
 *     }
 *     @Override public void onFullQuoteUpdate(MarketQuoteUpdate update) {
 *         System.out.println(update.getSymbol() + ": " + update.getLtp());
 *     }
 *     @Override public void onDisconnected(int code, String reason) { }
 *     @Override public void onError(Throwable error) { error.printStackTrace(); }
 * });
 * client.connect();
 * ```
 *
 * @see io.github.sonicalgo.fyers.websocket.tbt.TbtStreamClient For 50-level depth only
 * @see io.github.sonicalgo.fyers.websocket.order.OrderStreamClient For order/trade/position updates
 */
class MarketFeedClient internal constructor(
    httpClient: OkHttpClient,
    fyersConfig: FyersConfig,
    wsConfig: FyersWebSocketConfig,
    apiClient: ApiClient
) : BaseWebSocketClient(httpClient, fyersConfig, wsConfig, "MarketFeed"), Closeable {

    private val listeners = CopyOnWriteArrayList<MarketFeedListener>()
    private val symbolConverter = SymbolTokenConverter(apiClient)
    private val responseParser = HsmResponseParser()

    // Subscription tracking - maps DataType to set of symbols
    private val subscriptions = ConcurrentHashMap<DataType, MutableSet<String>>().apply {
        put(DataType.QUOTE, ConcurrentHashMap.newKeySet())
        put(DataType.DEPTH, ConcurrentHashMap.newKeySet())
    }

    // Pending subscriptions - buffered before connection is ready
    private val pendingSubscriptions = ConcurrentHashMap<DataType, MutableSet<String>>().apply {
        put(DataType.QUOTE, ConcurrentHashMap.newKeySet())
        put(DataType.DEPTH, ConcurrentHashMap.newKeySet())
    }

    // HSM token to original symbol mapping (for response parsing)
    private val tokenToSymbol = ConcurrentHashMap<String, String>()

    // Connection state
    @Volatile private var authenticated = false
    @Volatile private var dataMode = DataMode.FULL
    @Volatile private var isReconnection = false

    /**
     * Adds a listener for market data updates.
     *
     * Must be called before [connect]. Multiple listeners can be added.
     *
     * @param listener Listener to add
     */
    fun addListener(listener: MarketFeedListener) {
        listeners.add(listener)
    }

    /**
     * Removes a listener.
     *
     * @param listener Listener to remove
     */
    fun removeListener(listener: MarketFeedListener) {
        listeners.remove(listener)
    }

    /**
     * Connects to the HSM data WebSocket.
     *
     * Call [addListener] before connecting to receive updates.
     */
    fun connect() {
        initiateConnection()
    }

    /**
     * Sets the data mode.
     *
     * Mode can only be changed when connected. If called before connect, returns false
     * and the mode remains unchanged (defaults to FULL).
     *
     * @param mode DataMode.LITE for LTP only, DataMode.FULL for full OHLC data
     * @return true if mode change was sent, false if not connected
     */
    fun setMode(mode: DataMode): Boolean {
        if (isConnected && authenticated) {
            this.dataMode = mode
            sendModeMessage()
            return true
        }
        return false
    }

    /**
     * Subscribe to updates for the given symbols.
     *
     * If not connected, subscriptions are buffered and sent when connection is established.
     *
     * **Note**: Depth subscription is not available for index symbols.
     *
     * @param symbols List of Fyers symbols (e.g., ["NSE:SBIN-EQ", "NSE:NIFTY50-INDEX"])
     * @param type DataType.QUOTE for quotes (default), DataType.DEPTH for 5-level depth
     * @return true if sent immediately, false if buffered
     */
    @JvmOverloads
    fun subscribe(symbols: List<String>, type: DataType = DataType.QUOTE): Boolean {
        if (isConnected && authenticated) {
            val hsmType = if (type == DataType.DEPTH) SubscriptionType.DEPTH else SubscriptionType.QUOTE
            // Only add valid symbols to subscriptions
            val validSymbols = sendSubscription(symbols, hsmType, subscribe = true)
            subscriptions[type]?.addAll(validSymbols)
            return true
        } else {
            // For pending, we add all and validate on connect
            pendingSubscriptions[type]?.addAll(symbols)
            return false
        }
    }

    /**
     * Unsubscribe from updates for the given symbols.
     *
     * Automatically detects whether the symbol was subscribed for quotes or depth
     * and unsubscribes from the appropriate feed.
     *
     * @param symbols List of Fyers symbols to unsubscribe
     * @return true if sent, false if not connected
     */
    fun unsubscribe(symbols: List<String>): Boolean {
        val symbolSet = symbols.toSet()

        // Find which types each symbol belongs to
        val quoteSymbols = symbolSet.filter { subscriptions[DataType.QUOTE]?.contains(it) == true ||
                                               pendingSubscriptions[DataType.QUOTE]?.contains(it) == true }
        val depthSymbols = symbolSet.filter { subscriptions[DataType.DEPTH]?.contains(it) == true ||
                                               pendingSubscriptions[DataType.DEPTH]?.contains(it) == true }

        // Remove from tracking
        subscriptions[DataType.QUOTE]?.removeAll(symbolSet)
        subscriptions[DataType.DEPTH]?.removeAll(symbolSet)
        pendingSubscriptions[DataType.QUOTE]?.removeAll(symbolSet)
        pendingSubscriptions[DataType.DEPTH]?.removeAll(symbolSet)

        if (isConnected && authenticated) {
            if (quoteSymbols.isNotEmpty()) {
                sendSubscription(quoteSymbols, SubscriptionType.QUOTE, subscribe = false)
            }
            if (depthSymbols.isNotEmpty()) {
                sendSubscription(depthSymbols, SubscriptionType.DEPTH, subscribe = false)
            }
            return true
        }
        return false
    }

    /**
     * Unsubscribe from all subscriptions.
     *
     * @return true if sent, false if not connected
     */
    fun unsubscribeAll(): Boolean {
        val allSymbols = mutableListOf<String>()
        subscriptions.values.forEach { allSymbols.addAll(it) }

        return if (allSymbols.isNotEmpty()) {
            unsubscribe(allSymbols)
        } else true
    }

    /**
     * Gets the set of currently subscribed symbols for the given type.
     *
     * @param type DataType.QUOTE or DataType.DEPTH
     * @return Set of subscribed symbols
     */
    fun getSubscriptions(type: DataType): Set<String> = subscriptions[type]?.toSet() ?: emptySet()

    /**
     * Gets total subscription count (quotes + depths).
     */
    val subscriptionCount: Int
        get() = subscriptions.values.sumOf { it.size }

    override fun getWebSocketUrl(): String = FyersConstants.WS_HSM_DATA_URL

    override fun onConnectionEstablished(isReconnect: Boolean) {
        // Track reconnection state for use in handleAuthResponse
        isReconnection = isReconnect

        // Validate credentials
        if (hasCredentialsError()) {
            notifyListeners { it.onError(IllegalStateException("Access token not set")) }
            return
        }

        // Reset parser cache on new connection
        if (isReconnect) {
            responseParser.clearCache()
        }

        // Send authentication message
        sendAuthMessage()
    }

    override fun onWebSocketMessage(text: String) {
        // HSM uses binary messages, but might receive error text
        if (text.isNotEmpty() && text != "pong") {
            notifyListeners { it.onError(RuntimeException("Unexpected text message: $text")) }
        }
    }

    override fun onWebSocketBinaryMessage(bytes: ByteString) {
        try {
            val data = bytes.toByteArray()
            if (data.size < 3) return

            val responseType = HsmProtocol.getResponseType(data)

            when (responseType) {
                HsmProtocol.RESP_AUTH -> handleAuthResponse(data)
                HsmProtocol.RESP_SUBSCRIBE -> handleSubscribeResponse(data)
                HsmProtocol.RESP_UNSUBSCRIBE -> handleUnsubscribeResponse(data)
                HsmProtocol.RESP_DATA_FEED -> handleDataFeed(data)
                HsmProtocol.RESP_MODE -> handleModeResponse(data)
                HsmProtocol.RESP_CHANNEL_PAUSE, HsmProtocol.RESP_CHANNEL_RESUME -> {
                    // Channel pause/resume responses - ignored in single-channel mode
                }
                else -> {
                    // Unknown response type - ignore (e.g., type 13 seems to be padding/heartbeat)
                }
            }
        } catch (e: Exception) {
            notifyListeners { it.onError(e) }
        }
    }

    override fun onWebSocketDisconnected(code: Int, reason: String) {
        authenticated = false
        notifyListeners { it.onDisconnected(code, reason) }
    }

    override fun onWebSocketReconnecting(attempt: Int, delayMs: Long) {
        authenticated = false
        notifyListeners { it.onReconnecting(attempt, delayMs) }
    }

    override fun onWebSocketError(error: Throwable) {
        notifyListeners { it.onError(error) }
    }

    /**
     * Sends authentication message using HSM key extracted from access token.
     */
    private fun sendAuthMessage() {
        try {
            val hsmKey = HsmProtocol.extractHsmKey(fyersConfig.accessToken)
            val authMessage = HsmProtocol.buildAuthMessage(hsmKey)
            sendBinaryMessage(authMessage.toByteString())
        } catch (e: Exception) {
            notifyListeners { it.onError(RuntimeException("Failed to extract HSM key from access token", e)) }
        }
    }

    /**
     * Handles authentication response.
     */
    private fun handleAuthResponse(data: ByteArray) {
        val (success, message) = responseParser.parseAuthResponse(data)

        if (success) {
            authenticated = true

            // Send mode message
            sendModeMessage()

            // Notify listeners
            notifyListeners { it.onConnected() }

            // Restore subscriptions if this is a reconnection
            if (wsConfig.autoResubscribeEnabled && isReconnection) {
                restoreSubscriptions()
            }

            // Process pending subscriptions
            processPendingSubscriptions()
        } else {
            notifyListeners { it.onError(RuntimeException("HSM authentication failed: $message")) }
        }
    }

    /**
     * Handles subscription response.
     */
    private fun handleSubscribeResponse(data: ByteArray) {
        val (success, message) = responseParser.parseSubscribeResponse(data)
        if (!success) {
            notifyListeners { it.onError(RuntimeException("Subscription failed: $message")) }
        }
    }

    /**
     * Handles unsubscription response.
     */
    private fun handleUnsubscribeResponse(data: ByteArray) {
        val (success, message) = responseParser.parseUnsubscribeResponse(data)
        if (!success) {
            notifyListeners { it.onError(RuntimeException("Unsubscription failed: $message")) }
        }
    }

    /**
     * Handles mode change response.
     */
    private fun handleModeResponse(data: ByteArray) {
        val (success, message) = responseParser.parseModeResponse(data)
        if (!success) {
            notifyListeners { it.onError(RuntimeException("Mode change failed: $message")) }
        }
    }

    /**
     * Handles data feed response.
     */
    private fun handleDataFeed(data: ByteArray) {
        val result = responseParser.parseDataFeed(data, dataMode == DataMode.LITE)

        // Send ACK for the message
        val ackMessage = HsmProtocol.buildAckMessage(result.messageNumber)
        sendBinaryMessage(ackMessage.toByteString())

        // Dispatch full updates to listeners (FULL mode or snapshots)
        result.quotes.forEach { quote ->
            notifyListeners { it.onFullQuoteUpdate(quote) }
        }

        result.indices.forEach { index ->
            notifyListeners { it.onFullIndexUpdate(index) }
        }

        result.depths.forEach { depth ->
            notifyListeners { it.onDepthUpdate(depth) }
        }

        // Dispatch lite updates to listeners (LITE mode)
        result.liteQuotes.forEach { liteQuote ->
            notifyListeners { it.onLiteQuoteUpdate(liteQuote) }
        }

        result.liteIndices.forEach { liteIndex ->
            notifyListeners { it.onLiteIndexUpdate(liteIndex) }
        }
    }

    /**
     * Sends mode setting message.
     */
    private fun sendModeMessage() {
        val modeMessage = HsmProtocol.buildModeMessage(dataMode == DataMode.LITE)
        sendBinaryMessage(modeMessage.toByteString())
    }

    /**
     * Sends subscription or unsubscription message.
     * @return Set of valid symbols that were actually subscribed/unsubscribed
     */
    private fun sendSubscription(symbols: List<String>, type: SubscriptionType, subscribe: Boolean): Set<String> {
        if (symbols.isEmpty()) return emptySet()

        // Convert symbols to HSM tokens
        val conversionResult = symbolConverter.convertSymbols(symbols, type)

        // Report errors for invalid symbols
        if (conversionResult.invalidSymbols.isNotEmpty()) {
            notifyListeners {
                it.onError(RuntimeException("Invalid symbols: ${conversionResult.invalidSymbols.joinToString()}"))
            }
        }

        if (conversionResult.hasIndexDepthError) {
            notifyListeners {
                it.onError(RuntimeException("Depth subscription is not available for index symbols"))
            }
        }

        if (conversionResult.tokenToSymbol.isEmpty()) return emptySet()

        // Update token mapping for response parsing
        tokenToSymbol.putAll(conversionResult.tokenToSymbol)
        responseParser.setTokenMapping(tokenToSymbol)

        // Build and send subscription message
        val hsmTokens = conversionResult.tokenToSymbol.keys.toList()
        val message = if (subscribe) {
            HsmProtocol.buildSubscriptionMessage(hsmTokens)
        } else {
            HsmProtocol.buildUnsubscriptionMessage(hsmTokens)
        }

        sendBinaryMessage(message.toByteString())

        // Return only the valid symbols (values in tokenToSymbol map)
        return conversionResult.tokenToSymbol.values.toSet()
    }

    /**
     * Restores subscriptions after reconnection.
     */
    private fun restoreSubscriptions() {
        val quoteSymbols = subscriptions[DataType.QUOTE] ?: emptySet()
        val depthSymbols = subscriptions[DataType.DEPTH] ?: emptySet()

        if (quoteSymbols.isNotEmpty()) {
            sendSubscription(quoteSymbols.toList(), SubscriptionType.QUOTE, subscribe = true)
        }
        if (depthSymbols.isNotEmpty()) {
            sendSubscription(depthSymbols.toList(), SubscriptionType.DEPTH, subscribe = true)
        }

        if (quoteSymbols.isNotEmpty() || depthSymbols.isNotEmpty()) {
            notifyListeners { it.onReconnected() }
        }
    }

    /**
     * Processes pending subscriptions after connection is established.
     */
    @Synchronized
    private fun processPendingSubscriptions() {
        val pendingQuotes = pendingSubscriptions[DataType.QUOTE]
        if (!pendingQuotes.isNullOrEmpty()) {
            // Only add valid symbols to subscriptions
            val validSymbols = sendSubscription(pendingQuotes.toList(), SubscriptionType.QUOTE, subscribe = true)
            subscriptions[DataType.QUOTE]?.addAll(validSymbols)
            pendingQuotes.clear()
        }

        val pendingDepths = pendingSubscriptions[DataType.DEPTH]
        if (!pendingDepths.isNullOrEmpty()) {
            // Only add valid symbols to subscriptions
            val validSymbols = sendSubscription(pendingDepths.toList(), SubscriptionType.DEPTH, subscribe = true)
            subscriptions[DataType.DEPTH]?.addAll(validSymbols)
            pendingDepths.clear()
        }
    }

    /**
     * Notifies all listeners with exception guarding.
     */
    private inline fun notifyListeners(action: (MarketFeedListener) -> Unit) {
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
        try {
            authenticated = false
            subscriptions.values.forEach { it.clear() }
            pendingSubscriptions.values.forEach { it.clear() }
            tokenToSymbol.clear()
            responseParser.clearCache()
            symbolConverter.clearCache()
        } finally {
            try {
                super.close()
            } finally {
                listeners.clear()
            }
        }
    }
}
