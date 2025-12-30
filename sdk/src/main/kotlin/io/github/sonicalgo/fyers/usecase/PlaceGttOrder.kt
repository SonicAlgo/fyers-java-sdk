package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.builder.GenerateBuilder
import io.github.sonicalgo.fyers.common.IdResponse
import io.github.sonicalgo.fyers.common.OrderSide
import io.github.sonicalgo.fyers.common.ProductType
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.util.Symbol
import io.github.sonicalgo.fyers.validation.Validators

/** Places a GTT order via API. */
@JvmSynthetic
internal fun executePlaceGttOrder(apiClient: ApiClient, params: PlaceGttOrderParams): String {
    Validators.validateSymbol(params.symbol)
    val response: IdResponse = apiClient.post(
        endpoint = "/gtt/orders/sync",
        body = params,
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.idOrThrow()
}

/**
 * Parameters for placing a GTT order.
 * GTT orders remain valid for 365 days or until triggered/cancelled.
 *
 * @property side Order side: BUY or SELL
 * @property symbol Symbol in FYERS format (e.g., "NSE:SBIN-EQ"). Use [Symbol] utility to build symbols.
 * @property productType Product type: CNC, INTRADAY, MARGIN
 * @property orderInfo Order information containing leg details
 */
@GenerateBuilder
data class PlaceGttOrderParams(
    @JsonProperty("side") val side: OrderSide,
    @JsonProperty("symbol") val symbol: String,
    @JsonProperty("productType") val productType: ProductType,
    @JsonProperty("orderInfo") val orderInfo: GttOrderInfo
)

/**
 * Order information for GTT order containing leg details.
 *
 * @property leg1 First leg of the GTT order
 * @property leg2 Second leg for OCO orders (optional for single GTT)
 */
@GenerateBuilder
data class GttOrderInfo(
    @JsonProperty("leg1") val leg1: GttOrderLeg,
    @JsonProperty("leg2") val leg2: GttOrderLeg? = null
)

/**
 * Individual leg of a GTT order.
 *
 * @property price The limit price at which order will be placed when triggered
 * @property triggerPrice The trigger price - when LTP crosses this, order is placed
 * @property qty The quantity for this leg
 */
@GenerateBuilder
data class GttOrderLeg(
    @JsonProperty("price") val price: Double,
    @JsonProperty("triggerPrice") val triggerPrice: Double? = null,
    @JsonProperty("qty") val qty: Int
)
