package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.QuotesWrapperResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Fetches real-time quotes from API. */
@JvmSynthetic
internal fun executeGetQuotes(apiClient: ApiClient, symbols: List<String>): List<QuoteItem> {
    val response: QuotesWrapperResponse<QuoteItem> = apiClient.get(
        endpoint = "/quotes",
        queryParams = mapOf("symbols" to symbols.joinToString(",")),
        overrideBaseUrl = FyersConstants.BASE_URL_DATA
    )
    return response.quotesOrThrow()
}

/**
 * Individual quote data for a symbol.
 *
 * @property name Symbol name from the request (e.g., "NSE:SBIN-EQ")
 * @property status Status of this quote ("ok" or error message)
 * @property values Quote values containing price, volume, and other market data
 */
data class QuoteItem(
    @JsonProperty("n") val name: String?,
    @JsonProperty("s") val status: String?,
    @JsonProperty("v") val values: QuoteValues?
)

/**
 * Quote values containing price, volume, and other market data.
 *
 * @property change Absolute price change from previous close
 * @property changePercent Percentage price change from previous close
 * @property lastPrice Last traded price (LTP)
 * @property spread Difference between ask and bid price
 * @property askPrice Best ask (sell) price
 * @property bidPrice Best bid (buy) price
 * @property openPrice Today's opening price
 * @property highPrice Today's highest price
 * @property lowPrice Today's lowest price
 * @property prevClosePrice Previous day's closing price
 * @property volume Total traded volume for the day
 * @property shortName Short display name of the symbol
 * @property exchange Exchange name (NSE/BSE/MCX)
 * @property description Full description of the symbol
 * @property originalName Original trading symbol name
 * @property symbol Symbol in Fyers format (e.g., NSE:SBIN-EQ)
 * @property fyToken Unique Fyers token identifier for the symbol
 * @property tradeTime Last trade timestamp in epoch seconds
 */
data class QuoteValues(
    @JsonProperty("ch") val change: Double?,
    @JsonProperty("chp") val changePercent: Double?,
    @JsonProperty("lp") val lastPrice: Double?,
    @JsonProperty("spread") val spread: Double?,
    @JsonProperty("ask") val askPrice: Double?,
    @JsonProperty("bid") val bidPrice: Double?,
    @JsonProperty("open_price") val openPrice: Double?,
    @JsonProperty("high_price") val highPrice: Double?,
    @JsonProperty("low_price") val lowPrice: Double?,
    @JsonProperty("prev_close_price") val prevClosePrice: Double?,
    @JsonProperty("volume") val volume: Long?,
    @JsonProperty("short_name") val shortName: String?,
    @JsonProperty("exchange") val exchange: String?,
    @JsonProperty("description") val description: String?,
    @JsonProperty("original_name") val originalName: String?,
    @JsonProperty("symbol") val symbol: String?,
    @JsonProperty("fyToken") val fyToken: String?,
    @JsonProperty("tt") val tradeTime: Long?
)
