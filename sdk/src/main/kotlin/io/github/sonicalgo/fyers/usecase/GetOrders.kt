package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonValue
import io.github.sonicalgo.fyers.common.*
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Fetches order book from API. */
@JvmSynthetic
internal fun executeGetOrders(apiClient: ApiClient): List<OrderItem> {
    val response: OrderBookResponse<OrderItem> = apiClient.get(
        endpoint = "/orders",
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.ordersOrThrow()
}

/**
 * OrderStatus represents the current status of an order.
 *
 * @property value The integer value used in API requests/responses
 */
enum class OrderStatus(@JsonValue val value: Int) {
    /** Order has been cancelled */
    @JsonProperty("1")
    CANCELLED(1),

    /** Order has been traded/filled */
    @JsonProperty("2")
    TRADED(2),

    /** Reserved for future use */
    @JsonProperty("3")
    RESERVED(3),

    /** Order is in transit */
    @JsonProperty("4")
    TRANSIT(4),

    /** Order has been rejected */
    @JsonProperty("5")
    REJECTED(5),

    /** Order is pending */
    @JsonProperty("6")
    PENDING(6),

    /** Order has expired */
    @JsonProperty("7")
    EXPIRED(7);

    companion object {
        @JvmStatic
        fun fromValue(value: Int): OrderStatus? = entries.find { it.value == value }
    }
}

/**
 * OrderSource represents the source/platform from which order was placed.
 *
 * @property value The string value used in API requests/responses
 */
enum class OrderSource(@JsonValue val value: String) {
    /** Mobile application */
    @JsonProperty("M")
    MOBILE("M"),

    /** Web platform */
    @JsonProperty("W")
    WEB("W"),

    /** Fyers One desktop application */
    @JsonProperty("R")
    FYERS_ONE("R"),

    /** Admin */
    @JsonProperty("A")
    ADMIN("A"),

    /** API / ITS */
    @JsonProperty("ITS")
    API("ITS");

    companion object {
        @JvmStatic
        fun fromValue(value: String): OrderSource? = entries.find { it.value == value }
    }
}

/**
 * InstrumentType represents the type of trading instrument.
 *
 * @property value The integer value used in API requests/responses
 */
enum class InstrumentType(@JsonValue val value: Int) {
    // Capital Market Segment
    /** Equity shares */
    EQ(0),
    /** Preference shares */
    PREFSHARES(1),
    /** Debentures */
    DEBENTURES(2),
    /** Warrants */
    WARRANTS(3),
    /** Miscellaneous capital market instruments */
    MISC(4),
    /** Sovereign Gold Bonds */
    SGB(5),
    /** Government Securities */
    GSEC(6),
    /** Treasury Bills */
    TBILL(7),
    /** Mutual Funds */
    MF(8),
    /** Exchange Traded Funds */
    ETF(9),
    /** Index */
    INDEX(10),

    // F&O Segment
    /** Index Futures */
    FUTIDX(11),
    /** India VIX Futures */
    FUTIVX(12),
    /** Stock Futures */
    FUTSTK(13),
    /** Index Options */
    OPTIDX(14),
    /** Stock Options */
    OPTSTK(15),

    // Currency Segment
    /** Currency Futures */
    FUTCUR(16),
    /** Interest Rate T-Bill Futures */
    FUTIRT(17),
    /** Interest Rate Cash Futures */
    FUTIRC(18),
    /** Currency Options */
    OPTCUR(19),
    /** Underlying Currency */
    UNDCUR(20),
    /** Underlying Interest Rate Cash */
    UNDIRC(21),
    /** Underlying Interest Rate T-Bill */
    UNDIRT(22),
    /** Underlying Interest Rate Deposit */
    UNDIRD(23),
    /** Currency Index */
    INDEX_CD(24),
    /** Interest Rate Deposit Futures */
    FUTIRD(25),

    // Commodity Segment
    /** Commodity Futures */
    FUTCOM(30),
    /** Options on Futures */
    OPTFUT(31),
    /** Commodity Options */
    OPTCOM(32),
    /** Base Metals Futures */
    FUTBAS(33),
    /** Bullion Futures */
    FUTBLN(34),
    /** Energy Futures */
    FUTENR(35),
    /** Bullion Options */
    OPTBLN(36),
    /** Non-Commodity Options on Futures */
    OPTFUT_NCOM(37),
    /** Miscellaneous BSE instruments */
    MISC_BSE(50);

    companion object {
        @JvmStatic
        fun fromValue(value: Int): InstrumentType? = entries.find { it.value == value }
    }
}

/**
 * Individual order item from the orderbook.
 *
 * @property id The unique order id assigned for each order
 * @property exchangeOrderId The order id provided by the exchange
 * @property fyersOrderId Fyers system-generated unique identifier for the order
 * @property symbol The symbol for which order is placed
 * @property quantity The original order quantity
 * @property remainingQuantity The remaining quantity yet to be filled
 * @property filledQuantity The filled quantity after partial trades
 * @property status Order status: CANCELLED, TRADED, TRANSIT, REJECTED, PENDING, EXPIRED
 * @property serialNumber This is used to sort the orders based on the time
 * @property message The error/status messages are shown here
 * @property segment Market segment: EQUITY, FNO, CURRENCY, COMMODITY
 * @property limitPrice The limit price for the order
 * @property stopPrice The stop/trigger price for the order
 * @property productType The product type - CNC, INTRADAY, MARGIN, CO, BO, MTF
 * @property type Order type: LIMIT, MARKET, STOP(SL-M), STOP_LIMIT(SL-L)
 * @property side Order side: BUY or SELL
 * @property disclosedQuantity Disclosed quantity (allowed only for Equity)
 * @property orderValidity Order validity - DAY or IOC
 * @property orderDateTime The order time as per DD-MMM-YYYY hh:mm:ss in IST
 * @property parentId Parent order id for BO Leg 2 & 3 and CO Leg 2
 * @property tradedPrice The average traded price for the order
 * @property source Source from where order was placed
 * @property fyToken Fytoken is a unique identifier for every symbol
 * @property offlineOrder false when market is open, true for AMO orders
 * @property pan PAN of the client
 * @property clientId The client id of the fyers user
 * @property exchange Exchange: NSE, MCX, BSE
 * @property instrument Exchange instrument type
 * @property orderTag Tag assigned to the order
 * @property takeProfit Take profit price for bracket orders
 * @property stopLoss Stop loss price for bracket/cover orders
 * @property exSym Exchange symbol (short code on exchange)
 * @property description Description/full name of the symbol
 * @property priceChange Absolute price change
 * @property priceChangePercent Percentage price change
 * @property lastPrice Last traded price
 * @property disclosedQtyRemaining Remaining disclosed quantity
 * @property orderNumStatus Order number with status
 */
data class OrderItem(
    @JsonProperty("id")
    val id: String?,

    @JsonProperty("exchOrdId")
    val exchangeOrderId: String?,

    @JsonProperty("id_fyers")
    val fyersOrderId: String?,

    @JsonProperty("symbol")
    val symbol: String?,

    @JsonProperty("qty")
    val quantity: Int?,

    @JsonProperty("remainingQuantity")
    val remainingQuantity: Int?,

    @JsonProperty("filledQty")
    val filledQuantity: Int?,

    @JsonProperty("status")
    val status: OrderStatus?,

    @JsonProperty("slNo")
    val serialNumber: Int?,

    @JsonProperty("message")
    val message: String?,

    @JsonProperty("segment")
    val segment: Segment?,

    @JsonProperty("limitPrice")
    val limitPrice: Double?,

    @JsonProperty("stopPrice")
    val stopPrice: Double?,

    @JsonProperty("productType")
    val productType: ProductType?,

    @JsonProperty("type")
    val type: OrderType?,

    @JsonProperty("side")
    val side: OrderSide?,

    @JsonProperty("disclosedQty")
    val disclosedQuantity: Int?,

    @JsonProperty("orderValidity")
    val orderValidity: OrderValidity?,

    @JsonProperty("orderDateTime")
    val orderDateTime: String?,

    @JsonProperty("parentId")
    val parentId: String?,

    @JsonProperty("tradedPrice")
    val tradedPrice: Double?,

    @JsonProperty("source")
    val source: OrderSource?,

    @JsonProperty("fyToken")
    val fyToken: String?,

    @JsonProperty("offlineOrder")
    val offlineOrder: Boolean?,

    @JsonProperty("pan")
    val pan: String?,

    @JsonProperty("clientId")
    val clientId: String?,

    @JsonProperty("exchange")
    val exchange: Exchange?,

    @JsonProperty("instrument")
    val instrument: InstrumentType?,

    @JsonProperty("orderTag")
    val orderTag: String?,

    @JsonProperty("takeProfit")
    val takeProfit: Double?,

    @JsonProperty("stopLoss")
    val stopLoss: Double?,

    @JsonProperty("ex_sym")
    val exSym: String?,

    @JsonProperty("description")
    val description: String?,

    @JsonProperty("ch")
    val priceChange: Double?,

    @JsonProperty("chp")
    val priceChangePercent: Double?,

    @JsonProperty("lp")
    val lastPrice: Double?,

    @JsonProperty("dqQtyRem")
    val disclosedQtyRemaining: Int?,

    @JsonProperty("orderNumStatus")
    val orderNumStatus: String?
)
