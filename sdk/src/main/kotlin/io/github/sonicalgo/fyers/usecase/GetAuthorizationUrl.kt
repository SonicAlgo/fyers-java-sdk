package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.config.FyersConfig
import io.github.sonicalgo.fyers.config.FyersConstants
import java.net.URLEncoder

// Constructs the authorization URL for initiating OAuth flow
@JvmSynthetic
internal fun executeGetAuthorizationUrl(
    config: FyersConfig,
    redirectUri: String,
    state: String?,
    responseType: String,
    scope: String
): String {
    val queryParams = buildString {
        append("client_id=${URLEncoder.encode(config.appId, "UTF-8")}")
        append("&redirect_uri=${URLEncoder.encode(redirectUri, "UTF-8")}")
        append("&response_type=$responseType")
        append("&scope=$scope")
        if (state != null) {
            append("&state=${URLEncoder.encode(state, "UTF-8")}")
        }
    }
    return "${FyersConstants.BASE_URL_V3}/generate-authcode?$queryParams"
}
