package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.MultiOrderResult
import io.github.sonicalgo.fyers.common.MultiOrderWrapperResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.validation.Validators

private const val MAX_MULTI_ORDER_COUNT = 10

/** Modifies multiple orders via API. */
internal fun executeModifyMultiOrder(
    apiClient: ApiClient,
    orders: List<ModifyOrderParams>
): List<MultiOrderResult> {
    Validators.validateListSize(orders, MAX_MULTI_ORDER_COUNT, "modifyMultiOrder")

    val response: MultiOrderWrapperResponse<MultiOrderResult> = apiClient.patch(
        endpoint = "/multi-order/sync",
        body = orders,
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.resultsOrThrow()
}
