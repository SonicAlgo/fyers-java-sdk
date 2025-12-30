package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.builder.GenerateBuilder
import io.github.sonicalgo.fyers.common.PositionDetailsResponse
import io.github.sonicalgo.fyers.common.PositionSide
import io.github.sonicalgo.fyers.common.ProductType
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.util.Symbol

/** Converts a position between product types via API. */
@JvmSynthetic
internal fun executeConvertPosition(apiClient: ApiClient, params: ConvertPositionParams) {
    val response: PositionDetailsResponse = apiClient.post(
        endpoint = "/positions",
        body = params,
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    response.validateOrThrow()
}

/**
 * Request parameters for converting a position from one product type to another.
 * Conversion is only allowed during market hours.
 *
 * @property symbol Symbol in FYERS format (e.g., "NSE:SBIN-EQ"). Use [Symbol] utility to build symbols.
 * @property overnight 0 for intraday conversion, 1 for overnight
 * @property positionSide Position side: LONG or SHORT
 * @property convertQty The quantity to convert
 * @property convertFrom Source product type: CNC, INTRADAY, MARGIN
 * @property convertTo Target product type: CNC, INTRADAY, MARGIN
 */
@GenerateBuilder
data class ConvertPositionParams(
    @JsonProperty("symbol")
    val symbol: String,

    @JsonProperty("overnight")
    val overnight: Int,

    @JsonProperty("positionSide")
    val positionSide: PositionSide,

    @JsonProperty("convertQty")
    val convertQty: Int,

    @JsonProperty("convertFrom")
    val convertFrom: ProductType,

    @JsonProperty("convertTo")
    val convertTo: ProductType
)
