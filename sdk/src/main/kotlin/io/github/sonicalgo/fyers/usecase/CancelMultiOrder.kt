package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.MultiOrderResult
import io.github.sonicalgo.fyers.common.MultiOrderWrapperResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.validation.Validators

private const val MAX_MULTI_ORDER_COUNT = 10

/** Cancels multiple orders via API. */
internal fun executeCancelMultiOrder(
    apiClient: ApiClient,
    orderIds: List<String>
): List<MultiOrderResult> {
    Validators.validateListSize(orderIds, MAX_MULTI_ORDER_COUNT, "cancelMultiOrder")

    val response: MultiOrderWrapperResponse<MultiOrderResult> = apiClient.delete(
        endpoint = "/multi-order/sync",
        body = orderIds.map { CancelOrderParams(id = it) },
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.resultsOrThrow()
}
