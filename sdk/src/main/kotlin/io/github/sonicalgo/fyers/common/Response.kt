package io.github.sonicalgo.fyers.common

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.exception.FyersApiException
import io.github.sonicalgo.fyers.usecase.MultiOrderMarginData
import io.github.sonicalgo.fyers.usecase.SpanMarginData

// ==================== Response Validation Helper ====================

/**
 * Helper object with validation utilities for response handling.
 * Centralizes common validation logic used by all response wrappers.
 */
internal object ResponseHelper {
    /** Validates response status and throws if error */
    fun validate(status: String, code: Int, message: String) {
        if (status != "ok" || code < 0) {
            throw FyersApiException("$code: $message", null)
        }
    }

    /** Validates response with nullable code/message (for data API responses) */
    fun validateNullable(status: String, code: Int?, message: String?) {
        if (status != "ok") {
            throw FyersApiException("${code ?: 0}: ${message ?: "Unknown error"}", null)
        }
    }

    /** Returns value or throws with field name in error message */
    fun <T> requireField(value: T?, fieldName: String): T {
        return value ?: throw FyersApiException("$fieldName is null in response", null)
    }
}

// ==================== Internal Response Wrappers ====================
// These classes are used internally for JSON deserialization.
// API methods unwrap these and return only the data users need.

/**
 * Internal response wrapper for responses with a generic `data` field.
 */
internal data class DataResponse<T>(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("data") val data: T? = null
) {
    fun dataOrThrow(): T {
        ResponseHelper.validate(status, code, message)
        return ResponseHelper.requireField(data, "data")
    }
}

/**
 * Internal response wrapper for responses with an `id` field (order operations).
 */
internal data class IdResponse(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("id") val id: String? = null
) {
    fun idOrThrow(): String {
        ResponseHelper.validate(status, code, message)
        return ResponseHelper.requireField(id, "id")
    }
}

/**
 * Internal response wrapper for responses with `orderBook` field.
 */
internal data class OrderBookResponse<T>(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("orderBook") val orderBook: List<T>? = null
) {
    fun ordersOrThrow(): List<T> {
        ResponseHelper.validate(status, code, message)
        return orderBook ?: emptyList()
    }
}

/**
 * Internal response wrapper for responses with `tradeBook` field.
 */
internal data class TradeBookResponse<T>(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("tradeBook") val tradeBook: List<T>? = null
) {
    fun tradesOrThrow(): List<T> {
        ResponseHelper.validate(status, code, message)
        return tradeBook ?: emptyList()
    }
}

/**
 * Internal response wrapper for responses with `holdings` and `overall` fields.
 */
internal data class HoldingsWrapperResponse<T, O>(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("holdings") val holdings: List<T>? = null,
    @JsonProperty("overall") val overall: O? = null
) {
    fun validateOrThrow() = ResponseHelper.validate(status, code, message)
}

/**
 * Internal response wrapper for responses with `netPositions` and `overall` fields.
 */
internal data class PositionsWrapperResponse<T, O>(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("netPositions") val netPositions: List<T>? = null,
    @JsonProperty("overall") val overall: O? = null
) {
    fun validateOrThrow() = ResponseHelper.validate(status, code, message)
}

/**
 * Internal response wrapper for responses with `candles` field (history data).
 * Note: Uses nullable code/message as data API responses may not include them.
 */
internal data class CandlesResponse(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int? = null,
    @JsonProperty("message") val message: String? = null,
    @JsonProperty("candles") val candles: List<List<Double>>? = null
) {
    fun candlesOrThrow(): List<List<Double>> {
        ResponseHelper.validateNullable(status, code, message)
        return candles ?: emptyList()
    }
}

/**
 * Internal response wrapper for responses with `d` field (quotes data).
 * Note: Uses nullable code/message as data API responses may not include them.
 */
internal data class QuotesWrapperResponse<T>(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int? = null,
    @JsonProperty("message") val message: String? = null,
    @JsonProperty("d") val data: List<T>? = null
) {
    fun quotesOrThrow(): List<T> {
        ResponseHelper.validateNullable(status, code, message)
        return data ?: emptyList()
    }
}

/**
 * Internal response wrapper for market depth responses with `d` field.
 * Note: Uses nullable code/message as data API responses may not include them.
 */
internal data class DepthWrapperResponse<T>(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int? = null,
    @JsonProperty("message") val message: String? = null,
    @JsonProperty("d") val data: Map<String, T>? = null
) {
    fun depthOrThrow(): Map<String, T> {
        ResponseHelper.validateNullable(status, code, message)
        return data ?: emptyMap()
    }
}

/**
 * Internal response wrapper for market status responses.
 */
