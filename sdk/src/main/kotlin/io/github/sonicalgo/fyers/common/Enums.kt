package io.github.sonicalgo.fyers.common

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonValue

/**
 * Segment represents the market segment for trading.
 * Used by: GetPositions, GetOrders, ExitPositionsByFilter
 *
 * @property value The integer value used in API requests/responses
 */
enum class Segment(@JsonValue val value: Int) {
    /** Capital Market / Equity segment */
    @JsonProperty("10")
    EQUITY(10),

    /** Equity Derivatives / F&O segment */
    @JsonProperty("11")
    FNO(11),

    /** Currency Derivatives segment */
    @JsonProperty("12")
    CURRENCY(12),

    /** Commodity Derivatives segment */
    @JsonProperty("20")
    COMMODITY(20);

    companion object {
        @JvmStatic
        fun fromValue(value: Int): Segment? = entries.find { it.value == value }
    }
}

/**
 * Exchange represents the stock exchange.
 * Used by: GetQuotes, GetOrders, various responses
 *
 * @property value The integer value used in API requests/responses
 */
enum class Exchange(@JsonValue val value: Int) {
    /** National Stock Exchange */
    @JsonProperty("10")
    NSE(10),

    /** Multi Commodity Exchange */
    @JsonProperty("11")
    MCX(11),

    /** Bombay Stock Exchange */
    @JsonProperty("12")
    BSE(12);

    companion object {
        @JvmStatic
        fun fromValue(value: Int): Exchange? = entries.find { it.value == value }
    }
}

/**
 * OrderType represents the type of order to be placed.
 * Used by: PlaceOrder, ModifyOrder, GetOrders, GetSpanMargin, GetMultiOrderMargin
 *
 * @property value The integer value used in API requests/responses
 */
enum class OrderType(@JsonValue val value: Int) {
    /** Limit Order - executed at specified price or better */
    @JsonProperty("1")
    LIMIT(1),

    /** Market Order - executed at current market price */
    @JsonProperty("2")
    MARKET(2),

    /** Stop Order (SL-M) - becomes market order when stop price is reached */
    @JsonProperty("3")
    STOP(3),

    /** Stop Limit Order (SL-L) - becomes limit order when stop price is reached */
    @JsonProperty("4")
    STOP_LIMIT(4);

    companion object {
        @JvmStatic
        fun fromValue(value: Int): OrderType? = entries.find { it.value == value }
    }
}

/**
 * OrderSide represents whether the order is a buy or sell.
 * Used by: PlaceOrder, GetOrders, GetPositions, GetSpanMargin, PlaceGttOrder
 *
 * @property value The integer value used in API requests/responses
 */
enum class OrderSide(@JsonValue val value: Int) {
    /** Buy order */
    @JsonProperty("1")
    BUY(1),

    /** Sell order */
    @JsonProperty("-1")
    SELL(-1);

    companion object {
        @JvmStatic
        fun fromValue(value: Int): OrderSide? = entries.find { it.value == value }
    }
}

/**
 * ProductType represents the product type for trading.
 * Used by: PlaceOrder, GetPositions, PlaceGttOrder, GetSpanMargin, ExitPositionsByFilter
 *
 * @property value The string value used in API requests/responses
 */
enum class ProductType(@JsonValue val value: String) {
    /** Cash and Carry - For equity only, positions carried forward */
    @JsonProperty("CNC")
    CNC("CNC"),

    /** Intraday - Positions squared off same day, applicable for all segments */
    @JsonProperty("INTRADAY")
    INTRADAY("INTRADAY"),

    /** Margin - Applicable only for derivatives, positions carried forward */
    @JsonProperty("MARGIN")
    MARGIN("MARGIN"),

    /** Cover Order - With mandatory stop loss */
    @JsonProperty("CO")
    CO("CO"),

    /** Bracket Order - With stop loss and take profit */
    @JsonProperty("BO")
    BO("BO"),

    /** Margin Trading Facility - For approved symbols only */
    @JsonProperty("MTF")
    MTF("MTF"),

    /** All product types - for exit position filter */
    @JsonProperty("ALL")
    ALL("ALL");

    companion object {
        @JvmStatic
        fun fromValue(value: String): ProductType? = entries.find { it.value == value }
    }
}

/**
 * OrderValidity represents the validity period of an order.
 * Used by: PlaceOrder, GetOrders
 *
 * @property value The string value used in API requests/responses
 */
enum class OrderValidity(@JsonValue val value: String) {
    /** Valid till end of trading day */
    @JsonProperty("DAY")
    DAY("DAY"),

    /** Immediate or Cancel - Execute immediately or cancel */
    @JsonProperty("IOC")
    IOC("IOC");

    companion object {
        @JvmStatic
        fun fromValue(value: String): OrderValidity? = entries.find { it.value == value }
    }
}

/**
 * PositionSide represents the direction of a position.
 * Used by: GetPositions, ConvertPosition, ExitPositionsByFilter
 *
 * @property value The integer value used in API requests/responses
 */
enum class PositionSide(@JsonValue val value: Int) {
    /** Long position (bought) */
    @JsonProperty("1")
    LONG(1),

    /** Short position (sold) */
    @JsonProperty("-1")
    SHORT(-1),

    /** Closed position */
    @JsonProperty("0")
    CLOSED(0);

    companion object {
        @JvmStatic
        fun fromValue(value: Int): PositionSide? = entries.find { it.value == value }
    }
}
