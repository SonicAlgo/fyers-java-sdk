package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.PositionDetailsResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Exits all open positions via API. */
@JvmSynthetic
internal fun executeExitAllPositions(apiClient: ApiClient) {
    val response: PositionDetailsResponse = apiClient.delete(
        endpoint = "/positions",
        body = mapOf("exit_all" to 1),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    response.validateOrThrow()
}
