package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonValue
import io.github.sonicalgo.fyers.common.DepthWrapperResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.util.toQueryParams

/** Fetches market depth from API. */
internal fun executeGetMarketDepth(apiClient: ApiClient, params: MarketDepthParams): Map<String, MarketDepthData> {
    val response: DepthWrapperResponse<MarketDepthData> = apiClient.get(
        endpoint = "/depth",
        queryParams = toQueryParams(params),
        overrideBaseUrl = FyersConstants.BASE_URL_DATA
    )
    return response.depthOrThrow()
}

/**
 * Request parameters for fetching market depth.
 *
 * @property symbol Symbol in FYERS format (Mandatory)
 * @property ohlcvFlag Set to INCLUDE to include OHLCV data in response
 */
data class MarketDepthParams(
    @JsonProperty("symbol")
    val symbol: String,

    @JsonProperty("ohlcv_flag")
    val ohlcvFlag: OhlcvFlag = OhlcvFlag.INCLUDE
)

/** OHLCV flag for market depth */
enum class OhlcvFlag(@JsonValue val value: Int) {
    @JsonProperty("0") EXCLUDE(0),
    @JsonProperty("1") INCLUDE(1);

    companion object {
        fun fromValue(value: Int): OhlcvFlag? = entries.find { it.value == value }
    }
}

/**
 * Market depth data (Level 2) for a symbol.
 *
 * @property totalBuyQuantity Total buy quantity across all bid levels
 * @property totalSellQuantity Total sell quantity across all ask levels
 * @property bids List of bid levels (buy orders) sorted by price descending
 * @property asks List of ask levels (sell orders) sorted by price ascending
 * @property openPrice Today's opening price
 * @property highPrice Today's highest price
 * @property lowPrice Today's lowest price
 * @property closePrice Previous day's closing price
 * @property changePercent Percentage price change from previous close
 * @property tickSize Minimum price movement for the symbol
 * @property change Absolute price change from previous close
 * @property lastTradedQuantity Quantity of the last trade
 * @property lastTradeTime Last trade timestamp in epoch milliseconds
 * @property lastTradedPrice Last traded price (LTP)
 * @property volume Total traded volume for the day
 * @property averageTradedPrice Average traded price for the day
 * @property lowerCircuit Lower circuit limit price
 * @property upperCircuit Upper circuit limit price
 * @property expiry Expiry date for derivatives (null for equity)
 * @property openInterest Open interest for F&O symbols
 * @property openInterestFlag Whether open interest data is available
 * @property prevDayOpenInterest Previous day's open interest
 * @property openInterestChangePercent Percentage change in open interest
 */
data class MarketDepthData(
    @JsonProperty("totalbuyqty") val totalBuyQuantity: Long?,
    @JsonProperty("totalsellqty") val totalSellQuantity: Long?,
    @JsonProperty("bids") val bids: List<DepthLevel>?,
    @JsonProperty("ask") val asks: List<DepthLevel>?,
    @JsonProperty("o") val openPrice: Double?,
    @JsonProperty("h") val highPrice: Double?,
    @JsonProperty("l") val lowPrice: Double?,
    @JsonProperty("c") val closePrice: Double?,
    @JsonProperty("chp") val changePercent: Double?,
    @JsonProperty("tick_Size") val tickSize: Double?,
    @JsonProperty("ch") val change: Double?,
    @JsonProperty("ltq") val lastTradedQuantity: Int?,
    @JsonProperty("ltt") val lastTradeTime: Long?,
    @JsonProperty("ltp") val lastTradedPrice: Double?,
    @JsonProperty("v") val volume: Long?,
    @JsonProperty("atp") val averageTradedPrice: Double?,
    @JsonProperty("lower_ckt") val lowerCircuit: Double?,
    @JsonProperty("upper_ckt") val upperCircuit: Double?,
    @JsonProperty("expiry") val expiry: String?,
    @JsonProperty("oi") val openInterest: Long?,
    @JsonProperty("oiflag") val openInterestFlag: Boolean?,
    @JsonProperty("pdoi") val prevDayOpenInterest: Long?,
    @JsonProperty("oipercent") val openInterestChangePercent: Double?
)

/**
 * Individual depth level (bid or ask) in market depth.
 *
 * @property price Price at this depth level
 * @property quantity Total quantity available at this price
 * @property orders Number of orders at this price level
 */
data class DepthLevel(
    @JsonProperty("price") val price: Double?,
    @JsonProperty("volume") val quantity: Long?,
    @JsonProperty("ord") val orders: Int?
)
