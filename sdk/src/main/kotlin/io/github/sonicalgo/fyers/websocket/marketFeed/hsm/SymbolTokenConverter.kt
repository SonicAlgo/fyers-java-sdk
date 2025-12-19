package io.github.sonicalgo.fyers.websocket.marketFeed.hsm

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants
import java.util.concurrent.ConcurrentHashMap

/**
 * Converts Fyers symbols to HSM tokens.
 *
 * HSM WebSocket requires symbols in a specific format: "PREFIX|SEGMENT|EXCH_TOKEN"
 * This class handles the conversion by calling the Fyers API.
 *
 * Example:
 * - Input: "NSE:SBIN-EQ"
 * - Output: "sf|nse_cm|1594" (for quote feed)
 */
internal class SymbolTokenConverter(private val apiClient: ApiClient) {

    // Cache for converted symbols to avoid repeated API calls
    private val cache = ConcurrentHashMap<String, HsmTokenInfo>()

    // Index symbol name mapping (special handling for index symbols)
    private val indexNameMap = mapOf(
        "NSE:NIFTY50-INDEX" to "Nifty 50",
        "NSE:NIFTYBANK-INDEX" to "Nifty Bank",
        "NSE:NIFTYIT-INDEX" to "Nifty IT",
        "NSE:NIFTYNEXT50-INDEX" to "Nifty Next 50",
        "NSE:FINNIFTY-INDEX" to "Nifty Fin Service",
        "NSE:MIDCPNIFTY-INDEX" to "NIFTY MID SELECT",
        "NSE:INDIAVIX-INDEX" to "India VIX",
        "BSE:SENSEX-INDEX" to "SENSEX",
        "BSE:BANKEX-INDEX" to "BANKEX"
    )

    // Exchange segment code to name mapping
    private val exchangeSegmentMap = mapOf(
        "1010" to "nse_cm",
        "1011" to "nse_fo",
        "1120" to "mcx_fo",
        "1210" to "bse_cm",
        "1012" to "cde_fo",
        "1211" to "bse_fo",
        "1212" to "bcs_fo",
        "1020" to "nse_com"
    )

    /**
     * Converts a list of symbols to HSM tokens.
     *
     * @param symbols List of Fyers symbols (e.g., ["NSE:SBIN-EQ", "NSE:RELIANCE-EQ"])
     * @param subscriptionType Type of subscription (QUOTE or DEPTH). Index symbols are auto-detected.
     * @return Conversion result with valid tokens and any invalid symbols
     */
    fun convertSymbols(
        symbols: List<String>,
        subscriptionType: SubscriptionType
    ): SymbolConversionResult {
        // Check cache first
        val uncachedSymbols = symbols.filter { !cache.containsKey(it) }

        if (uncachedSymbols.isNotEmpty()) {
            // Call API to convert uncached symbols (in chunks of 500)
            uncachedSymbols.chunked(500).forEach { chunk ->
                fetchTokensFromApi(chunk)
            }
        }

        // Build HSM tokens from cached data
        val tokenToSymbol = mutableMapOf<String, String>()
        val invalidSymbols = mutableListOf<String>()
        var hasIndexDepthError = false

        symbols.forEach { symbol ->
            val info = cache[symbol]
            if (info == null) {
                invalidSymbols.add(symbol)
            } else {
                // Determine prefix based on subscription type and symbol type
                val isIndex = symbol.endsWith("-INDEX")

                when {
                    // Depth subscription for index is not allowed
                    subscriptionType == SubscriptionType.DEPTH && isIndex -> {
                        hasIndexDepthError = true
                    }
                    // Index symbols use "if" prefix (depth case already handled above)
                    isIndex -> {
                        val indexName = indexNameMap[symbol] ?: symbol.split(":")[1].removeSuffix("-INDEX")
                        val hsmToken = "${HsmProtocol.PREFIX_INDEX}|${info.segment}|$indexName"
                        tokenToSymbol[hsmToken] = symbol
                    }
                    // Depth subscription (non-index, since index+depth handled above)
                    subscriptionType == SubscriptionType.DEPTH -> {
                        val hsmToken = "${HsmProtocol.PREFIX_DEPTH}|${info.segment}|${info.exchToken}"
                        tokenToSymbol[hsmToken] = symbol
                    }
                    // Quote subscription (default)
                    else -> {
                        val hsmToken = "${HsmProtocol.PREFIX_SCRIP_FEED}|${info.segment}|${info.exchToken}"
                        tokenToSymbol[hsmToken] = symbol
                    }
                }
            }
        }

        return SymbolConversionResult(
            tokenToSymbol = tokenToSymbol,
            invalidSymbols = invalidSymbols,
            hasIndexDepthError = hasIndexDepthError
        )
    }

    /**
     * Fetches token info from Fyers API.
     */
    private fun fetchTokensFromApi(symbols: List<String>) {
        try {
            val request = SymbolTokenRequest(symbols = symbols)
            val response: SymbolTokenResponse = apiClient.post(
                endpoint = FyersConstants.SYMBOL_TOKEN_ENDPOINT,
                body = request,
                overrideBaseUrl = FyersConstants.BASE_URL_DATA
            )

            if (response.s == "ok" && response.validSymbol != null) {
                response.validSymbol.forEach { (symbol, fyToken) ->
                    val segmentCode = fyToken.substring(0, 4)
                    val segment = exchangeSegmentMap[segmentCode] ?: segmentCode
                    val exchToken = fyToken.substring(10)

                    cache[symbol] = HsmTokenInfo(
                        fyToken = fyToken,
                        segment = segment,
                        exchToken = exchToken
                    )
                }
            }
        } catch (e: Exception) {
            // Silently ignore - invalid symbols will be reported by caller
        }
    }

    /**
     * Clears the symbol cache.
     */
    fun clearCache() {
        cache.clear()
    }
}

/**
 * Type of HSM subscription.
 */
internal enum class SubscriptionType {
    /** Quote/scrip feed (LTP, OHLC, volume, bid/ask). Index symbols are auto-detected by -INDEX suffix. */
    QUOTE,
    /** 5-level depth feed (not available for index symbols) */
    DEPTH
}

/**
 * HSM token information for a symbol.
 */
internal data class HsmTokenInfo(
    val fyToken: String,
    val segment: String,
    val exchToken: String
)

/**
 * Result of symbol conversion.
 */
internal data class SymbolConversionResult(
    /** Map of HSM token to original symbol */
    val tokenToSymbol: Map<String, String>,
    /** List of symbols that could not be converted */
    val invalidSymbols: List<String>,
    /** Whether depth was requested for index (not allowed) */
    val hasIndexDepthError: Boolean
)

// Request/Response models for API call

@JsonIgnoreProperties(ignoreUnknown = true)
internal data class SymbolTokenRequest(
    @JsonProperty("symbols") val symbols: List<String>  // API expects array, not comma-separated string
)

@JsonIgnoreProperties(ignoreUnknown = true)
internal data class SymbolTokenResponse(
    @JsonProperty("s") val s: String?,
    @JsonProperty("code") val code: Int?,
    @JsonProperty("message") val message: String?,
    @JsonProperty("validSymbol") val validSymbol: Map<String, String>?,
    @JsonProperty("invalidSymbol") val invalidSymbol: List<String>?
)
