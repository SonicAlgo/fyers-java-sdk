package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.OrderBookResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.validation.Validators

/** Fetches a specific order by ID from API. */
@JvmSynthetic
internal fun executeGetOrderById(apiClient: ApiClient, orderId: String): OrderItem? {
    Validators.validateOrderId(orderId, "orderId")
    val response: OrderBookResponse<OrderItem> = apiClient.get(
        endpoint = "/orders",
        queryParams = mapOf("id" to orderId),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.ordersOrThrow().firstOrNull()
}
