package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.MultiOrderMarginWrapperResponse
import io.github.sonicalgo.fyers.common.OrderSide
import io.github.sonicalgo.fyers.common.OrderType
import io.github.sonicalgo.fyers.common.ProductType
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Calculates margin for multiple orders via API. */
internal fun executeGetMultiOrderMargin(apiClient: ApiClient, items: List<MultiOrderMarginItem>): MultiOrderMarginData {
    val response: MultiOrderMarginWrapperResponse = apiClient.post(
        endpoint = "/multiorder/margin",
        body = MultiOrderMarginRequest(data = items),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.dataOrThrow()
}

// Internal request wrapper for multi-order margin API
internal data class MultiOrderMarginRequest(
    @JsonProperty("data") val data: List<MultiOrderMarginItem>
)

/**
 * Individual order item for multi-order margin calculation.
 *
 * @property symbol Symbol in FYERS format (e.g., "NSE:SBIN-EQ")
 * @property qty Quantity of the order
 * @property side Order side: BUY or SELL
 * @property type Order type: LIMIT, MARKET, STOP, STOP_LIMIT
 * @property productType Product type: CNC, INTRADAY, MARGIN, CO, BO
 * @property limitPrice Limit price for the order (default 0.0)
 * @property stopLoss Stop loss price for CO/BO orders (default 0.0)
 * @property stopPrice Stop/trigger price for SL orders (default 0.0)
 * @property takeProfit Take profit price for BO orders (default 0.0)
 */
data class MultiOrderMarginItem(
    @JsonProperty("symbol") val symbol: String,
    @JsonProperty("qty") val qty: Int,
    @JsonProperty("side") val side: OrderSide,
    @JsonProperty("type") val type: OrderType,
    @JsonProperty("productType") val productType: ProductType,
    @JsonProperty("limitPrice") val limitPrice: Double = 0.0,
    @JsonProperty("stopLoss") val stopLoss: Double = 0.0,
    @JsonProperty("stopPrice") val stopPrice: Double = 0.0,
    @JsonProperty("takeProfit") val takeProfit: Double = 0.0
)

/**
 * Multi-order margin calculation result.
 *
 * @property availableMargin Available margin in the account
 * @property totalMargin Total margin currently utilized
 * @property newOrderMargin Additional margin required for the new orders
 */
data class MultiOrderMarginData(
    @JsonProperty("margin_avail") val availableMargin: Double?,
    @JsonProperty("margin_total") val totalMargin: Double?,
    @JsonProperty("margin_new_order") val newOrderMargin: Double?
)
