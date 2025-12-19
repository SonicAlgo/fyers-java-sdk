package io.github.sonicalgo.fyers.websocket.order

/**
 * Listener for Order Stream WebSocket updates.
 *
 * Receives real-time order, trade, and position updates. The client automatically
 * subscribes to all update types on connection - no manual subscription required.
 *
 * All callback methods have default empty implementations.
 *
 * **Kotlin Example:**
 * ```kotlin
 * val client = fyers.createOrderStreamClient()
 * client.addListener(object : OrderStreamListener {
 *     override fun onConnected() {
 *         println("Connected to order stream!")
 *     }
 *     override fun onOrderUpdate(order: WsOrderUpdate) {
 *         println("Order ${order.id}: ${order.symbol} - Status: ${order.status}")
 *     }
 *     override fun onTradeUpdate(trade: WsTradeUpdate) {
 *         println("Trade: ${trade.tradedQty}@${trade.tradePrice}")
 *     }
 *     override fun onError(error: Throwable) {
 *         error.printStackTrace()
 *     }
 * })
 * client.connect()
 * ```
 *
 * **Java Example:**
 * ```java
 * OrderStreamClient client = fyers.createOrderStreamClient();
 * client.addListener(new OrderStreamListener() {
 *     @Override
 *     public void onConnected() {
 *         System.out.println("Connected!");
 *     }
 *     @Override
 *     public void onOrderUpdate(WsOrderUpdate order) {
 *         System.out.println("Order: " + order.getId() + " - " + order.getStatus());
 *     }
 *     @Override
 *     public void onTradeUpdate(WsTradeUpdate trade) {
 *         System.out.println("Trade: " + trade.getTradedQty() + "@" + trade.getTradePrice());
 *     }
 *     @Override
 *     public void onDisconnected(int code, String reason) { }
 *     @Override
 *     public void onError(Throwable error) { error.printStackTrace(); }
 * });
 * client.connect();
 * ```
 */
interface OrderStreamListener {

    /**
     * Called when WebSocket connection is established and subscribed.
     *
     * The client auto-subscribes to orders, trades, positions, and eDIS updates.
     */
    fun onConnected() {}

    /**
     * Called when WebSocket connection is closed.
     *
     * @param code WebSocket close code
     * @param reason Close reason message
     */
    fun onDisconnected(code: Int, reason: String) {}

    /**
     * Called when an order update is received.
     *
     * Triggered when orders are placed, modified, executed, cancelled, or rejected.
     *
     * @param order Order update data
     */
    fun onOrderUpdate(order: WsOrderUpdate) {}

    /**
     * Called when a trade update is received.
     *
     * Triggered when an order is executed (partially or fully).
     *
     * @param trade Trade/fill data
     */
    fun onTradeUpdate(trade: WsTradeUpdate) {}

    /**
     * Called when a position update is received.
     *
     * Triggered when position changes due to trades.
     *
     * @param position Position update data
     */
    fun onPositionUpdate(position: WsPositionUpdate) {}

    /**
     * Called when an eDIS update is received.
     *
     * Triggered for electronic Delivery Instruction Slip events.
     *
     * @param edis eDIS update data
     */
    fun onEdisUpdate(edis: WsEdisUpdate) {}

    /**
     * Called when a general/system update is received.
     *
     * Includes price alerts, login events, and other notifications.
     *
     * @param message General update data
     */
    fun onGeneralUpdate(message: WsGeneralUpdate) {}

    /**
     * Called when an error occurs.
     *
     * @param error The error that occurred
     */
    fun onError(error: Throwable) {}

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
     * The client will automatically re-subscribe to all update types.
     */
    fun onReconnected() {}
}
