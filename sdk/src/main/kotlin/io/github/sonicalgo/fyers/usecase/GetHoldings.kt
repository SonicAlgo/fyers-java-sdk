package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonValue
import io.github.sonicalgo.fyers.common.Exchange
import io.github.sonicalgo.fyers.common.HoldingsWrapperResponse
import io.github.sonicalgo.fyers.common.Segment
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Fetches holdings from API. */
@JvmSynthetic
internal fun executeGetHoldings(apiClient: ApiClient): HoldingsData {
    val response: HoldingsWrapperResponse<HoldingItem, HoldingsOverall> = apiClient.get(
        endpoint = "/holdings",
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    response.validateOrThrow()
    return HoldingsData(
        holdings = response.holdings ?: emptyList(),
        overall = response.overall
    )
}

/**
 * Holdings data containing list of holdings and overall summary.
 *
 * @property holdings List of individual holdings
 * @property overall Overall holdings summary
 */
data class HoldingsData(
    val holdings: List<HoldingItem>?,
    val overall: HoldingsOverall?
)

/**
 * HoldingType represents the type of holding in demat account.
 *
 * @property value The string value used in API requests/responses
 */
enum class HoldingType(@JsonValue val value: String) {
    /** T1 - Shares purchased but not yet delivered to demat account */
    @JsonProperty("T1")
    T1("T1"),

    /** HLD - Shares available in demat account */
    @JsonProperty("HLD")
    HLD("HLD");

    companion object {
        fun fromValue(value: String): HoldingType? = entries.find { it.value == value }
    }
}

/**
 * Individual holding item representing a specific stock/MF holding.
 *
 * @property symbol Symbol in FYERS format
 * @property holdingType Identify the type of holding - T1 (not delivered) or HLD (in demat)
 * @property quantity The quantity of the symbol which the user has at the beginning of the day
 * @property remainingQuantity This reflects the quantity minus the quantity sold during the day
 * @property profitLoss Profit and loss made on this holding
 * @property costPrice The original buy price of the holding
 * @property marketValue The market value of the current holding
 * @property lastTradedPrice LTP is the price from which the next sale of the stocks happens
 * @property id The unique value for each holding
 * @property fyToken Fytoken is a unique identifier for every symbol
 * @property exchange The exchange in which the holding is traded (NSE, MCX, BSE)
 * @property segment The segment in which the holding is taken (EQUITY, FNO, CURRENCY, COMMODITY)
 * @property isin Unique ISIN provided by exchange for each symbol
 * @property quantityT1 Quantity on T+1 day (purchased but not yet delivered)
 * @property remainingPledgeQuantity Remaining pledged quantity
 * @property collateralQuantity Pledged/collateral quantity
 */
data class HoldingItem(
    @JsonProperty("symbol")
    val symbol: String?,

    @JsonProperty("holdingType")
    val holdingType: HoldingType?,

    @JsonProperty("quantity")
    val quantity: Int?,

    @JsonProperty("remainingQuantity")
    val remainingQuantity: Int?,

    @JsonProperty("pl")
    val profitLoss: Double?,

    @JsonProperty("costPrice")
    val costPrice: Double?,

    @JsonProperty("marketVal")
    val marketValue: Double?,

    @JsonProperty("ltp")
    val lastTradedPrice: Double?,

    @JsonProperty("id")
    val id: Int?,

    @JsonProperty("fyToken")
    val fyToken: String?,

    @JsonProperty("exchange")
    val exchange: Exchange?,

    @JsonProperty("segment")
    val segment: Segment?,

    @JsonProperty("isin")
    val isin: String?,

    @JsonProperty("qty_t1")
    val quantityT1: Int?,

    @JsonProperty("remainingPledgeQuantity")
    val remainingPledgeQuantity: Int?,

    @JsonProperty("collateralQuantity")
    val collateralQuantity: Int?
)

/**
 * Overall holdings summary.
 *
 * @property countTotal Total number of holdings present
 * @property totalInvestment Invested amount for the current holdings
 * @property totalCurrentValue The present value of the holdings
 * @property totalProfitLoss Total profit and loss made
 * @property pnlPercent Percentage value of the total profit and loss
 */
data class HoldingsOverall(
    @JsonProperty("count_total")
    val countTotal: Int?,

    @JsonProperty("total_investment")
    val totalInvestment: Double?,

    @JsonProperty("total_current_value")
    val totalCurrentValue: Double?,

    @JsonProperty("total_pl")
    val totalProfitLoss: Double?,

    @JsonProperty("pnl_perc")
    val pnlPercent: Double?
)
