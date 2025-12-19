package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.MultiOrderResult
import io.github.sonicalgo.fyers.common.MultiOrderWrapperResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.validation.Validators

private const val MAX_MULTI_ORDER_COUNT = 10

/** Places multiple orders via API. */
internal fun executePlaceMultiOrder(
    apiClient: ApiClient,
    orders: List<PlaceOrderParams>
): List<MultiOrderResult> {
    Validators.validateListSize(orders, MAX_MULTI_ORDER_COUNT, "placeMultiOrder")

    val response: MultiOrderWrapperResponse<MultiOrderResult> = apiClient.post(
        endpoint = "/multi-order/sync",
        body = orders,
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.resultsOrThrow()
}