internal data class MarketStatusWrapperResponse<T>(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("marketStatus") val marketStatus: List<T>? = null
) {
    fun statusListOrThrow(): List<T> {
        ResponseHelper.validate(status, code, message)
        return marketStatus ?: emptyList()
    }
}

/**
 * Internal response wrapper for fund limit responses.
 */
internal data class FundLimitResponse<T>(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("fund_limit") val fundLimit: List<T>? = null
) {
    fun fundLimitOrThrow(): List<T> {
        ResponseHelper.validate(status, code, message)
        return fundLimit ?: emptyList()
    }
}

/**
 * Internal response wrapper for simple status responses (no data).
 */
internal data class StatusResponse(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String
) {
    fun validateOrThrow() = ResponseHelper.validate(status, code, message)
}

/**
 * Internal response wrapper for responses with `positionDetails` field.
 */
internal data class PositionDetailsResponse(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("positionDetails") val positionDetails: Int? = null
) {
    fun validateOrThrow() = ResponseHelper.validate(status, code, message)
}

/**
 * Internal response wrapper for multi-order responses.
 */
internal data class MultiOrderWrapperResponse<T>(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("data") val data: List<T>? = null
) {
    fun resultsOrThrow(): List<T> {
        ResponseHelper.validate(status, code, message)
        return data ?: emptyList()
    }
}

/**
 * Internal response wrapper for multi-order margin responses.
 */
internal data class MultiOrderMarginWrapperResponse(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("data") val data: MultiOrderMarginResponseData? = null
) {
    fun dataOrThrow(): MultiOrderMarginData {
        ResponseHelper.validate(status, code, message)
        val responseData = ResponseHelper.requireField(data, "data")
        return MultiOrderMarginData(
            availableMargin = responseData.availableMargin,
            totalMargin = responseData.totalMargin,
            newOrderMargin = responseData.newOrderMargin
        )
    }
}

/**
 * Internal data class for multi-order margin response data.
 *
 * @property availableMargin Available margin in the account
 * @property totalMargin Total margin including blocked and available
 * @property newOrderMargin Margin required for the new orders
 */
internal data class MultiOrderMarginResponseData(
    @JsonProperty("margin_avail") val availableMargin: Double?,
    @JsonProperty("margin_total") val totalMargin: Double?,
    @JsonProperty("margin_new_order") val newOrderMargin: Double?
)

/**
 * Internal response wrapper for SPAN margin responses.
 */
internal data class SpanMarginWrapperResponse(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("data") val data: SpanMarginData? = null
) {
    fun dataOrThrow(): SpanMarginData {
        ResponseHelper.validate(status, code, message)
        return ResponseHelper.requireField(data, "data")
    }
}

/**
 * Internal response wrapper for TPIN generation responses.
 */
internal data class TpinGenerationWrapperResponse(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("data") val data: String? = null
) {
    fun dataOrThrow(): String {
        ResponseHelper.validate(status, code, message)
        return ResponseHelper.requireField(data, "data")
    }
}

/**
 * Internal response wrapper for validate auth code responses.
 */
internal data class ValidateAuthCodeWrapperResponse(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("access_token") val accessToken: String? = null,
    @JsonProperty("refresh_token") val refreshToken: String? = null
) {
    fun tokenDataOrThrow(): TokenData {
        ResponseHelper.validate(status, code, message)
        return TokenData(
            accessToken = ResponseHelper.requireField(accessToken, "access_token"),
            refreshToken = refreshToken
        )
    }
}

/**
 * Internal response wrapper for validate refresh token responses.
 */
internal data class ValidateRefreshTokenWrapperResponse(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("access_token") val accessToken: String? = null
) {
    fun accessTokenOrThrow(): String {
        ResponseHelper.validate(status, code, message)
        return ResponseHelper.requireField(accessToken, "access_token")
    }
}

/**
 * Internal response wrapper for eDIS details list responses.
 */
internal data class EdisDetailsListWrapperResponse<T>(
    @JsonProperty("s") val status: String,
    @JsonProperty("code") val code: Int,
    @JsonProperty("message") val message: String,
    @JsonProperty("data") val data: List<T>? = null
) {
    fun dataOrThrow(): List<T> {
        ResponseHelper.validate(status, code, message)
        return data ?: emptyList()
    }
}

/**
 * Error model for Fyers API errors.
 *
 * @property status Status of the response - typically "error"
 * @property code Error code identifying the specific error
 * @property message Human-readable error message
 */
data class FyersError(
    @JsonProperty("s")
    val status: String? = null,

    @JsonProperty("code")
    val code: Int? = null,

    @JsonProperty("message")
    val message: String? = null
)
