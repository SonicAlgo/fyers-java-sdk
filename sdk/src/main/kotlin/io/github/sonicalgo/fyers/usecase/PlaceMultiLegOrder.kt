package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonValue
import io.github.sonicalgo.builder.GenerateBuilder
import io.github.sonicalgo.fyers.common.*
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Places a multi-leg order via API. */
@JvmSynthetic
internal fun executePlaceMultiLegOrder(apiClient: ApiClient, params: PlaceMultiLegOrderParams): String {
    // Validate leg3 is required for 3-leg orders
    if (params.orderType == MultiLegOrderType.THREE_LEG) {
        require(params.legs.leg3 != null) { "leg3 is required for THREE_LEG orders" }
    }
    val response: IdResponse = apiClient.post(
        endpoint = "/multileg/orders/sync",
        body = params,
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.idOrThrow()
}

/**
 * Request parameters for placing a multi-leg order (2 or 3 legs).
 * Note: All symbols must be related to the same underlying and belong to same stream group.
 *
 * @property orderTag Optional tag to assign to the order
 * @property productType Product type: INTRADAY or MARGIN (Mandatory)
 * @property offlineOrder false when market is open, true for AMO (Mandatory)
 * @property orderType Order type: TWO_LEG for 2 legs, THREE_LEG for 3 legs (Mandatory)
 * @property validity Order validity: IOC (Immediate or Cancel) (Mandatory)
 * @property legs The multi-leg order legs object containing leg1, leg2, and optionally leg3 (Mandatory)
 */
@GenerateBuilder
data class PlaceMultiLegOrderParams(
    @JsonProperty("orderTag")
    val orderTag: String? = null,

    @JsonProperty("productType")
    val productType: ProductType,

    @JsonProperty("offlineOrder")
    val offlineOrder: Boolean = false,

    @JsonProperty("orderType")
    val orderType: MultiLegOrderType,

    @JsonProperty("validity")
    val validity: OrderValidity = OrderValidity.IOC,

    @JsonProperty("legs")
    val legs: MultiLegOrderLegs
)

/**
 * Container for multi-leg order legs.
 *
 * @property leg1 First leg of the multi-leg order (Mandatory)
 * @property leg2 Second leg of the multi-leg order (Mandatory)
 * @property leg3 Third leg of the multi-leg order (Required for 3L orders)
 */
@GenerateBuilder
data class MultiLegOrderLegs(
    @JsonProperty("leg1")
    val leg1: MultiLegOrderLeg,

    @JsonProperty("leg2")
    val leg2: MultiLegOrderLeg,

    @JsonProperty("leg3")
    val leg3: MultiLegOrderLeg? = null
)

/**
 * Individual leg of a multi-leg order.
 *
 * @property symbol Symbol in FYERS format
 * @property qty The quantity - should be in multiples of lot size for derivatives (Mandatory)
 * @property side Order side: BUY or SELL (Mandatory)
 * @property type Order type: LIMIT (Mandatory)
 * @property limitPrice Limit price for the order (Mandatory)
 */
@GenerateBuilder
data class MultiLegOrderLeg(
    @JsonProperty("symbol")
    val symbol: String,

    @JsonProperty("qty")
    val qty: Int,

    @JsonProperty("side")
    val side: OrderSide,

    @JsonProperty("type")
    val type: OrderType,

    @JsonProperty("limitPrice")
    val limitPrice: Double
)

/**
 * MultiLegOrderType represents the type of multi-leg order.
 *
 * @property value The string value used in API requests
 */
enum class MultiLegOrderType(@JsonValue val value: String) {
    /** 2 leg order */
    @JsonProperty("2L")
    TWO_LEG("2L"),

    /** 3 leg order */
    @JsonProperty("3L")
    THREE_LEG("3L");

    companion object {
        @JvmStatic
        fun fromValue(value: String): MultiLegOrderType? = entries.find { it.value == value }
    }
}
