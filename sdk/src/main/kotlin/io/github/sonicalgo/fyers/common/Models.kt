package io.github.sonicalgo.fyers.common

import com.fasterxml.jackson.annotation.JsonProperty

/**
 * Token data containing access and refresh tokens.
 * Used by: ValidateAuthCode, Login
 *
 * @property accessToken The token to be used for all subsequent API requests
 * @property refreshToken Token with 15-day validity to generate new access tokens (may be null for refresh token requests)
 */
data class TokenData(
    val accessToken: String?,
    val refreshToken: String?
)

/**
 * Result for individual order in multi-order operation.
 * Used by: PlaceMultiOrder, ModifyMultiOrder, CancelMultiOrder
 *
 * @property statusCode HTTP status code for the individual order (200 for success)
 * @property body The response body containing order details
 * @property statusDescription Description of the HTTP status (e.g., "HTTP/1.1 200 OK")
 */
data class MultiOrderResult(
    @JsonProperty("statusCode")
    val statusCode: Int?,

    @JsonProperty("body")
    val body: MultiOrderBody?,

    @JsonProperty("statusDescription")
    val statusDescription: String?
) {
    /**
     * Returns true if this individual order was successful.
     *
     * An order is considered successful when:
     * - HTTP statusCode is exactly 200 (not other 2xx codes)
     * - body.code is non-negative (0 or positive indicates success)
     */
    val isSuccess: Boolean get() = statusCode == 200 && (body?.code ?: -1) >= 0
}

/**
 * Body of a multi-order result.
 * Used by: PlaceMultiOrder, ModifyMultiOrder, CancelMultiOrder
 *
 * @property status Status - "ok" for success, "error" for failure
 * @property code Response code
 * @property message Response message
 * @property id Order ID if successful
 */
data class MultiOrderBody(
    @JsonProperty("s")
    val status: String?,

    @JsonProperty("code")
    val code: Int?,

    @JsonProperty("message")
    val message: String?,

    @JsonProperty("id")
    val id: String?
)
