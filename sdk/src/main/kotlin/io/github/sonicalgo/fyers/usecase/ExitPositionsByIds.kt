package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.PositionDetailsResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Exits multiple positions by their IDs via API. */
internal fun executeExitPositionsByIds(apiClient: ApiClient, positionIds: List<String>) {
    val response: PositionDetailsResponse = apiClient.delete(
        endpoint = "/positions",
        body = ExitMultiplePositionsParams(id = positionIds),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    response.validateOrThrow()
}

/**
 * Request parameters for exiting multiple positions by IDs.
 *
 * @property id List of position IDs to exit
 */
internal data class ExitMultiplePositionsParams(
    @JsonProperty("id")
    val id: List<String>
)
