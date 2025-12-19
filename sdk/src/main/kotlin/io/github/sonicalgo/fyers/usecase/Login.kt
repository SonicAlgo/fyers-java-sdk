package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.TokenData
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConfig
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.exception.FyersApiException
import io.github.sonicalgo.fyers.util.TotpUtil
import java.util.*

// Performs automatic/programmatic login without browser redirection
// Auto-configures access token in SDK config after successful login
internal fun executeLogin(
    apiClient: ApiClient,
    config: FyersConfig,
    params: LoginParams
): TokenData {
    // Step 1: Send OTP
    val requestKey1 = sendOtp(apiClient, config, params.clientId)

    // Step 2: Verify OTP (using TOTP)
    val totp = TotpUtil.generateTotp(params.totpSecret)
    val requestKey2 = verifyOtp(apiClient, requestKey1, totp)

    // Step 3: Verify PIN
    val intermediateToken = verifyPin(apiClient, requestKey2, params.pin)

    // Step 4: Generate auth token
    val authCode = generateToken(apiClient, config, params.clientId, params.redirectUri, intermediateToken)

    // Step 5: Exchange auth code for access token
    val tokenData = executeValidateAuthCode(apiClient, config, ValidateAuthCodeParams(params.appSecret, authCode))

    // Step 6: Auto-configure access token
    config.accessToken = tokenData.accessToken
        ?: throw FyersApiException(
            message = "Received null access token from authentication response",
            httpStatusCode = 0
        )

    return tokenData
}

/**
 * Parameters for automatic login flow.
 *
 * @property clientId The Fyers client ID (e.g., "FY12345")
 * @property totpSecret The Base32 encoded TOTP secret from authenticator setup
 * @property pin The PIN for Fyers account
 * @property appSecret The application secret (from Fyers dashboard)
 * @property redirectUri The callback URL configured in the app
 */
data class LoginParams(
    val clientId: String,
    val totpSecret: String,
    val pin: String,
    val appSecret: String,
    val redirectUri: String
)

// ==================== Internal Helper Functions ====================

// Sends OTP to the registered mobile number
private fun sendOtp(apiClient: ApiClient, config: FyersConfig, clientId: String): String {
    val request = SendOtpRequest(
        fyId = Base64.getEncoder().encodeToString(clientId.toByteArray()),
        appId = config.appId
    )
    val response: SendOtpResponse = apiClient.post(
        endpoint = "/send_login_otp_v2",
        body = request,
        overrideBaseUrl = FyersConstants.BASE_URL_AUTH
    )
    return response.requestKey
        ?: throw FyersApiException("sendOtp: requestKey is null in response", 0)
}

// Verifies the OTP (TOTP generated from authenticator app)
private fun verifyOtp(apiClient: ApiClient, requestKey: String, otp: String): String {
    val request = VerifyOtpRequest(
        requestKey = requestKey,
        otp = otp
    )
    val response: VerifyOtpResponse = apiClient.post(
        endpoint = "/verify_otp",
        body = request,
        overrideBaseUrl = FyersConstants.BASE_URL_AUTH
    )
    return response.requestKey
        ?: throw FyersApiException("verifyOtp: requestKey is null in response", 0)
}

// Verifies the user's 4-digit PIN
private fun verifyPin(apiClient: ApiClient, requestKey: String, pin: String): String {
    val request = VerifyPinRequest(
        requestKey = requestKey,
        identifier = Base64.getEncoder().encodeToString(pin.toByteArray())
    )
    val response: VerifyPinResponse = apiClient.post(
        endpoint = "/verify_pin_v2",
        body = request,
        overrideBaseUrl = FyersConstants.BASE_URL_AUTH
    )
    return response.data?.accessToken
        ?: throw FyersApiException("verifyPin: accessToken is null in response", 0)
}

// Generates authorization code using the intermediate access token
private fun generateToken(
    apiClient: ApiClient,
    config: FyersConfig,
    clientId: String,
    redirectUri: String,
    intermediateToken: String
): String {
    val request = GenerateTokenRequest(
        fyersId = clientId,
        appId = config.appId,
        redirectUri = redirectUri
    )
    val response: GenerateTokenResponse = apiClient.postAllowRedirect(
        endpoint = "/token",
        body = request,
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

// ==================== Internal Request/Response Models ====================

internal data class SendOtpRequest(
    @JsonProperty("fy_id") val fyId: String,
    @JsonProperty("app_id") val appId: String
)

internal data class SendOtpResponse(
    @JsonProperty("request_key") val requestKey: String?
)

internal data class VerifyOtpRequest(
    @JsonProperty("request_key") val requestKey: String,
    @JsonProperty("otp") val otp: String
)

internal data class VerifyOtpResponse(
    @JsonProperty("request_key") val requestKey: String?
)

internal data class VerifyPinRequest(
    @JsonProperty("request_key") val requestKey: String,
    @JsonProperty("identity_type") val identityType: String = "pin",
    @JsonProperty("identifier") val identifier: String
)

internal data class VerifyPinResponse(
    @JsonProperty("s") val status: String?,
    @JsonProperty("code") val code: Int?,
    @JsonProperty("message") val message: String?,
    @JsonProperty("data") val data: VerifyPinData?
)

internal data class VerifyPinData(
    @JsonProperty("access_token") val accessToken: String?,
    @JsonProperty("refresh_token") val refreshToken: String?
)

internal data class GenerateTokenRequest(
    @JsonProperty("fyers_id") val fyersId: String,
    @JsonProperty("app_id") val appId: String,
    @JsonProperty("redirect_uri") val redirectUri: String,
    @JsonProperty("appType") val appType: String = "100",
    @JsonProperty("code_challenge") val codeChallenge: String = "",
    @JsonProperty("state") val state: String = "None",
    @JsonProperty("scope") val scope: String = "",
    @JsonProperty("nonce") val nonce: String = "",
    @JsonProperty("response_type") val responseType: String = "code",
    @JsonProperty("create_cookie") val createCookie: Boolean = true
)

internal data class GenerateTokenResponse(
    @JsonProperty("Url") val url: String?
)
