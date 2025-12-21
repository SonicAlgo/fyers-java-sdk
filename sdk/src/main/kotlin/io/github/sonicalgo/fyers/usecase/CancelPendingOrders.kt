package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.StatusResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Cancels pending orders linked to positions via API. */
@JvmSynthetic
internal fun executeCancelPendingOrders(apiClient: ApiClient, positionId: String?) {
    val body = buildMap<String, Any> {
        put("pending_orders_cancel", 1)
        if (positionId != null) {
            put("id", positionId)
        }
    }
    val response: StatusResponse = apiClient.delete(
        endpoint = "/positions",
        body = body,
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    response.validateOrThrow()
}
