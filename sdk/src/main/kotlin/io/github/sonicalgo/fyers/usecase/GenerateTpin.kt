package io.github.sonicalgo.fyers.usecase

import io.github.sonicalgo.fyers.common.TpinGenerationWrapperResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Triggers TPIN generation via API. */
internal fun executeGenerateTpin(apiClient: ApiClient): String {
    val response: TpinGenerationWrapperResponse = apiClient.get(
        endpoint = "/tpin",
        overrideBaseUrl = FyersConstants.BASE_URL_V2
    )
    return response.dataOrThrow()
}
