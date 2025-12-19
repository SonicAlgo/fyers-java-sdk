package io.github.sonicalgo.fyers.util

import io.github.sonicalgo.fyers.common.Exchange

/**
 * Symbol builder utilities for constructing Fyers trading symbols.
 *
 * Both Kotlin and Java use the same API:
 *
 * ```
 * Symbol.equity(NSE, "SBIN")            // "NSE:SBIN-EQ"
 * Symbol.index(NSE, "NIFTY50")          // "NSE:NIFTY50-INDEX"
 * Symbol.future(NSE, "NIFTY24JUNFUT")   // "NSE:NIFTY24JUNFUT"
 * Symbol.option(NSE, "NIFTY2461322500PE")  // "NSE:NIFTY2461322500PE"
 * ```
 *
 * Kotlin also supports extension functions: `NSE.equity("SBIN")`
 */
object Symbol {

    /**
     * Builds an equity symbol.
     *
     * Prepends exchange prefix and appends "-EQ" suffix.
     *
     * @param exchange The exchange (NSE, BSE, MCX)
     * @param symbol Stock symbol (e.g., "SBIN", "RELIANCE")
     * @return Formatted equity symbol string
     * @throws IllegalArgumentException if symbol is blank
     */
    @JvmStatic
    fun equity(exchange: Exchange, symbol: String): String {
        require(symbol.isNotBlank()) { "Symbol cannot be blank" }
        return "${exchange.name}:${symbol.uppercase()}-EQ"
    }

    /**
     * Builds an index symbol.
     *
     * Prepends exchange prefix and appends "-INDEX" suffix.
     *
     * @param exchange The exchange (NSE, BSE)
     * @param symbol Index symbol (e.g., "NIFTY50", "BANKNIFTY")
     * @return Formatted index symbol string
     * @throws IllegalArgumentException if symbol is blank
     */
    @JvmStatic
    fun index(exchange: Exchange, symbol: String): String {
        require(symbol.isNotBlank()) { "Symbol cannot be blank" }
        return "${exchange.name}:${symbol.uppercase()}-INDEX"
    }

    /**
     * Builds a futures symbol.
     *
     * Prepends exchange prefix. No suffix added - user provides complete futures symbol.
     *
     * @param exchange The exchange (NSE, BSE, MCX)
     * @param symbol Complete futures symbol (e.g., "NIFTY24JUNFUT")
     * @return Formatted futures symbol string
     * @throws IllegalArgumentException if symbol is blank
     */
    @JvmStatic
    fun future(exchange: Exchange, symbol: String): String {
        require(symbol.isNotBlank()) { "Symbol cannot be blank" }
        return "${exchange.name}:${symbol.uppercase()}"
    }

    /**
     * Builds an options symbol.
     *
     * Prepends exchange prefix. No suffix added - user provides complete options symbol.
     *
     * @param exchange The exchange (NSE, BSE)
     * @param symbol Complete options symbol (e.g., "NIFTY2461322500PE")
     * @return Formatted options symbol string
     * @throws IllegalArgumentException if symbol is blank
     */
    @JvmStatic
    fun option(exchange: Exchange, symbol: String): String {
        require(symbol.isNotBlank()) { "Symbol cannot be blank" }
        return "${exchange.name}:${symbol.uppercase()}"
    }
}

// ==================== Kotlin Extension Functions ====================

/**
 * Builds an equity symbol.
 *
 * Example:
 * ```kotlin
 * Symbol.equity(NSE, "SBIN")  // "NSE:SBIN-EQ"
 * NSE.equity("SBIN")          // Kotlin shorthand
 * ```
 */
fun Exchange.equity(symbol: String): String = Symbol.equity(this, symbol)

/**
 * Builds an index symbol.
 *
 * Example:
 * ```kotlin
 * Symbol.index(NSE, "NIFTY50")  // "NSE:NIFTY50-INDEX"
 * NSE.index("NIFTY50")          // Kotlin shorthand
 * ```
 */
fun Exchange.index(symbol: String): String = Symbol.index(this, symbol)

/**
 * Builds a futures symbol.
 *
 * Example:
 * ```kotlin
 * Symbol.future(NSE, "NIFTY24JUNFUT")  // "NSE:NIFTY24JUNFUT"
 * NSE.future("NIFTY24JUNFUT")          // Kotlin shorthand
 * ```
 */
fun Exchange.future(symbol: String): String = Symbol.future(this, symbol)

/**
 * Builds an options symbol.
 *
 * Example:
 * ```kotlin
 * Symbol.option(NSE, "NIFTY2461322500PE")  // "NSE:NIFTY2461322500PE"
 * NSE.option("NIFTY2461322500PE")          // Kotlin shorthand
 * ```
 */
fun Exchange.option(symbol: String): String = Symbol.option(this, symbol)
