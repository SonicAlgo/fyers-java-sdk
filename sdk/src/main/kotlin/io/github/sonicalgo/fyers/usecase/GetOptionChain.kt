package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.DataResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.util.toQueryParams

/** Fetches option chain data from API. */
internal fun executeGetOptionChain(apiClient: ApiClient, params: OptionChainParams): OptionChainData {
    val response: DataResponse<OptionChainData> = apiClient.get(
        endpoint = "/options-chain-v3",
        queryParams = toQueryParams(params),
        overrideBaseUrl = FyersConstants.BASE_URL_DATA
    )
    return response.dataOrThrow()
}

/**
 * Request parameters for fetching option chain data.
 *
 * @property symbol Underlying symbol (Mandatory)
 * @property strikeCount Number of strikes above and below ATM to fetch (Mandatory)
 * @property timestamp Optional timestamp filter
 */
data class OptionChainParams(
    @JsonProperty("symbol") val symbol: String,
    @JsonProperty("strikecount") val strikeCount: Int,
    @JsonProperty("timestamp") val timestamp: String? = null
)

/**
 * Option chain data containing all strikes and market information.
 *
 * @property callOpenInterest Total open interest for all call options
 * @property putOpenInterest Total open interest for all put options
 * @property expiryData List of available expiry dates
 * @property indiaVixData India VIX (volatility index) data
 * @property optionsChain Flat list of option chain items (underlying, CE, PE)
 */
data class OptionChainData(
    @JsonProperty("callOi") val callOpenInterest: Long?,
    @JsonProperty("putOi") val putOpenInterest: Long?,
    @JsonProperty("expiryData") val expiryData: List<ExpiryData>?,
    @JsonProperty("indiavixData") val indiaVixData: IndiaVixData?,
    @JsonProperty("optionsChain") val optionsChain: List<OptionChainItem>?
)

/**
 * Expiry date information for options.
 *
 * @property date Date in display format
 * @property expiry Expiry identifier used in API
 */
data class ExpiryData(
    @JsonProperty("date") val date: String?,
    @JsonProperty("expiry") val expiry: String?
)

/**
 * India VIX (Volatility Index) data.
 *
 * @property lastPrice Current VIX value
 * @property change Absolute change in VIX
 * @property changePercent Percentage change in VIX
 * @property symbol VIX symbol identifier
 */
data class IndiaVixData(
    @JsonProperty("ltp") val lastPrice: Double?,
    @JsonProperty("ch") val change: Double?,
    @JsonProperty("chp") val changePercent: Double?,
    @JsonProperty("symbol") val symbol: String?
)

/**
 * Option chain item representing underlying, call (CE), or put (PE) option.
 * The optionType field indicates what type of item this is:
 * - Empty string ("") = Underlying/Spot
 * - "CE" = Call option
 * - "PE" = Put option
 *
 * @property symbol Symbol in Fyers format
 * @property fyToken Unique Fyers token identifier
 * @property optionType Option type: "" (underlying), "CE" (call), "PE" (put)
 * @property strikePrice Strike price (null for underlying)
 * @property askPrice Best ask (sell) price
 * @property bidPrice Best bid (buy) price
 * @property lastPrice Last traded price (LTP)
 * @property ltpChange Absolute change in LTP
 * @property ltpChangePercent Percentage change in LTP
 * @property openInterest Current open interest
 * @property oiChange Change in open interest
 * @property oiChangePercent Percentage change in open interest
 * @property prevOpenInterest Previous day's open interest
 * @property volume Total traded volume
 * @property exchange Exchange name (NSE/BSE)
 * @property exSymbol Exchange symbol
 * @property description Symbol description
 * @property futurePrice Future/spot price (for underlying)
 * @property futurePriceChange Change in future price (for underlying)
 * @property futurePriceChangePercent Percentage change in future price (for underlying)
 */
data class OptionChainItem(
    @JsonProperty("symbol") val symbol: String?,
    @JsonProperty("fyToken") val fyToken: String?,
    @JsonProperty("option_type") val optionType: String?,
    @JsonProperty("strike_price") val strikePrice: Int?,
    @JsonProperty("ask") val askPrice: Double?,
    @JsonProperty("bid") val bidPrice: Double?,
    @JsonProperty("ltp") val lastPrice: Double?,
    @JsonProperty("ltpch") val ltpChange: Double?,
    @JsonProperty("ltpchp") val ltpChangePercent: Double?,
    @JsonProperty("oi") val openInterest: Long?,
    @JsonProperty("oich") val oiChange: Long?,
    @JsonProperty("oichp") val oiChangePercent: Double?,
    @JsonProperty("prev_oi") val prevOpenInterest: Long?,
    @JsonProperty("volume") val volume: Long?,
    @JsonProperty("exchange") val exchange: String?,
    @JsonProperty("ex_symbol") val exSymbol: String?,
    @JsonProperty("description") val description: String?,
    @JsonProperty("fp") val futurePrice: Double?,
    @JsonProperty("fpch") val futurePriceChange: Double?,
    @JsonProperty("fpchp") val futurePriceChangePercent: Double?
)
