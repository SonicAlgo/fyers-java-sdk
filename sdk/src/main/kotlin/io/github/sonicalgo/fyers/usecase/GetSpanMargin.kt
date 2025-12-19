package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.OrderSide
import io.github.sonicalgo.fyers.common.OrderType
import io.github.sonicalgo.fyers.common.ProductType
import io.github.sonicalgo.fyers.common.SpanMarginWrapperResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Calculates SPAN margin via API. */
internal fun executeGetSpanMargin(apiClient: ApiClient, items: List<SpanMarginItem>): SpanMarginData {
    val response: SpanMarginWrapperResponse = apiClient.post(
        endpoint = "/span_margin",
        body = SpanMarginRequest(data = items),
        overrideBaseUrl = FyersConstants.BASE_URL_V2
    )
    return response.dataOrThrow()
}

// Internal request wrapper for SPAN margin API
internal data class SpanMarginRequest(
    @JsonProperty("data") val data: List<SpanMarginItem>
)

/**
 * Individual item for SPAN margin calculation.
 *
 * @property symbol Symbol in FYERS format (e.g., "NSE:NIFTY24JUNFUT")
 * @property qty Quantity of the position
 * @property side Order side: BUY or SELL
 * @property type Order type: LIMIT, MARKET, STOP, STOP_LIMIT
 * @property productType Product type: CNC, INTRADAY, MARGIN
 * @property limitPrice Limit price for the order (default 0.0)
 * @property stopLoss Stop loss price (default 0.0)
 */
data class SpanMarginItem(
    @JsonProperty("symbol") val symbol: String,
    @JsonProperty("qty") val qty: Int,
    @JsonProperty("side") val side: OrderSide,
    @JsonProperty("type") val type: OrderType,
    @JsonProperty("productType") val productType: ProductType,
    @JsonProperty("limitPrice") val limitPrice: Double = 0.0,
    @JsonProperty("stopLoss") val stopLoss: Double = 0.0
)

/**
 * SPAN margin calculation result.
 *
 * @property spanMargin SPAN margin requirement
 * @property exposureMargin Exposure margin requirement
 * @property spreadBenefit Spread benefit (margin reduction for hedged positions)
 * @property totalMargin Total margin required
 * @property tradeMargin Margin required for the trade
 */
data class SpanMarginData(
    @JsonProperty("span") val spanMargin: Double?,
    @JsonProperty("exposure") val exposureMargin: Double?,
    @JsonProperty("spread_benefit") val spreadBenefit: Double?,
    @JsonProperty("total") val totalMargin: Double?,
    @JsonProperty("trade_margin") val tradeMargin: Double?
)
