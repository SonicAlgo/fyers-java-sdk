package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.builder.GenerateBuilder
import io.github.sonicalgo.fyers.common.*
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.validation.Validators

/** Places a single order via API. */
@JvmSynthetic
internal fun executePlaceOrder(apiClient: ApiClient, params: PlaceOrderParams): String {
    validatePlaceOrderParams(params)
    val response: IdResponse = apiClient.post(
        endpoint = "/orders/sync",
        body = params,
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.idOrThrow()
}

/**
 * Request parameters for placing a single order.
 *
 * @property symbol Symbol in FYERS format. Use `NSE.equity("SBIN")` in Kotlin or `Symbol.equity(Exchange.NSE, "SBIN")` in Java (Required)
 * @property qty The quantity - should be in multiples of lot size for derivatives (Required)
 * @property type Order type: LIMIT, MARKET, STOP(SL-M), STOP_LIMIT(SL-L) (Required)
 * @property side Order side: BUY or SELL (Required)
 * @property productType Product type: CNC, INTRADAY, MARGIN, CO, BO, MTF (Required)
 * @property limitPrice Limit price - required for LIMIT and STOP_LIMIT orders. Default: 0.0
 * @property stopPrice Stop/trigger price - required for STOP and STOP_LIMIT orders. Default: 0.0
 * @property disclosedQty Disclosed quantity - allowed only for Equity. Default: 0
 * @property validity Order validity: DAY or IOC (Required)
 * @property offlineOrder false when market is open, true for AMO (After Market Order). Default: false
 * @property stopLoss Stop loss price in points - required for CO and BO orders. Default: 0.0
 * @property takeProfit Take profit price in points - required for BO orders only. Default: 0.0
 * @property orderTag Optional tag to assign to the order. Alphanumeric, max 30 chars
 * @property isSliceOrder When true, large orders are split into smaller orders if quantity exceeds freeze quantity. Default: false
 */
@GenerateBuilder
data class PlaceOrderParams(
    @JsonProperty("symbol")
    val symbol: String,

    @JsonProperty("qty")
    val qty: Int,

    @JsonProperty("type")
    val type: OrderType,

    @JsonProperty("side")
    val side: OrderSide,

    @JsonProperty("productType")
    val productType: ProductType,

    @JsonProperty("limitPrice")
    val limitPrice: Double = 0.0,

    @JsonProperty("stopPrice")
    val stopPrice: Double = 0.0,

    @JsonProperty("disclosedQty")
    val disclosedQty: Int = 0,

    @JsonProperty("validity")
    val validity: OrderValidity,

    @JsonProperty("offlineOrder")
    val offlineOrder: Boolean = false,

    @JsonProperty("stopLoss")
    val stopLoss: Double = 0.0,

    @JsonProperty("takeProfit")
    val takeProfit: Double = 0.0,

    @JsonProperty("orderTag")
    val orderTag: String? = null,

    @JsonProperty("isSliceOrder")
    val isSliceOrder: Boolean = false
)

// Validates PlaceOrderParams
private fun validatePlaceOrderParams(params: PlaceOrderParams) {
    Validators.validateSymbol(params.symbol, "symbol")
    Validators.validateQuantity(params.qty, "qty")

    // Validate prices based on order type
    when (params.type) {
        OrderType.LIMIT -> {
            require(params.limitPrice > 0) { "limitPrice must be greater than 0 for LIMIT orders" }
        }
        OrderType.STOP -> {
            require(params.stopPrice > 0) { "stopPrice must be greater than 0 for STOP orders" }
        }
        OrderType.STOP_LIMIT -> {
            require(params.limitPrice > 0) { "limitPrice must be greater than 0 for STOP_LIMIT orders" }
            require(params.stopPrice > 0) { "stopPrice must be greater than 0 for STOP_LIMIT orders" }
        }
        OrderType.MARKET -> { /* No price validation needed for MARKET orders */ }
    }

    // Validate CO (Cover Order) specific requirements
    if (params.productType == ProductType.CO) {
        require(params.stopLoss > 0) { "stopLoss must be greater than 0 for CO orders" }
    }

    // Validate BO (Bracket Order) specific requirements
    if (params.productType == ProductType.BO) {
        require(params.stopLoss > 0) { "stopLoss must be greater than 0 for BO orders" }
        require(params.takeProfit > 0) { "takeProfit must be greater than 0 for BO orders" }
    }
}
