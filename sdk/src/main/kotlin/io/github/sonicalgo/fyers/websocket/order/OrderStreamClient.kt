package io.github.sonicalgo.fyers.websocket.order

import com.fasterxml.jackson.databind.JsonNode
import io.github.sonicalgo.core.client.HttpClient
import io.github.sonicalgo.fyers.config.FyersConfig
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.config.FyersWebSocketConfig
import io.github.sonicalgo.fyers.websocket.BaseWebSocketClient
import okhttp3.OkHttpClient
import okio.ByteString
import java.io.Closeable
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Order Stream WebSocket client for real-time order, trade, and position updates.
 *
 * Auto-subscribes to all update types (orders, trades, positions, eDIS) on connection.
 * Uses JSON protocol over wss://socket.fyers.in/trade/v3.
 *
 * ## Usage
 *
 * **Kotlin:**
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
 *     override fun onDisconnected(code: Int, reason: String) {
 *         println("Disconnected: $reason")
 *     }
 *     override fun onError(error: Throwable) {
 *         error.printStackTrace()
 *     }
 * })
 * client.connect()
 *
 * // Keep running (or use in a long-running application)
 * // client.close() when done
 * ```
 *
 * **Java:**
 * ```java
 * OrderStreamClient client = fyers.createOrderStreamClient();
 * client.addListener(new OrderStreamListener() {
 *     @Override public void onConnected() { System.out.println("Connected!"); }
 *     @Override public void onOrderUpdate(WsOrderUpdate order) {
 *         System.out.println("Order: " + order.getId());
 *     }
 *     @Override public void onDisconnected(int code, String reason) { }
 *     @Override public void onError(Throwable error) { error.printStackTrace(); }
 * });
 * client.connect();
 * ```
 */
class OrderStreamClient internal constructor(
    httpClient: OkHttpClient,
    fyersConfig: FyersConfig,
    wsConfig: FyersWebSocketConfig
) : BaseWebSocketClient(httpClient, fyersConfig, wsConfig, "Order-Stream"), Closeable {

    private val objectMapper = HttpClient.objectMapper

    private val listeners = CopyOnWriteArrayList<OrderStreamListener>()

    /**
     * Returns Authorization header for WebSocket handshake.
     * Order stream requires format: appId-100:accessToken
     */
    override fun getHeaders(): Map<String, String> {
        val authValue = "${fyersConfig.appId}-${FyersConstants.APP_TYPE_WEB}:${fyersConfig.accessToken}"
        return mapOf("Authorization" to authValue)
    }

    /**
     * Adds a listener for order stream updates.
     *
     * Must be called before [connect]. Multiple listeners can be added.
     *
     * @param listener Listener to add
     */
    fun addListener(listener: OrderStreamListener) {
        listeners.add(listener)
    }

    /**
     * Removes a listener.
     *
     * @param listener Listener to remove
     */
    fun removeListener(listener: OrderStreamListener) {
        listeners.remove(listener)
    }

    /**
     * Connects to the order stream WebSocket.
     *
     * Auto-subscribes to orders, trades, positions, and eDIS updates.
     * Call [addListener] before connecting to receive updates.
     */
    fun connect() {
        initiateConnection()
    }

    override fun getWebSocketUrl(): String = FyersConstants.WS_ORDER_URL

    override fun onConnectionEstablished(isReconnect: Boolean) {
        // Auto-subscribe to all update types
        val subscribeMessage = """{"T":"SUB_ORD","SLIST":["orders","trades","positions","edis"],"SUB_T":1}"""
        sendTextMessage(subscribeMessage)

        notifyListeners { it.onConnected() }

        if (isReconnect) {
            notifyListeners { it.onReconnected() }
        }
    }

    override fun onWebSocketMessage(text: String) {
        try {
            // Ignore ping/pong responses
            if (text == "pong") return

            val json = objectMapper.readTree(text)

            when {
                json.has("orders") -> {
                    val order = parseOrderUpdate(json)
                    notifyListeners { it.onOrderUpdate(order) }
                }

                json.has("positions") -> {
                    val position = parsePositionUpdate(json)
                    notifyListeners { it.onPositionUpdate(position) }
                }

                json.has("trades") -> {
                    val trade = parseTradeUpdate(json)
                    notifyListeners { it.onTradeUpdate(trade) }
                }

                json.has("edis") -> {
                    val edis = parseEdisUpdate(json)
                    notifyListeners { it.onEdisUpdate(edis) }
                }

                else -> {
                    // General/system message
                    val type = json.get("type")?.asText() ?: "unknown"
                    @Suppress("UNCHECKED_CAST")
                    val data = objectMapper.convertValue(json, Map::class.java) as? Map<String, Any?> ?: emptyMap()
                    notifyListeners { it.onGeneralUpdate(WsGeneralUpdate(type, data)) }
                }
            }
        } catch (e: Exception) {
            notifyListeners { it.onError(e) }
        }
    }

    override fun onWebSocketBinaryMessage(bytes: ByteString) {
        // Order stream uses JSON - binary messages are unexpected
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

    private fun parseOrderUpdate(json: JsonNode): WsOrderUpdate {
        val orderNode = json.get("orders") ?: json // fallback to root if "orders" key missing
        return WsOrderUpdate(
            id = orderNode.getString("id") ?: "",
            exchOrdId = orderNode.getString("id_exchange"),
            parentId = orderNode.getString("id_parent"),
            symbol = orderNode.getString("symbol") ?: "",
            fyToken = orderNode.getString("fy_token"),
            exchange = orderNode.getInt("exchange"),
            segment = orderNode.getInt("segment"),
            instrument = orderNode.getInt("instrument"),
            type = orderNode.getInt("ord_type") ?: 0,
            side = orderNode.getInt("tran_side") ?: 0,
            productType = orderNode.getString("product_type") ?: "",
            status = orderNode.getInt("org_ord_status") ?: 0,
            qty = orderNode.getInt("qty") ?: 0,
            remainingQty = orderNode.getInt("qty_remaining") ?: 0,
            filledQty = orderNode.getInt("qty_filled") ?: 0,
            limitPrice = orderNode.getDouble("price_limit") ?: 0.0,
            stopPrice = orderNode.getDouble("price_stop") ?: 0.0,
            tradedPrice = orderNode.getDouble("price_traded") ?: 0.0,
            message = orderNode.getString("oms_msg"),
            orderDateTime = orderNode.getString("time_oms"),
            orderValidity = orderNode.getString("validity"),
            source = orderNode.getString("ord_source"),
            offlineOrder = orderNode.getBoolean("offline_flag"),
            orderTag = orderNode.getString("ordertag"),
            description = orderNode.getString("symbol_desc")
        )
    }

    private fun parseTradeUpdate(json: JsonNode): WsTradeUpdate {
        val tradeNode = json.get("trades") ?: json // fallback to root if "trades" key missing
        return WsTradeUpdate(
            tradeNumber = tradeNode.getString("id_fill"),
            orderNumber = tradeNode.getString("id") ?: "",
            symbol = tradeNode.getString("symbol") ?: "",
            fyToken = tradeNode.getString("fy_token"),
            exchange = tradeNode.getInt("exchange"),
            segment = tradeNode.getInt("segment"),
            side = tradeNode.getInt("tran_side") ?: 0,
            productType = tradeNode.getString("product_type") ?: "",
            tradedQty = tradeNode.getInt("qty_traded") ?: 0,
            tradePrice = tradeNode.getDouble("price_traded") ?: 0.0,
            tradeValue = tradeNode.getDouble("traded_val"),
            orderType = tradeNode.getInt("ord_type"),
            exchangeOrderNo = tradeNode.getString("id_exchange"),
            orderDateTime = tradeNode.getString("fill_time"),
            orderTag = tradeNode.getString("ordertag")
        )
    }

    private fun parsePositionUpdate(json: JsonNode): WsPositionUpdate {
        val posNode = json.get("positions") ?: json // fallback to root if "positions" key missing
        return WsPositionUpdate(
            id = posNode.getString("id") ?: "",
            symbol = posNode.getString("symbol") ?: "",
            fyToken = posNode.getString("fy_token"),
            exchange = posNode.getInt("exchange"),
            segment = posNode.getInt("segment"),
            productType = posNode.getString("product_type") ?: "",
            side = posNode.getInt("tran_side") ?: 0,
            qty = posNode.getInt("qty") ?: 0,
            buyQty = posNode.getInt("buy_qty") ?: 0,
            sellQty = posNode.getInt("sell_qty") ?: 0,
            buyAvg = posNode.getDouble("buy_avg") ?: 0.0,
            sellAvg = posNode.getDouble("sell_avg") ?: 0.0,
            netAvg = posNode.getDouble("net_avg") ?: 0.0,
            buyVal = posNode.getDouble("buy_val"),
            sellVal = posNode.getDouble("sell_val"),
            realizedPl = posNode.getDouble("pl_realized") ?: 0.0,
            unrealizedPl = posNode.getDouble("pl_unrealized") ?: 0.0,
            pl = posNode.getDouble("pl_total") ?: 0.0,
            dayBuyQty = posNode.getInt("day_buy_qty"),
            daySellQty = posNode.getInt("day_sell_qty"),
            cfBuyQty = posNode.getInt("cf_buy_qty"),
            cfSellQty = posNode.getInt("cf_sell_qty"),
            crossCurrency = posNode.getBoolean("cross_curr_flag"),
            rbiRefRate = posNode.getDouble("rbirefrate")
        )
    }

    private fun parseEdisUpdate(json: JsonNode): WsEdisUpdate {
        val edisNode = json.get("edis")
        return WsEdisUpdate(
            transactionId = edisNode?.getString("transaction_id"),
            status = edisNode?.getString("status"),
            message = edisNode?.getString("message")
        )
    }

    // Extension functions for safe JSON parsing
    private fun JsonNode?.getString(field: String): String? =
        this?.get(field)?.takeIf { !it.isNull }?.asText()

    private fun JsonNode?.getInt(field: String): Int? =
        this?.get(field)?.takeIf { !it.isNull && it.isNumber }?.asInt()

    private fun JsonNode?.getDouble(field: String): Double? =
        this?.get(field)?.takeIf { !it.isNull && it.isNumber }?.asDouble()

    private fun JsonNode?.getBoolean(field: String): Boolean? =
        this?.get(field)?.takeIf { !it.isNull }?.asBoolean()

    /**
     * Safely calls listener method, catching exceptions.
     */
    private inline fun notifyListeners(action: (OrderStreamListener) -> Unit) {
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
}
