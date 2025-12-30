package io.github.sonicalgo.fyers.usecase

import com.fasterxml.jackson.annotation.JsonProperty
import io.github.sonicalgo.fyers.config.ApiClient
import io.github.sonicalgo.fyers.config.FyersConstants

/** Fetches symbol master data from public URL. */
@JvmSynthetic
internal fun executeGetSymbolMaster(apiClient: ApiClient, segment: SymbolMasterSegment): Map<String, SymbolMasterItem> {
    val url = "${FyersConstants.SYMBOL_MASTER_BASE_URL}/${segment.fileName}"
    return apiClient.downloadJson(url)
}

/**
 * Exchange and segment combinations for symbol master files.
 *
 * @property fileName The file name for the symbol master JSON file
 */
enum class SymbolMasterSegment(val fileName: String) {
    /** NSE Capital Market (Equity) */
    NSE_CM("NSE_CM_sym_master.json"),
    /** NSE Futures & Options */
    NSE_FO("NSE_FO_sym_master.json"),
    /** NSE Currency Derivatives */
    NSE_CD("NSE_CD_sym_master.json"),
    /** NSE Commodity */
    NSE_COM("NSE_COM_sym_master.json"),
    /** BSE Capital Market (Equity) */
    BSE_CM("BSE_CM_sym_master.json"),
    /** BSE Futures & Options */
    BSE_FO("BSE_FO_sym_master.json"),
    /** MCX Commodity */
    MCX_COM("MCX_COM_sym_master.json")
}

/**
 * Symbol master data containing complete instrument information.
 *
 * @property fyToken Unique Fyers token identifier for the symbol
 * @property isin ISIN (International Securities Identification Number)
 * @property exSymbol Exchange symbol code
 * @property symDetails Symbol details/description
 * @property symTicker Symbol ticker in FYERS format (e.g., "NSE:SBIN-EQ")
 * @property exchange Exchange code (10=NSE, 11=MCX, 12=BSE)
 * @property segment Segment code (10=Equity, 11=FNO, 12=Currency, 20=Commodity)
 * @property onlyName Short name of the symbol
 * @property exToken Exchange token number
 * @property exSeries Exchange series (e.g., "EQ", "FUT")
 * @property optType Option type (CE=Call, PE=Put, null for non-options)
 * @property underlyingSymbol Underlying symbol (for derivatives)
 * @property underlyingFyToken Fyers token of the underlying
 * @property exInstType Exchange instrument type code
 * @property minLotSize Minimum lot size for trading
 * @property tickSize Minimum price movement
 * @property tradingSession Trading session identifier
 * @property lastUpdate Last update timestamp
 * @property expiryDate Expiry date for derivatives (null for equity)
 * @property strikePrice Strike price for options (null for non-options)
 * @property qtyFreeze Quantity freeze limit
 * @property tradeStatus Trading status (1=active)
 * @property currencyCode Trading currency code
 * @property upperPrice Upper circuit limit
 * @property lowerPrice Lower circuit limit
 * @property faceValue Face value of the security
 * @property qtyMultiplier Quantity multiplier for P&L calculation
 * @property previousClose Previous day's closing price
 * @property previousOi Previous day's open interest
 * @property surveillanceValue ASM/GSM surveillance status
 * @property exchangeName Full exchange name
 * @property symbolDesc Full symbol description
 * @property originalExpdate Original expiry date string
 * @property isMtfTradable Whether MTF trading is allowed (1=yes)
 * @property mtfMargin MTF margin percentage
 * @property stream Stream group for multi-leg orders
 */
data class SymbolMasterItem(
    @JsonProperty("fyToken") val fyToken: String?,
    @JsonProperty("isin") val isin: String?,
    @JsonProperty("exSymbol") val exSymbol: String?,
    @JsonProperty("symDetails") val symDetails: String?,
    @JsonProperty("symTicker") val symTicker: String?,
    @JsonProperty("exchange") val exchange: Int?,
    @JsonProperty("segment") val segment: Int?,
    @JsonProperty("onlyName") val onlyName: String?,
    @JsonProperty("exToken") val exToken: Int?,
    @JsonProperty("exSeries") val exSeries: String?,
    @JsonProperty("optType") val optType: String?,
    @JsonProperty("underSym") val underlyingSymbol: String?,
    @JsonProperty("underFyTok") val underlyingFyToken: String?,
    @JsonProperty("exInstType") val exInstType: Int?,
    @JsonProperty("minLotSize") val minLotSize: Int?,
    @JsonProperty("tickSize") val tickSize: Double?,
    @JsonProperty("tradingSession") val tradingSession: String?,
    @JsonProperty("lastUpdate") val lastUpdate: String?,
    @JsonProperty("expiryDate") val expiryDate: String?,
    @JsonProperty("strikePrice") val strikePrice: Double?,
    @JsonProperty("qtyFreeze") val qtyFreeze: String?,
    @JsonProperty("tradeStatus") val tradeStatus: Int?,
    @JsonProperty("currencyCode") val currencyCode: String?,
    @JsonProperty("upperPrice") val upperPrice: Double?,
    @JsonProperty("lowerPrice") val lowerPrice: Double?,
    @JsonProperty("faceValue") val faceValue: Double?,
    @JsonProperty("qtyMultiplier") val qtyMultiplier: Double?,
    @JsonProperty("previousClose") val previousClose: Double?,
    @JsonProperty("previousOi") val previousOi: Double?,
    @JsonProperty("asmGsmVal") val surveillanceValue: String?,
    @JsonProperty("exchangeName") val exchangeName: String?,
    @JsonProperty("symbolDesc") val symbolDesc: String?,
    @JsonProperty("originalExpdate") val originalExpdate: String?,
    @JsonProperty("is_mtf_tradable") val isMtfTradable: Int?,
    @JsonProperty("mtf_margin") val mtfMargin: Double?,
    @JsonProperty("stream") val stream: String?
)
