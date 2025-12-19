package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.PositionDetailsResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Exits all open positions via API. */
internal fun executeExitAllPositions(apiClient: ApiClient) {
    val response: PositionDetailsResponse = apiClient.delete(
        endpoint = "/positions",
        body = ExitAllPositionsParams(),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    response.validateOrThrow()
}

/**
 * Request parameters for exiting all open positions.
 *
 * @property exitAll Set to 1 to exit all open positions
 */
internal data class ExitAllPositionsParams(
    @JsonProperty("exit_all")
    val exitAll: Int = 1
)
