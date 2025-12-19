package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.IdResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.validation.Validators

/** Cancels a GTT order via API. */
internal fun executeCancelGttOrder(apiClient: ApiClient, id: String): String {
    Validators.validateGttOrderId(id, "id")
    val response: IdResponse = apiClient.delete(
        endpoint = "/gtt/orders/sync",
        body = CancelGttOrderRequest(id = id),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.idOrThrow()
}

internal data class CancelGttOrderRequest(
    @JsonProperty("id") val id: String
)
