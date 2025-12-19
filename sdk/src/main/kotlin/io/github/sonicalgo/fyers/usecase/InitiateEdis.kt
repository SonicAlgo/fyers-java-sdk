package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.DataResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Initiates eDIS transaction via API. */
internal fun executeInitiateEdis(apiClient: ApiClient, records: List<EdisRecord>): String {
    val response: DataResponse<String> = apiClient.post(
        endpoint = "/index",
        body = EdisIndexRequest(recordLst = records),
        overrideBaseUrl = FyersConstants.BASE_URL_V2
    )
    return response.dataOrThrow()
}

// Internal request wrapper for eDIS initiation API
internal data class EdisIndexRequest(
    @JsonProperty("recordLst") val recordLst: List<EdisRecord>
)

/**
 * Individual record for eDIS authorization.
 *
 * @property isinCode ISIN code of the security
 * @property qty Quantity to authorize (as string)
 * @property symbol Symbol in FYERS format (e.g., "NSE:SAIL-EQ")
 */
data class EdisRecord(
    @JsonProperty("isin_code") val isinCode: String,
    @JsonProperty("qty") val qty: String,
    @JsonProperty("symbol") val symbol: String
)
