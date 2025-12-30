package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.builder.GenerateBuilder
import io.github.sonicalgo.fyers.common.PositionDetailsResponse
import io.github.sonicalgo.fyers.common.PositionSide
import io.github.sonicalgo.fyers.common.ProductType
import io.github.sonicalgo.fyers.common.Segment
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Exits positions matching the specified filters via API. */
@JvmSynthetic
internal fun executeExitPositionsByFilter(apiClient: ApiClient, params: ExitPositionByFilterParams) {
    val response: PositionDetailsResponse = apiClient.delete(
        endpoint = "/positions",
        body = params,
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    response.validateOrThrow()
}

/**
 * Request parameters for exiting positions by segment, side, and product type.
 *
 * @property segment List of segments: EQUITY, FNO, CURRENCY, COMMODITY
 * @property side List of sides: LONG or SHORT
 * @property productType List of product types: CNC, INTRADAY, MARGIN, CO, BO
 */
@GenerateBuilder
data class ExitPositionByFilterParams(
    @JsonProperty("segment")
    val segment: List<Segment>,

    @JsonProperty("side")
    val side: List<PositionSide>,

    @JsonProperty("productType")
    val productType: List<ProductType>
)
