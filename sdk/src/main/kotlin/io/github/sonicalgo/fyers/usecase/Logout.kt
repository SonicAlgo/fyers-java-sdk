package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.StatusResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Logs out user via API. */
@JvmSynthetic
internal fun executeLogout(apiClient: ApiClient) {
    val response: StatusResponse = apiClient.post(
        endpoint = "/logout",
        body = emptyMap<String, Any>(),
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    response.validateOrThrow()
}
