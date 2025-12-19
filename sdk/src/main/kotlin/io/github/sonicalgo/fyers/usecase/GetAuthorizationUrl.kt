package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.config.FyersConfig
import io.github.sonicalgo.fyers.config.FyersConstants
import java.net.URLEncoder

// Constructs the authorization URL for initiating OAuth flow
internal fun executeGetAuthorizationUrl(config: FyersConfig, params: GetAuthUrlParams): String {
    val queryParams = buildString {
        append("client_id=${URLEncoder.encode(config.appId, "UTF-8")}")
        append("&redirect_uri=${URLEncoder.encode(params.redirectUri, "UTF-8")}")
        append("&response_type=${params.responseType}")
        append("&scope=${params.scope}")
        if (params.state != null) {
            append("&state=${URLEncoder.encode(params.state, "UTF-8")}")
        }
    }
    return "${FyersConstants.BASE_URL_V3}/generate-authcode?$queryParams"
}

/**
 * Parameters for generating authorization URL.
 *
 * @property redirectUri The callback URL where user will be redirected after authorization
 * @property state Optional state parameter for CSRF protection
 * @property responseType Response type, defaults to "code"
 * @property scope OAuth scope, defaults to "openid"
 */
data class GetAuthUrlParams(
    val redirectUri: String,
    val state: String? = null,
    val responseType: String = "code",
    val scope: String = "openid"
)
