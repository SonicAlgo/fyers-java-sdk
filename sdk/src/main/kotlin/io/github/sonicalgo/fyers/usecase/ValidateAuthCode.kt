package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.TokenData
import io.github.sonicalgo.fyers.common.ValidateAuthCodeWrapperResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConfig
import io.github.sonicalgo.fyers.config.FyersConstants
import java.security.MessageDigest

// Exchanges an authorization code for access token
internal fun executeValidateAuthCode(
    apiClient: ApiClient,
    config: FyersConfig,
    params: ValidateAuthCodeParams
): TokenData {
    val appIdHash = computeAppIdHash(config.appId, params.appSecret)
    val response: ValidateAuthCodeWrapperResponse = apiClient.post(
        endpoint = "/validate-authcode",
        body = ValidateAuthCodeRequest(
            appIdHash = appIdHash,
            code = params.code
        ),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.tokenDataOrThrow()
}

/**
 * Parameters for validating authorization code.
 *
 * @property appSecret The application secret (from Fyers dashboard)
 * @property code The authorization code received from the callback
 */
data class ValidateAuthCodeParams(
    val appSecret: String,
    val code: String
)

// Internal request class for validate auth code API
internal data class ValidateAuthCodeRequest(
    @JsonProperty("grant_type") val grantType: String = "authorization_code",
    @JsonProperty("appIdHash") val appIdHash: String,
    @JsonProperty("code") val code: String
)

/**
 * Computes the SHA-256 hash of the app credentials for authentication.
 *
 * The hash is computed from: `appId-100:appSecret` where 100 is the web app type.
 * The result is returned as a lowercase hexadecimal string (64 characters).
 *
 * @param appId The application ID from Fyers dashboard
 * @param appSecret The application secret from Fyers dashboard
 * @return 64-character lowercase hex string representing the SHA-256 hash
 */
internal fun computeAppIdHash(appId: String, appSecret: String): String {
    val input = "$appId-${FyersConstants.APP_TYPE_WEB}:$appSecret"
    val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}
