package io.github.sonicalgo.fyers.websocket.tbt

import io.github.sonicalgo.fyers.websocket.marketFeed.MarketFeedClient

/**
 * Listener for TBT (Tick-by-Tick) WebSocket market data updates.
 *
 * TBT provides 50-level market depth via protobuf protocol. For LTP, OHLC, and general
 * quotes, use [MarketFeedClient] instead - TBT is specialized for deep order book analysis.
 *
 * **Required callbacks:** [onConnected], [onDisconnected], [onError]
 *
 * **Kotlin Example:**
 * ```kotlin
 * val client = fyers.createTbtStreamClient()
 * client.addListener(object : TbtStreamListener {
 *     override fun onConnected() {
 *         client.subscribe(listOf(NSE.equity("SBIN")))
 *     }
 *     override fun onDepthUpdate(update: WsDepthUpdate) {
 *         println("${update.symbol}: ${update.bids.size} bids")
 *     }
 *     override fun onDisconnected(code: Int, reason: String) { }
 *     override fun onError(error: Throwable) {
 *         error.printStackTrace()
 *     }
 *     // Other optional callbacks: onSymbolUpdate(), onReconnecting(), onReconnected()
 * })
 * client.connect()
 * ```
 *
 * **Java Example:**
 * ```java
 * TbtStreamClient client = fyers.createTbtStreamClient();
 * client.addListener(new TbtStreamListener() {
 *     @Override
 *     public void onConnected() {
 *         client.subscribe(Arrays.asList(Symbol.equity(Exchange.NSE, "SBIN")));
 *     }
 *     @Override
 *     public void onDepthUpdate(WsDepthUpdate update) {
 *         System.out.println(update.getSymbol() + ": " + update.getBids().size() + " bids");
 *     }
 *     @Override
 *     public void onDisconnected(int code, String reason) { }
 *     @Override
 *     public void onError(Throwable error) {
 *         error.printStackTrace();
 *     }
 *     // Other optional callbacks: onSymbolUpdate(), onReconnecting(), onReconnected()
 * });
 * client.connect();
 * ```
 */
interface TbtStreamListener {

    /**
     * Called when WebSocket connection is established.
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
     * Called when a symbol update is received.
     *
     * Contains basic quote data from the protobuf feed.
     *
     * @param update Symbol quote data
     */
    fun onSymbolUpdate(update: WsSymbolUpdate) {}

    /**
     * Called when a 50-level depth update is received.
     *
     * @param update Market depth with up to 50 bid/ask levels
     */
    fun onDepthUpdate(update: WsDepthUpdate) {}

    /**
     * Called when an error occurs.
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
     */
    fun onReconnected() {}
}
