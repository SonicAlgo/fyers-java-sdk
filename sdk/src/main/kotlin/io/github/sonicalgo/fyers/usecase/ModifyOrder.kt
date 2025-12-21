package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.builder.GenerateBuilder
import io.github.sonicalgo.fyers.common.IdResponse
import io.github.sonicalgo.fyers.common.OrderSide
import io.github.sonicalgo.fyers.common.OrderType
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.validation.Validators

/** Modifies an order via API. */
@JvmSynthetic
internal fun executeModifyOrder(apiClient: ApiClient, params: ModifyOrderParams): String {
    Validators.validateOrderId(params.id, "id")
    val response: IdResponse = apiClient.patch(
        endpoint = "/orders/sync",
        body = params,
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.idOrThrow()
}

/**
 * Request parameters for modifying an existing order.
 * Only pending orders can be modified.
 *
 * @property id The order id to modify (Mandatory)
 * @property type Order type: LIMIT, MARKET, STOP(SL-M), STOP_LIMIT(SL-L) (Mandatory)
 * @property side Order side: BUY or SELL (optional)
 * @property limitPrice New limit price for the order
 * @property stopPrice New stop/trigger price for the order
 * @property qty New quantity for the order
 * @property disclosedQty New disclosed quantity (allowed only for Equity)
 */
@GenerateBuilder
data class ModifyOrderParams(
    @JsonProperty("id")
    val id: String,

    @JsonProperty("type")
    val type: OrderType,

    @JsonProperty("side")
    val side: OrderSide? = null,

    @JsonProperty("limitPrice")
    val limitPrice: Double? = null,

    @JsonProperty("stopPrice")
    val stopPrice: Double? = null,

    @JsonProperty("qty")
    val qty: Int? = null,

    @JsonProperty("disclosedQty")
    val disclosedQty: Int? = null
)
