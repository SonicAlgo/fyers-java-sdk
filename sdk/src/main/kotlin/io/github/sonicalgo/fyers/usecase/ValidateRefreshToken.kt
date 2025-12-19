package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.ValidateRefreshTokenWrapperResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConfig
import io.github.sonicalgo.fyers.config.FyersConstants

// Refreshes access token using refresh token
internal fun executeValidateRefreshToken(
    apiClient: ApiClient,
    config: FyersConfig,
    params: ValidateRefreshTokenParams
): String {
    val appIdHash = computeAppIdHash(config.appId, params.appSecret)
    val response: ValidateRefreshTokenWrapperResponse = apiClient.post(
        endpoint = "/validate-refresh-token",
        body = ValidateRefreshTokenRequest(
            appIdHash = appIdHash,
            refreshToken = params.refreshToken,
            pin = params.pin
        ),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.accessTokenOrThrow()
}

/**
 * Parameters for refreshing access token.
 *
 * @property appSecret The application secret (from Fyers dashboard)
 * @property refreshToken The refresh token previously obtained from validateAuthCode
 * @property pin The user's 4-digit PIN
 */
data class ValidateRefreshTokenParams(
    val appSecret: String,
    val refreshToken: String,
    val pin: String
)

// Internal request class for validate refresh token API
internal data class ValidateRefreshTokenRequest(
    @JsonProperty("grant_type") val grantType: String = "refresh_token",
    @JsonProperty("appIdHash") val appIdHash: String,
    @JsonProperty("refresh_token") val refreshToken: String,
    @JsonProperty("pin") val pin: String
)
