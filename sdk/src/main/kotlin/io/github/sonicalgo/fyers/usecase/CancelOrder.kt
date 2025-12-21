package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.IdResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.validation.Validators

/** Cancels an order via API. */
@JvmSynthetic
internal fun executeCancelOrder(apiClient: ApiClient, orderId: String): String {
    Validators.validateOrderId(orderId, "orderId")
    val response: IdResponse = apiClient.delete(
        endpoint = "/orders/sync",
        body = mapOf("id" to orderId),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.idOrThrow()
}
