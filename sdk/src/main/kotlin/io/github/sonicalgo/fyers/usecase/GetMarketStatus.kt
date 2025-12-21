package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.MarketStatusWrapperResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Fetches market status from API. */
@JvmSynthetic
internal fun executeGetMarketStatus(apiClient: ApiClient): List<MarketStatusItem> {
    val response: MarketStatusWrapperResponse<MarketStatusItem> = apiClient.get(
        endpoint = "/marketStatus",
        overrideBaseUrl = FyersConstants.BASE_URL_DATA
    )
    return response.statusListOrThrow()
}

/**
 * Individual market status item for an exchange/segment combination.
 *
 * @property exchange Exchange code (10=NSE, 11=MCX, 12=BSE)
 * @property segment Segment code (10=Equity, 11=FNO, 12=Currency, 20=Commodity)
 * @property marketType Type of market session (e.g., "NL" for normal)
 * @property status Current market status (e.g., "OPEN", "CLOSED")
 */
data class MarketStatusItem(
    @JsonProperty("exchange") val exchange: Int?,
    @JsonProperty("segment") val segment: Int?,
    @JsonProperty("market_type") val marketType: String?,
    @JsonProperty("status") val status: String?
)
