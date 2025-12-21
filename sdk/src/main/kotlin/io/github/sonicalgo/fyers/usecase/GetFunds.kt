package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.common.FundLimitResponse
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Fetches fund information from API. */
@JvmSynthetic
internal fun executeGetFunds(apiClient: ApiClient): List<FundItem> {
    val response: FundLimitResponse<FundItem> = apiClient.get(
        endpoint = "/funds",
        overrideBaseUrl = FyersConstants.BASE_URL_V3
    )
    return response.fundLimitOrThrow()
}

/**
 * Individual fund item representing a specific fund category.
 *
 * Fund IDs and their meanings:
 * - 1 = Total Balance
 * - 2 = Utilized Amount
 * - 3 = Clear Balance
 * - 4 = Realized Profit and Loss
 * - 5 = Collaterals
 * - 6 = Fund Transfer
 * - 7 = Receivables
 * - 8 = Adhoc Limit
 * - 9 = Limit at start of the day
 * - 10 = Available Balance
 *
 * @property id Unique identity for particular fund category
 * @property title Each title represents a heading of the ledger
 * @property equityAmount The amount in the capital/equity ledger for the above-mentioned title
 * @property commodityAmount The amount in the commodity ledger for the above-mentioned title
 */
data class FundItem(
    @JsonProperty("id")
    val id: Int?,

    @JsonProperty("title")
    val title: String?,

    @JsonProperty("equityAmount")
    val equityAmount: Double?,

    @JsonProperty("commodityAmount")
    val commodityAmount: Double?
) {
    companion object {
        /** Total Balance (id=1) */
        @JvmStatic
        fun totalBalance(funds: List<FundItem>): Double =
            funds.find { it.id == 1 }?.equityAmount ?: 0.0

        /** Utilized Amount (id=2) */
        @JvmStatic
        fun utilizedAmount(funds: List<FundItem>): Double =
            funds.find { it.id == 2 }?.equityAmount ?: 0.0

        /** Clear Balance (id=3) */
        @JvmStatic
        fun clearBalance(funds: List<FundItem>): Double =
            funds.find { it.id == 3 }?.equityAmount ?: 0.0

        /** Realized Profit and Loss (id=4) */
        @JvmStatic
        fun realizedPnl(funds: List<FundItem>): Double =
            funds.find { it.id == 4 }?.equityAmount ?: 0.0

        /** Collaterals (id=5) */
        @JvmStatic
        fun collaterals(funds: List<FundItem>): Double =
            funds.find { it.id == 5 }?.equityAmount ?: 0.0

        /** Fund Transfer (id=6) */
        @JvmStatic
        fun fundTransfer(funds: List<FundItem>): Double =
            funds.find { it.id == 6 }?.equityAmount ?: 0.0

        /** Receivables (id=7) */
        @JvmStatic
        fun receivables(funds: List<FundItem>): Double =
            funds.find { it.id == 7 }?.equityAmount ?: 0.0

        /** Adhoc Limit (id=8) */
        @JvmStatic
        fun adhocLimit(funds: List<FundItem>): Double =
            funds.find { it.id == 8 }?.equityAmount ?: 0.0

        /** Limit at start of the day (id=9) */
        @JvmStatic
        fun startOfDayLimit(funds: List<FundItem>): Double =
            funds.find { it.id == 9 }?.equityAmount ?: 0.0

        /** Available Balance (id=10) */
        @JvmStatic
        fun availableBalance(funds: List<FundItem>): Double =
            funds.find { it.id == 10 }?.equityAmount ?: 0.0
    }
}

// ==================== Kotlin Extension Functions ====================
// Concise syntax for extracting fund values. See FundItem companion object for Java usage.

/** Total Balance (id=1) - convenience extension for Kotlin. @see FundItem.totalBalance */
fun List<FundItem>.totalBalance() = FundItem.totalBalance(this)

/** Utilized Amount (id=2) - convenience extension for Kotlin. @see FundItem.utilizedAmount */
fun List<FundItem>.utilizedAmount() = FundItem.utilizedAmount(this)

/** Clear Balance (id=3) - convenience extension for Kotlin. @see FundItem.clearBalance */
fun List<FundItem>.clearBalance() = FundItem.clearBalance(this)

/** Realized Profit and Loss (id=4) - convenience extension for Kotlin. @see FundItem.realizedPnl */
fun List<FundItem>.realizedPnl() = FundItem.realizedPnl(this)

/** Collaterals (id=5) - convenience extension for Kotlin. @see FundItem.collaterals */
fun List<FundItem>.collaterals() = FundItem.collaterals(this)

/** Fund Transfer (id=6) - convenience extension for Kotlin. @see FundItem.fundTransfer */
fun List<FundItem>.fundTransfer() = FundItem.fundTransfer(this)

/** Receivables (id=7) - convenience extension for Kotlin. @see FundItem.receivables */
fun List<FundItem>.receivables() = FundItem.receivables(this)

/** Adhoc Limit (id=8) - convenience extension for Kotlin. @see FundItem.adhocLimit */
fun List<FundItem>.adhocLimit() = FundItem.adhocLimit(this)

/** Limit at start of the day (id=9) - convenience extension for Kotlin. @see FundItem.startOfDayLimit */
fun List<FundItem>.startOfDayLimit() = FundItem.startOfDayLimit(this)

/** Available Balance (id=10) - convenience extension for Kotlin. @see FundItem.availableBalance */
fun List<FundItem>.availableBalance() = FundItem.availableBalance(this)
