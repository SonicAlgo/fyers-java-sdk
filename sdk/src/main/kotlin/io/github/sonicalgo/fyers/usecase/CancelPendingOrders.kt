package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.StatusResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Cancels pending orders linked to positions via API. */
internal fun executeCancelPendingOrders(apiClient: ApiClient, params: CancelPendingOrdersParams) {
    val response: StatusResponse = apiClient.delete(
        endpoint = "/positions",
        body = params,
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    response.validateOrThrow()
}

/**
 * Request parameters for cancelling pending orders linked to positions.
 *
 * @property pendingOrdersCancel Set to 1 to cancel pending orders
 * @property id Optional position ID to cancel specific position's pending orders
 */
data class CancelPendingOrdersParams(
    @JsonProperty("pending_orders_cancel")
    val pendingOrdersCancel: Int = 1,

    @JsonProperty("id")
    val id: String? = null
)
