package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.PositionDetailsResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Exits multiple positions by their IDs via API. */
@JvmSynthetic
internal fun executeExitPositionsByIds(apiClient: ApiClient, positionIds: List<String>) {
    val response: PositionDetailsResponse = apiClient.delete(
        endpoint = "/positions",
        body = mapOf("id" to positionIds),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    response.validateOrThrow()
}
