package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.PositionDetailsResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Exits a position by its ID via API. */
internal fun executeExitPositionById(apiClient: ApiClient, positionId: String) {
    val response: PositionDetailsResponse = apiClient.delete(
        endpoint = "/positions",
        body = ExitSinglePositionParams(id = positionId),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    response.validateOrThrow()
}

/**
 * Request parameters for exiting a single position by ID.
 *
 * @property id Position ID to exit
 */
internal data class ExitSinglePositionParams(
    @JsonProperty("id")
    val id: String
)
