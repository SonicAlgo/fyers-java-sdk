package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.OrderBookResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Fetches orders filtered by order tag from API. */
@JvmSynthetic
internal fun executeGetOrdersByTag(apiClient: ApiClient, orderTag: String): List<OrderItem> {
    require(orderTag.isNotBlank()) { "orderTag cannot be empty" }
    val response: OrderBookResponse<OrderItem> = apiClient.get(
        endpoint = "/orders",
        queryParams = mapOf("order_tag" to orderTag),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.ordersOrThrow()
}
