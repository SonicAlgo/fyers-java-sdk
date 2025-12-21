package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.TokenData
import io.github.sonicalgo.fyers.common.VerifyPinWrapperResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConfig
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.exception.FyersApiException
import io.github.sonicalgo.fyers.util.TotpUtil
import java.util.*

// Performs automatic/programmatic login without browser redirection
// Auto-configures access token in SDK config after successful login
@JvmSynthetic
internal fun executeLogin(
    apiClient: ApiClient,
    config: FyersConfig,
    clientId: String,
    totpSecret: String,
    pin: String,
    appSecret: String,
    redirectUri: String
): TokenData {
    // Step 1: Send OTP
    val requestKey1 = sendOtp(apiClient, config, clientId)

    // Step 2: Verify OTP (using TOTP)
    val totp = TotpUtil.generateTotp(totpSecret)
    val requestKey2 = verifyOtp(apiClient, requestKey1, totp)

    // Step 3: Verify PIN
    val intermediateToken = verifyPin(apiClient, requestKey2, pin)

    // Step 4: Generate auth token
    val authCode = generateToken(apiClient, config, clientId, redirectUri, intermediateToken)

    // Step 5: Exchange auth code for access token
    val tokenData = executeValidateAuthCode(apiClient, config, appSecret, authCode)

    // Step 6: Auto-configure access token
    config.accessToken = tokenData.accessToken
        ?: throw FyersApiException(
            message = "Received null access token from authentication response",
            httpStatusCode = 0
        )

    return tokenData
}

// ==================== Internal Helper Functions ====================

// Sends OTP to the registered mobile number
private fun sendOtp(apiClient: ApiClient, config: FyersConfig, clientId: String): String {
    val response: SendOtpResponse = apiClient.post(
        endpoint = "/send_login_otp_v2",
        body = mapOf(
            "fy_id" to Base64.getEncoder().encodeToString(clientId.toByteArray()),
            "app_id" to config.appId
        ),
        overrideBaseUrl = FyersConstants.BASE_URL_AUTH
    )
    return response.requestKey
        ?: throw FyersApiException("sendOtp: requestKey is null in response", 0)
}

// Verifies the OTP (TOTP generated from authenticator app)
private fun verifyOtp(apiClient: ApiClient, requestKey: String, otp: String): String {
    val response: VerifyOtpResponse = apiClient.post(
        endpoint = "/verify_otp",
        body = mapOf(
            "request_key" to requestKey,
            "otp" to otp
        ),
        overrideBaseUrl = FyersConstants.BASE_URL_AUTH
    )
    return response.requestKey
        ?: throw FyersApiException("verifyOtp: requestKey is null in response", 0)
}

// Verifies the user's 4-digit PIN
private fun verifyPin(apiClient: ApiClient, requestKey: String, pin: String): String {
    val response: VerifyPinWrapperResponse = apiClient.post(
        endpoint = "/verify_pin_v2",
        body = mapOf(
            "request_key" to requestKey,
            "identity_type" to "pin",
            "identifier" to Base64.getEncoder().encodeToString(pin.toByteArray())
        ),
        overrideBaseUrl = FyersConstants.BASE_URL_AUTH
    )
    return response.accessTokenOrThrow()
}

// Generates authorization code using the intermediate access token
private fun generateToken(
    apiClient: ApiClient,
    config: FyersConfig,
    clientId: String,
    redirectUri: String,
    intermediateToken: String
): String {
    val response: GenerateTokenResponse = apiClient.postAllowRedirect(
        endpoint = "/token",
        body = mapOf(
            "fyers_id" to clientId,
            "app_id" to config.appId,
            "redirect_uri" to redirectUri,
            "appType" to "100",
            "code_challenge" to "",
            "state" to "None",
            "scope" to "",
            "nonce" to "",
            "response_type" to "code",
            "create_cookie" to true
        ),
        overrideBaseUrl = FyersConstants.BASE_URL_V3,
        authOverride = "Bearer $intermediateToken"
    )
    val url = response.url
        ?: throw FyersApiException("generateToken: url is null in response", 0)
    return extractAuthCodeFromUrl(url)
}

// Extracts the auth_code parameter from the redirect URL
private fun extractAuthCodeFromUrl(url: String): String {
    val regex = Regex("[?&]auth_code=([^&]+)")
    val match = regex.find(url)
        ?: throw FyersApiException(
            message = "auth_code not found in response URL: $url",
            httpStatusCode = 0
        )
    return match.groupValues[1]
}

// ==================== Internal Response Models ====================

internal data class SendOtpResponse(
    @JsonProperty("request_key") val requestKey: String?
)

internal data class VerifyOtpResponse(
    @JsonProperty("request_key") val requestKey: String?
)

internal data class GenerateTokenResponse(
    @JsonProperty("Url") val url: String?
)
