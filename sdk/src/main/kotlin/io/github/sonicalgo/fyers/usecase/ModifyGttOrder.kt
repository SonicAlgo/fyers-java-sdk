package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.builder.GenerateBuilder
import io.github.sonicalgo.fyers.common.IdResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.validation.Validators

/** Modifies a GTT order via API. */
@JvmSynthetic
internal fun executeModifyGttOrder(apiClient: ApiClient, params: ModifyGttOrderParams): String {
    Validators.validateGttOrderId(params.id, "id")
    val response: IdResponse = apiClient.patch(
        endpoint = "/gtt/orders/sync",
        body = params,
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.idOrThrow()
}

/**
 * Parameters for modifying an existing GTT order.
 *
 * @property id The GTT order ID to modify
 * @property orderInfo Updated order information containing leg details
 */
@GenerateBuilder
data class ModifyGttOrderParams(
    @JsonProperty("id") val id: String,
    @JsonProperty("orderInfo") val orderInfo: GttOrderInfo
)
