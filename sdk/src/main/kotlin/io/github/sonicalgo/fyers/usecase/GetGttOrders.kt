package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonValue
import io.github.sonicalgo.fyers.common.*
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Fetches GTT orders from API. */
@JvmSynthetic
internal fun executeGetGttOrders(apiClient: ApiClient): List<GttOrderItem> {
    val response: OrderBookResponse<GttOrderItem> = apiClient.get(
        endpoint = "/gtt/orders",
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.ordersOrThrow()
}

/**
 * Individual GTT (Good Till Triggered) order item from the orderbook.
 *
 * @property id The unique GTT order ID
 * @property exchangeOrderId The order ID provided by the exchange (after trigger)
 * @property fyersOrderId Fyers system-generated unique identifier
 * @property symbol Symbol in FYERS format (e.g., NSE:SBIN-EQ)
 * @property quantity The order quantity
 * @property remainingQuantity The remaining quantity yet to be filled
 * @property filledQuantity The filled quantity after partial trades
 * @property status GTT order status: PENDING, TRIGGERED, CANCELLED, etc.
 * @property serialNumber Serial number for sorting
 * @property message Status/error messages
 * @property segment Market segment: EQUITY, FNO, CURRENCY, COMMODITY
 * @property limitPrice The limit price for the order
 * @property stopPrice The trigger price for the GTT order
 * @property productType Product type: CNC, INTRADAY, MARGIN
 * @property type Order type: LIMIT, MARKET, STOP, STOP_LIMIT
 * @property side Order side: BUY or SELL
 * @property disclosedQuantity Disclosed quantity (equity only)
 * @property orderValidity Order validity: DAY or IOC
 * @property orderDateTime Order date time in "DD-MMM-YYYY hh:mm:ss" format
 * @property parentId Parent order ID for linked orders
 * @property tradedPrice The average traded price
 * @property source Source from where order was placed
 * @property fyToken Unique Fyers token identifier for the symbol
 * @property offlineOrder Whether it's an after-market order
 * @property pan PAN of the client
 * @property clientId The client ID of the Fyers user
 * @property exchange Exchange: NSE, MCX, BSE
 * @property instrument Instrument type: EQUITY, FUTURES, OPTIONS
 * @property orderTag Tag assigned to the order
 * @property gttOcoIndicator Indicates GTT or OCO (One Cancels Other) order
 * @property createTime Order creation time in string format
 * @property createTimeEpoch Order creation time in epoch milliseconds
 * @property omsMessage OMS (Order Management System) message
 * @property leg1 First leg details of the GTT order
 * @property leg2 Second leg details (for OCO orders)
 * @property lotSize Lot size for the symbol
 * @property multiplier Multiplier for P&L calculation
 * @property precision Price precision (decimal places)
 * @property price2Limit Limit price for second leg (OCO)
 * @property price2Trigger Trigger price for second leg (OCO)
 * @property qty2 Quantity for second leg (OCO)
 * @property tickSize Minimum price movement
 * @property symbolDesc Full description of the symbol
 * @property symbolExch Exchange symbol (short code)
 * @property ltpChange Absolute LTP change
 * @property ltpChangePercent Percentage LTP change
 * @property ltp Last traded price
 * @property reportType Report type: PLACED, TRIGGERED, CANCELLED
 */
data class GttOrderItem(
    @JsonProperty("id") val id: String?,
    @JsonProperty("exchOrdId") val exchangeOrderId: String?,
    @JsonProperty("id_fyers") val fyersOrderId: String?,
    @JsonProperty("symbol") val symbol: String?,
    @JsonProperty("qty") val quantity: Int?,
    @JsonProperty("remainingQuantity") val remainingQuantity: Int?,
    @JsonProperty("filledQty") val filledQuantity: Int?,
    @JsonProperty("ord_status") val status: GttOrderStatus?,
    @JsonProperty("slNo") val serialNumber: Int?,
    @JsonProperty("message") val message: String?,
    @JsonProperty("segment") val segment: Segment?,
    @JsonProperty("price_limit") val limitPrice: Double?,
    @JsonProperty("price_trigger") val stopPrice: Double?,
    @JsonProperty("product_type") val productType: ProductType?,
    @JsonProperty("type") val type: OrderType?,
    @JsonProperty("tran_side") val side: OrderSide?,
    @JsonProperty("disclosedQty") val disclosedQuantity: Int?,
    @JsonProperty("orderValidity") val orderValidity: OrderValidity?,
    @JsonProperty("orderDateTime") val orderDateTime: String?,
    @JsonProperty("parentId") val parentId: String?,
    @JsonProperty("tradedPrice") val tradedPrice: Double?,
    @JsonProperty("source") val source: GttOrderSource?,
    @JsonProperty("fy_token") val fyToken: String?,
    @JsonProperty("offlineOrder") val offlineOrder: Boolean?,
    @JsonProperty("pan") val pan: String?,
    @JsonProperty("clientId") val clientId: String?,
    @JsonProperty("exchange") val exchange: Exchange?,
    @JsonProperty("instrument") val instrument: GttInstrumentType?,
    @JsonProperty("orderTag") val orderTag: String?,
    @JsonProperty("gtt_oco_ind") val gttOcoIndicator: GttOcoIndicator?,
    @JsonProperty("create_time") val createTime: String?,
    @JsonProperty("create_time_epoch") val createTimeEpoch: Long?,
    @JsonProperty("oms_msg") val omsMessage: String?,
    @JsonProperty("leg1") val leg1: GttOrderLegInfo?,
    @JsonProperty("leg2") val leg2: GttOrderLegInfo?,
    @JsonProperty("lot_size") val lotSize: Int?,
    @JsonProperty("multiplier") val multiplier: Int?,
    @JsonProperty("precision") val precision: Int?,
    @JsonProperty("price2_limit") val price2Limit: Double?,
    @JsonProperty("price2_trigger") val price2Trigger: Double?,
    @JsonProperty("qty2") val qty2: Int?,
    @JsonProperty("tick_size") val tickSize: Double?,
    @JsonProperty("symbol_desc") val symbolDesc: String?,
    @JsonProperty("symbol_exch") val symbolExch: String?,
    @JsonProperty("ltp_ch") val ltpChange: Double?,
    @JsonProperty("ltp_chp") val ltpChangePercent: Double?,
    @JsonProperty("ltp") val ltp: Double?,
    @JsonProperty("report_type") val reportType: GttReportType?
)

/**
 * GTT order leg information in orderbook response.
 *
 * @property price The limit price for this leg
 * @property triggerPrice The trigger price for this leg
 * @property quantity The quantity for this leg
 * @property status Status of this leg (e.g., "pending", "triggered")
 */
data class GttOrderLegInfo(
    @JsonProperty("price") val price: Double?,
    @JsonProperty("triggerPrice") val triggerPrice: Double?,
    @JsonProperty("qty") val quantity: Int?,
    @JsonProperty("status") val status: String?
)

/**
 * GTT order status indicating the current state of a GTT order.
 *
 * @property value The integer value used in API requests/responses
 */
enum class GttOrderStatus(@JsonValue val value: Int) {
    /** Order has been cancelled */
    @JsonProperty("1") CANCELLED(1),
    /** Order has been traded/filled */
    @JsonProperty("2") TRADED(2),
    /** Order is in transit */
    @JsonProperty("4") TRANSIT(4),
    /** Order has been rejected */
    @JsonProperty("5") REJECTED(5),
    /** Order is pending (waiting for trigger) */
    @JsonProperty("6") PENDING(6),
    /** Order has expired */
    @JsonProperty("7") EXPIRED(7);

    companion object {
        fun fromValue(value: Int): GttOrderStatus? = entries.find { it.value == value }
    }
}

/**
 * GTT order source indicating the platform from which order was placed.
 *
 * @property value The string value used in API requests/responses
 */
enum class GttOrderSource(@JsonValue val value: String) {
    /** Mobile application */
    @JsonProperty("M") MOBILE("M"),
    /** Web platform */
    @JsonProperty("W") WEB("W"),
    /** Fyers One desktop application */
    @JsonProperty("R") FYERS_ONE("R"),
    /** Admin */
    @JsonProperty("A") ADMIN("A"),
    /** API / ITS */
    @JsonProperty("ITS") API("ITS");

    companion object {
        fun fromValue(value: String): GttOrderSource? = entries.find { it.value == value }
    }
}

/**
 * GTT instrument type for categorizing the trading instrument.
 *
 * @property value The integer value used in API requests/responses
 */
enum class GttInstrumentType(@JsonValue val value: Int) {
    /** Equity instruments */
    @JsonProperty("0") EQUITY(0),
    /** Futures contracts */
    @JsonProperty("1") FUTURES(1),
    /** Options contracts */
    @JsonProperty("2") OPTIONS(2);

    companion object {
        fun fromValue(value: Int): GttInstrumentType? = entries.find { it.value == value }
    }
}

/**
 * GTT/OCO indicator distinguishing between GTT and OCO orders.
 *
 * GTT = Good Till Triggered (single trigger)
 * OCO = One Cancels Other (two legs, when one triggers, other is cancelled)
 *
 * @property value The integer value used in API requests/responses (1=GTT, 2=OCO)
 */
enum class GttOcoIndicator(@JsonValue val value: Int) {
    /** Good Till Triggered - single leg order */
    @JsonProperty("1") GTT(1),
    /** One Cancels Other - two leg order */
    @JsonProperty("2") OCO(2);

    companion object {
        fun fromValue(value: Int): GttOcoIndicator? = entries.find { it.value == value }
    }
}

/**
 * GTT order report type indicating the order lifecycle event.
 *
 * @property value The string value used in API requests/responses
 */
enum class GttReportType(@JsonValue val value: String) {
    /** Order was cancelled */
    @JsonProperty("CANCELLED") CANCELLED("CANCELLED"),
    /** Order was placed */
    @JsonProperty("PLACED") PLACED("PLACED"),
    /** Order was triggered */
    @JsonProperty("TRIGGERED") TRIGGERED("TRIGGERED");

    companion object {
        fun fromValue(value: String): GttReportType? = entries.find { it.value == value }
    }
}
