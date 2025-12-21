package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.DataResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Triggers TPIN generation via API. */
@JvmSynthetic
internal fun executeGenerateTpin(apiClient: ApiClient): String {
    val response: DataResponse<String> = apiClient.get(
        endpoint = "/tpin",
        overrideBaseUrl = FyersConstants.BASE_URL_V2
    )
    return response.dataOrThrow()
}
