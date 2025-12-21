package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.ValidateRefreshTokenWrapperResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConfig
import io.github.sonicalgo.fyers.config.FyersConstants

// Refreshes access token using refresh token
@JvmSynthetic
internal fun executeValidateRefreshToken(
    apiClient: ApiClient,
    config: FyersConfig,
    appSecret: String,
    refreshToken: String,
    pin: String
): String {
    val appIdHash = computeAppIdHash(config.appId, appSecret)
    val response: ValidateRefreshTokenWrapperResponse = apiClient.post(
        endpoint = "/validate-refresh-token",
        body = mapOf(
            "grant_type" to "refresh_token",
            "appIdHash" to appIdHash,
            "refresh_token" to refreshToken,
            "pin" to pin
        ),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.accessTokenOrThrow()
}
