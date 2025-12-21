package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonValue
import io.github.sonicalgo.fyers.common.*
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Fetches positions from API. */
@JvmSynthetic
internal fun executeGetPositions(apiClient: ApiClient): PositionsData {
    val response: PositionsWrapperResponse<PositionItem, PositionsOverall> = apiClient.get(
        endpoint = "/positions",
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    response.validateOrThrow()
    return PositionsData(
        positions = response.netPositions ?: emptyList(),
        overall = response.overall
    )
}

/**
 * Positions data containing list of positions and overall summary.
 *
 * @property positions List of positions
 * @property overall Overall positions summary
 */
data class PositionsData(
    val positions: List<PositionItem>?,
    val overall: PositionsOverall?
)

/**
 * CrossCurrency represents whether position is in cross currency.
 *
 * @property value The string value used in API requests/responses
 */
enum class CrossCurrency(@JsonValue val value: String) {
    /** Yes - It is a cross currency position */
    @JsonProperty("Y")
    YES("Y"),

    /** No - It is not a cross currency position */
    @JsonProperty("N")
    NO("N");

    companion object {
        fun fromValue(value: String): CrossCurrency? = entries.find { it.value == value }
    }
}

/**
 * Individual position item.
 *
 * @property symbol Symbol in FYERS format
 * @property id The unique value for each position
 * @property buyAverage Average buy price
 * @property buyQuantity Total buy quantity
 * @property buyValue Total buy value (buyAverage * buyQuantity)
 * @property sellAverage Average sell price
 * @property sellQuantity Total sell quantity
 * @property sellValue Total sell value (sellAverage * sellQuantity)
 * @property netAverage Net average price
 * @property netQuantity Net quantity (positive for long, negative for short)
 * @property side Position side: LONG, SHORT, or CLOSED
 * @property quantity Absolute value of net quantity
 * @property productType The product type - CNC, INTRADAY, MARGIN, CO, BO
 * @property realizedProfit The realized P&L of the position
 * @property unrealizedProfit The unrealized P&L of the position
 * @property profitLoss The total P&L of the position
 * @property crossCurrency YES if cross currency position, NO otherwise
 * @property rbiRefRate RBI reference rate for cross currency P&L calculation
 * @property quantityMultiplierCommodity Multiplier for commodity positions P&L calculation
 * @property segment Market segment: EQUITY, FNO, CURRENCY, COMMODITY
 * @property exchange Exchange: NSE, MCX, BSE
 * @property serialNumber This is used for sorting of positions
 * @property lastTradedPrice LTP is the price from which the next sale of the stocks happens
 * @property fyToken Fytoken is a unique identifier for every symbol
 * @property carryForwardBuyQuantity Carry forward buy quantity
 * @property carryForwardSellQuantity Carry forward sell quantity
 * @property dayBuyQuantity Day buy quantity
 * @property daySellQuantity Day sell quantity
 */
data class PositionItem(
    @JsonProperty("symbol")
    val symbol: String?,

    @JsonProperty("id")
    val id: String?,

    @JsonProperty("buyAvg")
    val buyAverage: Double?,

    @JsonProperty("buyQty")
    val buyQuantity: Int?,

    @JsonProperty("buyVal")
    val buyValue: Double?,

    @JsonProperty("sellAvg")
    val sellAverage: Double?,

    @JsonProperty("sellQty")
    val sellQuantity: Int?,

    @JsonProperty("sellVal")
    val sellValue: Double?,

    @JsonProperty("netAvg")
    val netAverage: Double?,

    @JsonProperty("netQty")
    val netQuantity: Int?,

    @JsonProperty("side")
    val side: PositionSide?,

    @JsonProperty("qty")
    val quantity: Int?,

    @JsonProperty("productType")
    val productType: ProductType?,

    @JsonProperty("realized_profit")
    val realizedProfit: Double?,

    @JsonProperty("unrealized_profit")
    val unrealizedProfit: Double?,

    @JsonProperty("pl")
    val profitLoss: Double?,

    @JsonProperty("crossCurrency")
    val crossCurrency: CrossCurrency?,

    @JsonProperty("rbiRefRate")
    val rbiRefRate: Double?,

    @JsonProperty("qtyMulti_com")
    val quantityMultiplierCommodity: Double?,

    @JsonProperty("segment")
    val segment: Segment?,

    @JsonProperty("exchange")
    val exchange: Exchange?,

    @JsonProperty("slNo")
    val serialNumber: Int?,

    @JsonProperty("ltp")
    val lastTradedPrice: Double?,

    @JsonProperty("fyToken")
    val fyToken: String?,

    @JsonProperty("cfBuyQty")
    val carryForwardBuyQuantity: Int?,

    @JsonProperty("cfSellQty")
    val carryForwardSellQuantity: Int?,

    @JsonProperty("dayBuyQty")
    val dayBuyQuantity: Int?,

    @JsonProperty("daySellQty")
    val daySellQuantity: Int?
)

/**
 * Overall positions summary.
 *
 * @property countTotal Total number of positions present
 * @property countOpen Total number of positions opened
 * @property totalProfitLoss Total profit and losses
 * @property realizedProfitLoss Profit and losses when the owned product is sold
 * @property unrealizedProfitLoss Profit and losses when the product is owned but not sold
 */
data class PositionsOverall(
    @JsonProperty("count_total")
    val countTotal: Int?,

    @JsonProperty("count_open")
    val countOpen: Int?,

    @JsonProperty("pl_total")
    val totalProfitLoss: Double?,

    @JsonProperty("pl_realized")
    val realizedProfitLoss: Double?,

    @JsonProperty("pl_unrealized")
    val unrealizedProfitLoss: Double?
)
