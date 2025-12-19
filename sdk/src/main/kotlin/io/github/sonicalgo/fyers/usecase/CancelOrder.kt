package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.IdResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.validation.Validators

/** Cancels an order via API. */
internal fun executeCancelOrder(apiClient: ApiClient, orderId: String): String {
    Validators.validateOrderId(orderId, "orderId")
    val response: IdResponse = apiClient.delete(
        endpoint = "/orders/sync",
        body = CancelOrderParams(id = orderId),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.idOrThrow()
}

/**
 * Request parameters for cancelling an order.
 *
 * @property id The order id to cancel (Mandatory)
 */
data class CancelOrderParams(
    @JsonProperty("id")
    val id: String
)
