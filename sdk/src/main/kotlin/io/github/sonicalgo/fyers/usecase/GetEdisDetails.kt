package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.EdisDetailsListWrapperResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Fetches eDIS details from API. */
internal fun executeGetEdisDetails(apiClient: ApiClient): List<EdisDetailsItem> {
    val response: EdisDetailsListWrapperResponse<EdisDetailsItem> = apiClient.get(
        endpoint = "/details",
        overrideBaseUrl = FyersConstants.BASE_URL_V2
    )
    return response.dataOrThrow()
}

/**
 * eDIS (Electronic Delivery Instruction Slip) transaction details item.
 *
 * @property transactionId Unique transaction identifier
 * @property internalTransactionId Internal Fyers transaction ID
 * @property dpTransactionId Depository Participant transaction ID
 * @property clientId Client ID of the Fyers user
 * @property isin ISIN (International Securities Identification Number) of the security
 * @property quantity Authorized quantity for the transaction
 * @property quantityUtilized Quantity already utilized from the authorization
 * @property entryDate Date when the authorization was created
 * @property startDate Start date of the authorization validity
 * @property endDate End date of the authorization validity
 * @property numberOfDays Number of days the authorization is valid
 * @property source Source of the eDIS request
 * @property status Current status of the authorization
 * @property reason Reason for rejection/failure (if any)
 * @property errorCode Error code (if any)
 * @property errorCount Number of errors encountered
 */
data class EdisDetailsItem(
    @JsonProperty("transactionId") val transactionId: String?,
    @JsonProperty("internalTxnId") val internalTransactionId: String?,
    @JsonProperty("dpTxnId") val dpTransactionId: String?,
    @JsonProperty("clientId") val clientId: String?,
    @JsonProperty("isin") val isin: String?,
    @JsonProperty("qty") val quantity: Double?,
    @JsonProperty("qtyUtlize") val quantityUtilized: Double?,
    @JsonProperty("entryDate") val entryDate: String?,
    @JsonProperty("startDate") val startDate: String?,
    @JsonProperty("endDate") val endDate: String?,
    @JsonProperty("noOfDays") val numberOfDays: Int?,
    @JsonProperty("source") val source: String?,
    @JsonProperty("status") val status: String?,
    @JsonProperty("reason") val reason: String?,
    @JsonProperty("errCode") val errorCode: String?,
    @JsonProperty("errorCount") val errorCount: String?
)
