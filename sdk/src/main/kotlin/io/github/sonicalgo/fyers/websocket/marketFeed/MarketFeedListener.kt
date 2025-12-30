package io.github.sonicalgo.fyers.websocket.marketFeed

import io.github.sonicalgo.fyers.config.FyersWebSocketConfig

/**
 * Listener for Market Feed WebSocket market data updates.
 *
 * Callbacks are invoked on the WebSocket thread; perform heavy processing asynchronously.
 *
 * **Required callbacks:** [onConnected], [onDisconnected], [onError]
 *
 * **Kotlin Example:**
 * ```kotlin
 * val client = fyers.createMarketFeedClient()
 * client.addListener(object : MarketFeedListener {
 *     override fun onConnected() {
 *         client.subscribe(listOf(NSE.equity("SBIN"), NSE.equity("HDFCBANK")))
 *     }
 *     override fun onFullQuoteUpdate(update: MarketQuoteUpdate) {
 *         println("${update.symbol}: LTP=${update.ltp}")
 *     }
 *     override fun onDepthUpdate(update: MarketDepthUpdate) {
 *         println("${update.symbol}: ${update.bids.size} bid levels")
 *     }
 *     override fun onDisconnected(code: Int, reason: String) { }
 *     override fun onError(error: Throwable) {
 *         error.printStackTrace()
 *     }
 *     // Other optional callbacks: onFullIndexUpdate(), onLiteQuoteUpdate(), onLiteIndexUpdate(), etc.
 * })
 * client.connect()
 * ```
 *
 * **Java Example:**
 * ```java
 * MarketFeedClient client = fyers.createMarketFeedClient();
 * client.addListener(new MarketFeedListener() {
 *     @Override
 *     public void onConnected() {
 *         client.subscribe(Arrays.asList(Symbol.equity(Exchange.NSE, "SBIN")));
 *     }
 *     @Override
 *     public void onFullQuoteUpdate(MarketQuoteUpdate update) {
 *         System.out.println(update.getSymbol() + ": " + update.getLtp());
 *     }
 *     @Override
 *     public void onDepthUpdate(MarketDepthUpdate update) {
 *         System.out.println(update.getSymbol() + ": " + update.getBids().size() + " bid levels");
 *     }
 *     @Override
 *     public void onDisconnected(int code, String reason) { }
 *     @Override
 *     public void onError(Throwable error) {
 *         error.printStackTrace();
 *     }
 *     // Other optional callbacks: onFullIndexUpdate(), onLiteQuoteUpdate(), onLiteIndexUpdate(), etc.
 * });
 * client.connect();
 * ```
 */
interface MarketFeedListener {

    /**
     * Called when WebSocket connection is established and authenticated.
     *
     * This is the appropriate place to subscribe to symbols.
     */
    fun onConnected()

    /**
     * Called when WebSocket connection is closed.
     *
     * @param code WebSocket close code
     * @param reason Close reason message
     */
    fun onDisconnected(code: Int, reason: String)

    /**
     * Called when a full quote update is received (FULL mode).
     *
     * Quote updates include LTP, OHLC, volume, bid/ask snapshot, and other price data.
     * This callback is used when [DataMode.FULL] is active (default).
     *
     * @param update Complete quote data for a symbol (20+ fields)
     */
    fun onFullQuoteUpdate(update: MarketQuoteUpdate) {}

    /**
     * Called when a lite quote update is received (LITE mode).
     *
     * Lite updates contain only essential data: symbol, LTP, change, and changePercent.
     * This callback is used when [DataMode.LITE] is active for minimal bandwidth.
     *
     * @param update Minimal quote data for a symbol (4 fields)
     */
    fun onLiteQuoteUpdate(update: LiteQuoteUpdate) {}

    /**
     * Called when a full index update is received (FULL mode).
     *
     * Index updates contain current index value and OHLC data.
     * This callback is used when [DataMode.FULL] is active (default).
     *
     * @param update Complete index data (e.g., NIFTY50, BANKNIFTY)
     */
    fun onFullIndexUpdate(update: MarketIndexUpdate) {}

    /**
     * Called when a lite index update is received (LITE mode).
     *
     * Lite updates contain only essential data: symbol, LTP, change, and changePercent.
     * This callback is used when [DataMode.LITE] is active for minimal bandwidth.
     *
     * @param update Minimal index data (4 fields)
     */
    fun onLiteIndexUpdate(update: LiteIndexUpdate) {}

    /**
     * Called when a 5-level depth update is received.
     *
     * Requires subscribing via `client.subscribe(symbols, DataType.DEPTH)`.
     *
     * @param update 5-level bid/ask market depth
     */
    fun onDepthUpdate(update: MarketDepthUpdate) {}

    /**
     * Called when an error occurs.
     *
     * This includes connection errors, authentication failures, and parsing errors.
     *
     * @param error The error that occurred
     */
    fun onError(error: Throwable)

    /**
     * Called when the client is attempting to reconnect.
     *
     * @param attempt Current reconnection attempt number
     * @param delayMs Delay before this attempt in milliseconds
     */
    fun onReconnecting(attempt: Int, delayMs: Long) {}

    /**
     * Called when reconnection succeeds.
     *
     * If [FyersWebSocketConfig.autoResubscribeEnabled] is true, subscriptions will be automatically restored.
     */
    fun onReconnected() {}
}
