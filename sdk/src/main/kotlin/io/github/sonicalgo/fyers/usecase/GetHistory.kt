package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonValue
import io.github.sonicalgo.builder.GenerateBuilder
import io.github.sonicalgo.core.util.toQueryParams
import io.github.sonicalgo.fyers.common.CandlesResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import io.github.sonicalgo.fyers.util.Symbol

/** Fetches historical candle data from API. */
@JvmSynthetic
internal fun executeGetHistory(apiClient: ApiClient, params: HistoryParams): List<Candle> {
    val response: CandlesResponse = apiClient.get(
        endpoint = "/history",
        queryParams = toQueryParams(params),
        overrideBaseUrl = FyersConstants.BASE_URL_DATA
    )
    return response.candlesOrThrow().map { raw ->
        Candle(
            timestamp = raw.getOrNull(0)?.toLong() ?: 0L,
            open = raw.getOrNull(1) ?: 0.0,
            high = raw.getOrNull(2) ?: 0.0,
            low = raw.getOrNull(3) ?: 0.0,
            close = raw.getOrNull(4) ?: 0.0,
            volume = raw.getOrNull(5)?.toLong() ?: 0L,
            openInterest = raw.getOrNull(6)?.toLong()
        )
    }
}

/**
 * Historical candle data with OHLCV values.
 *
 * @property timestamp Candle timestamp in epoch seconds
 * @property open Opening price
 * @property high Highest price during the candle period
 * @property low Lowest price during the candle period
 * @property close Closing price
 * @property volume Total traded volume during the candle period
 * @property openInterest Open interest (only available when oiFlag=INCLUDE, F&O only)
 */
data class Candle(
    val timestamp: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Long,
    val openInterest: Long? = null
)

/**
 * Request parameters for fetching historical candle data.
 *
 * @property symbol Symbol in FYERS format (e.g., "NSE:SBIN-EQ"). Use [Symbol] utility to build symbols.
 * @property resolution Candle resolution: SECONDS_5, MINUTE_1, DAY, etc.
 * @property dateFormat Date format: EPOCH or FORMATTED (yyyy-mm-dd)
 * @property rangeFrom Start of date range
 * @property rangeTo End of date range
 * @property contFlag Continuous data flag (default: CURRENT_CONTRACT)
 * @property oiFlag Open Interest flag for F&O (default: EXCLUDE)
 */
@GenerateBuilder
data class HistoryParams(
    @JsonProperty("symbol")
    val symbol: String,

    @JsonProperty("resolution")
    val resolution: Resolution,

    @JsonProperty("date_format")
    val dateFormat: DateFormat,

    @JsonProperty("range_from")
    val rangeFrom: String,

    @JsonProperty("range_to")
    val rangeTo: String,

    @JsonProperty("cont_flag")
    val contFlag: ContinuousFlag = ContinuousFlag.CURRENT_CONTRACT,

    @JsonProperty("oi_flag")
    val oiFlag: OpenInterestFlag = OpenInterestFlag.EXCLUDE
)

/** Resolution for historical data */
enum class Resolution(@JsonValue val value: String) {
    SECONDS_5("5S"), SECONDS_10("10S"), SECONDS_15("15S"), SECONDS_30("30S"), SECONDS_45("45S"),
    MINUTE_1("1"), MINUTE_2("2"), MINUTE_3("3"), MINUTE_5("5"), MINUTE_10("10"),
    MINUTE_15("15"), MINUTE_20("20"), MINUTE_30("30"), MINUTE_60("60"),
    MINUTE_120("120"), MINUTE_180("180"), MINUTE_240("240"),
    DAY("D"), DAY_1("1D");

    companion object {
        @JvmStatic
        fun fromValue(value: String): Resolution? = entries.find { it.value == value }
    }
}

/** Date format for historical data */
enum class DateFormat(@JsonValue val value: Int) {
    @JsonProperty("0") EPOCH(0),
    @JsonProperty("1") FORMATTED(1);

    companion object {
        @JvmStatic
        fun fromValue(value: Int): DateFormat? = entries.find { it.value == value }
    }
}

/** Continuous data flag for derivatives */
enum class ContinuousFlag(@JsonValue val value: Int) {
    @JsonProperty("0") CURRENT_CONTRACT(0),
    @JsonProperty("1") CONTINUOUS(1);

    companion object {
        @JvmStatic
        fun fromValue(value: Int): ContinuousFlag? = entries.find { it.value == value }
    }
}

/** Open Interest flag */
enum class OpenInterestFlag(@JsonValue val value: Int) {
    @JsonProperty("0") EXCLUDE(0),
    @JsonProperty("1") INCLUDE(1);

    companion object {
        @JvmStatic
        fun fromValue(value: Int): OpenInterestFlag? = entries.find { it.value == value }
    }
}
