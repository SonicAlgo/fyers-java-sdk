package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.DataResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Fetches eDIS transaction status from API. */
internal fun executeInquireEdis(apiClient: ApiClient, transactionId: String): EdisInquiryData {
    val response: DataResponse<EdisInquiryData> = apiClient.post(
        endpoint = "/inquiry",
        body = EdisInquiryRequest(transactionId = transactionId),
        overrideBaseUrl = FyersConstants.BASE_URL_V2
    )
    return response.dataOrThrow()
}

// Internal request class for eDIS inquiry (transactionId should be base64 encoded)
internal data class EdisInquiryRequest(
    @JsonProperty("transactionId") val transactionId: String
)

/**
 * eDIS inquiry response data showing authorization status counts.
 *
 * Note: The API returns "SUCEESS_CNT" (with typo) - this matches the actual API response.
 *
 * @property failedCount Number of failed authorization attempts
 * @property successCount Number of successful authorization attempts
 */
data class EdisInquiryData(
    @JsonProperty("FAILED_CNT") val failedCount: Int?,
    @JsonProperty("SUCEESS_CNT") val successCount: Int?
)
