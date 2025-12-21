package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.TradeBookResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Fetches trades filtered by order tag from API. */
@JvmSynthetic
internal fun executeGetTradesByTag(apiClient: ApiClient, orderTag: String): List<TradeItem> {
    require(orderTag.isNotBlank()) { "orderTag cannot be empty" }
    val response: TradeBookResponse<TradeItem> = apiClient.get(
        endpoint = "/tradebook",
        queryParams = mapOf("order_tag" to orderTag),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.tradesOrThrow()
}
