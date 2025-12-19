package io.github.sonicalgo.fyers.websocket.order

/**
 * Order Stream WebSocket data models.
 *
 * These models represent real-time order, trade, and position updates from
 * the order stream WebSocket.
 */

/**
 * Order update from order stream.
 *
 * Received when an order is placed, modified, executed, or cancelled.
 *
 * @property id Order ID
 * @property exchOrdId Exchange order ID (null if not yet placed on exchange)
 * @property parentId Parent order ID (for bracket/cover orders)
 * @property symbol Fyers symbol
 * @property fyToken Fyers token for the symbol
 * @property exchange Exchange code
 * @property segment Segment code (10=CM, 11=FO, etc.)
 * @property instrument Instrument type
 * @property type Order type: 1=LIMIT, 2=MARKET, 3=STOP, 4=STOP_LIMIT
 * @property side Order side: 1=BUY, -1=SELL
 * @property productType Product type (CNC, INTRADAY, MARGIN, etc.)
 * @property status Order status: 1=CANCELLED, 2=TRADED, 4=TRANSIT, 5=REJECTED, 6=PENDING
 * @property qty Order quantity
 * @property remainingQty Remaining quantity to be filled
 * @property filledQty Filled quantity
 * @property limitPrice Limit price (0 for market orders)
 * @property stopPrice Stop/trigger price (0 if not applicable)
 * @property tradedPrice Average traded price
 * @property message OMS message (rejection reason, etc.)
 * @property orderDateTime Order date/time string
 * @property orderValidity Order validity (DAY, IOC)
 * @property source Order source
 * @property offlineOrder Whether this is an AMO (After Market Order)
 * @property orderTag Custom order tag
 * @property description Symbol description
 */
data class WsOrderUpdate(
    val id: String,
    val exchOrdId: String?,
    val parentId: String?,
    val symbol: String,
    val fyToken: String?,
    val exchange: Int?,
    val segment: Int?,
    val instrument: Int?,
    val type: Int,
    val side: Int,
    val productType: String,
    val status: Int,
    val qty: Int,
    val remainingQty: Int,
    val filledQty: Int,
    val limitPrice: Double,
    val stopPrice: Double,
    val tradedPrice: Double,
    val message: String?,
    val orderDateTime: String?,
    val orderValidity: String?,
    val source: String?,
    val offlineOrder: Boolean?,
    val orderTag: String?,
    val description: String?
)

/**
 * Trade update from order stream.
 *
 * Received when an order is executed (partially or fully).
 *
 * @property tradeNumber Trade/fill ID
 * @property orderNumber Order ID
 * @property symbol Fyers symbol
 * @property fyToken Fyers token for the symbol
 * @property exchange Exchange code
 * @property segment Segment code
 * @property side Trade side: 1=BUY, -1=SELL
 * @property productType Product type
 * @property tradedQty Quantity traded in this fill
 * @property tradePrice Trade execution price
 * @property tradeValue Trade value (price * qty)
 * @property orderType Order type
 * @property exchangeOrderNo Exchange order number
 * @property orderDateTime Trade date/time string
 * @property orderTag Custom order tag
 */
data class WsTradeUpdate(
    val tradeNumber: String?,
    val orderNumber: String,
    val symbol: String,
    val fyToken: String?,
    val exchange: Int?,
    val segment: Int?,
    val side: Int,
    val productType: String,
    val tradedQty: Int,
    val tradePrice: Double,
    val tradeValue: Double?,
    val orderType: Int?,
    val exchangeOrderNo: String?,
    val orderDateTime: String?,
    val orderTag: String?
)

/**
 * Position update from order stream.
 *
 * Received when position changes due to trades.
 *
 * @property id Position ID
 * @property symbol Fyers symbol
 * @property fyToken Fyers token for the symbol
 * @property exchange Exchange code
 * @property segment Segment code
 * @property productType Product type
 * @property side Position side: 1=LONG, -1=SHORT, 0=CLOSED
 * @property qty Net quantity
 * @property buyQty Total buy quantity
 * @property sellQty Total sell quantity
 * @property buyAvg Average buy price
 * @property sellAvg Average sell price
 * @property netAvg Net average price
 * @property buyVal Total buy value
 * @property sellVal Total sell value
 * @property realizedPl Realized profit/loss
 * @property unrealizedPl Unrealized profit/loss
 * @property pl Total profit/loss
 * @property dayBuyQty Day buy quantity
 * @property daySellQty Day sell quantity
 * @property cfBuyQty Carry forward buy quantity
 * @property cfSellQty Carry forward sell quantity
 * @property crossCurrency Cross currency flag
 * @property rbiRefRate RBI reference rate (for currency)
 */
data class WsPositionUpdate(
    val id: String,
    val symbol: String,
    val fyToken: String?,
    val exchange: Int?,
    val segment: Int?,
    val productType: String,
    val side: Int,
    val qty: Int,
    val buyQty: Int,
    val sellQty: Int,
    val buyAvg: Double,
    val sellAvg: Double,
    val netAvg: Double,
    val buyVal: Double?,
    val sellVal: Double?,
    val realizedPl: Double,
    val unrealizedPl: Double,
    val pl: Double,
    val dayBuyQty: Int?,
    val daySellQty: Int?,
    val cfBuyQty: Int?,
    val cfSellQty: Int?,
    val crossCurrency: Boolean?,
    val rbiRefRate: Double?
)

/**
 * eDIS update from order stream.
 *
 * Received for electronic Delivery Instruction Slip (eDIS) events.
 *
 * @property transactionId eDIS transaction ID
 * @property status Transaction status
 * @property message Status message
 */
data class WsEdisUpdate(
    val transactionId: String?,
    val status: String?,
    val message: String?
)

/**
 * General/system update from order stream.
 *
 * Received for price alerts, login events, and other general notifications.
 *
 * @property type Update type (pricealerts, login, etc.)
 * @property data Raw data map
 */
data class WsGeneralUpdate(
    val type: String,
    val data: Map<String, Any?>
)
