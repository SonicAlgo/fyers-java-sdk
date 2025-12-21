package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.PositionDetailsResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Exits a position by its ID via API. */
@JvmSynthetic
internal fun executeExitPositionById(apiClient: ApiClient, positionId: String) {
    val response: PositionDetailsResponse = apiClient.delete(
        endpoint = "/positions",
        body = mapOf("id" to positionId),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    response.validateOrThrow()
}
