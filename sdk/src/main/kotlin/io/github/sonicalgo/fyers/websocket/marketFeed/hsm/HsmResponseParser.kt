package io.github.sonicalgo.fyers.websocket.marketFeed.hsm

import io.github.sonicalgo.fyers.websocket.marketFeed.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow
import kotlin.math.round

/**
 * Parses HSM binary responses into domain objects.
 *
 * Based on Fyers Python SDK's data_ws.py __datafeed_resp and response parsing methods.
 */
internal class HsmResponseParser {

    // Field mappings from map.json
    // data_val: fields for scrip feed (quote data)
    private val dataFields = listOf(
        "ltp", "vol_traded_today", "last_traded_time", "exch_feed_time",
        "bid_size", "ask_size", "bid_price", "ask_price", "last_traded_qty",
        "tot_buy_qty", "tot_sell_qty", "avg_trade_price", "oi",
        "low_price", "high_price", "y_high", "y_low",
        "lower_ckt", "upper_ckt", "open_price", "prev_close_price"
    )

    // index_val: fields for index feed
    private val indexFields = listOf(
        "ltp", "prev_close_price", "exch_feed_time",
        "high_price", "low_price", "open_price"
    )

    // depthvalue: fields for depth feed
    private val depthFields = listOf(
        "bid_price1", "bid_price2", "bid_price3", "bid_price4", "bid_price5",
        "ask_price1", "ask_price2", "ask_price3", "ask_price4", "ask_price5",
        "bid_size1", "bid_size2", "bid_size3", "bid_size4", "bid_size5",
        "ask_size1", "ask_size2", "ask_size3", "ask_size4", "ask_size5",
        "bid_order1", "bid_order2", "bid_order3", "bid_order4", "bid_order5",
        "ask_order1", "ask_order2", "ask_order3", "ask_order4", "ask_order5"
    )

    // Cache for topic ID to symbol mapping
    private val scripSymbols = mutableMapOf<Int, String>()
    private val indexSymbols = mutableMapOf<Int, String>()
    private val depthSymbols = mutableMapOf<Int, String>()

    // Cache for current data state (for incremental updates)
    private val scripData = mutableMapOf<String, MutableMap<String, Any>>()
    private val indexData = mutableMapOf<String, MutableMap<String, Any>>()
    private val depthData = mutableMapOf<String, MutableMap<String, Any>>()

    // Token to symbol mapping
    private val tokenToSymbol = mutableMapOf<String, String>()

    /**
     * Reads a 2-byte unsigned short in little-endian order.
     * Used for topic_id which is sent in little-endian format by HSM protocol.
     */
    private fun ByteBuffer.getShortLE(): Int {
        val b0 = get().toInt() and 0xFF
        val b1 = get().toInt() and 0xFF
        return b0 or (b1 shl 8)
    }

    /**
     * Updates the token to symbol mapping.
     */
    fun setTokenMapping(mapping: Map<String, String>) {
        tokenToSymbol.clear()
        tokenToSymbol.putAll(mapping)
    }

    /**
     * Parses a simple "K" response format used by auth, mode, etc.
     * Format: 2B length + 1B type + 1B fieldCount + 1B fieldId + 2B fieldLen + result bytes
     */
    private fun parseSimpleResponse(
        data: ByteArray,
        successMessage: String,
        failureMessage: String
    ): Pair<Boolean, String> {
        val buffer = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
        buffer.position(4) // Skip header (2B length + 1B type + 1B fieldCount)
        buffer.get() // field ID
        val fieldLen = buffer.getShort().toInt() and 0xFFFF
        val resultBytes = ByteArray(fieldLen)
        buffer.get(resultBytes)
        val result = String(resultBytes, Charsets.UTF_8)

        return if (result == "K") {
            Pair(true, successMessage)
        } else {
            Pair(false, failureMessage)
        }
    }

    /**
     * Parses authentication response.
     *
     * @return Pair of (success, message)
     */
    fun parseAuthResponse(data: ByteArray): Pair<Boolean, String> {
        return parseSimpleResponse(data, "Authentication successful", "Authentication failed")
    }

    /**
     * Parses subscription response.
     *
     * @return Pair of (success, message)
     */
    fun parseSubscribeResponse(data: ByteArray): Pair<Boolean, String> {
        // Check minimum size: 2B length + 1B type + 1B fieldCount + 1B fieldId + 2B fieldLen + 1B value = 8
        if (data.size < 8) {
            return Pair(false, "Response too short")
        }

        val buffer = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)

        // Skip header (2 bytes length + 1 byte type + 1 byte field count + 1 byte field ID)
        buffer.position(5)

        val fieldLen = buffer.getShort().toInt() and 0xFFFF
        if (buffer.remaining() < fieldLen) {
            return Pair(false, "Invalid field length")
        }

        val resultBytes = ByteArray(fieldLen)
        buffer.get(resultBytes)
        val result = String(resultBytes, Charsets.ISO_8859_1)

        return if (result == "K") {
            Pair(true, "Subscription successful")
        } else {
            Pair(false, "Subscription failed: $result")
        }
    }

    /**
     * Parses unsubscription response.
     */
    fun parseUnsubscribeResponse(data: ByteArray): Pair<Boolean, String> {
        return parseSubscribeResponse(data) // Same format
    }

    /**
     * Parses mode change response.
     */
    fun parseModeResponse(data: ByteArray): Pair<Boolean, String> {
        return parseSimpleResponse(data, "Mode change successful", "Mode change failed")
    }

    /**
     * Parses data feed response.
     *
     * @param data Binary data
     * @param liteMode Whether client is in lite mode. When true, all updates go to liteQuotes/liteIndices.
     *                 When false (FULL mode), all updates go to quotes/indices (enriched from cache).
     * @return Sealed class result with parsed updates
     */
    fun parseDataFeed(data: ByteArray, liteMode: Boolean): DataFeedResult {
        val buffer = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)

        // Header
        buffer.position(3) // Skip length (2B) and type (1B)

        // Message number for ACK (4 bytes at position 3-6)
        val messageNumber = buffer.getInt()

        // Scrip count (2 bytes at position 7-8)
        val scripCount = buffer.getShort().toInt() and 0xFFFF

        val quotes = mutableListOf<MarketQuoteUpdate>()
        val indices = mutableListOf<MarketIndexUpdate>()
        val depths = mutableListOf<MarketDepthUpdate>()
        val liteQuotes = mutableListOf<LiteQuoteUpdate>()
        val liteIndices = mutableListOf<LiteIndexUpdate>()

        for (_index in 0 until scripCount) {
            // Bounds check before reading
            if (buffer.remaining() < 1) break

            val dataType = buffer.get().toInt() and 0xFF

            when (dataType) {
                HsmProtocol.DATA_TYPE_SNAPSHOT -> {
                    parseSnapshot(buffer, liteMode, quotes, indices, depths, liteQuotes, liteIndices)
                }
                HsmProtocol.DATA_TYPE_UPDATE -> {
                    parseUpdate(buffer, liteMode, quotes, indices, depths, liteQuotes, liteIndices)
                }
                HsmProtocol.DATA_TYPE_LITE -> {
                    parseLiteUpdate(buffer, liteMode, quotes, indices, liteQuotes, liteIndices)
                }
                // Unknown data types are silently ignored
            }
        }

        return DataFeedResult(
            messageNumber = messageNumber,
            quotes = quotes,
            indices = indices,
            depths = depths,
            liteQuotes = liteQuotes,
            liteIndices = liteIndices
        )
    }

    /**
     * Parses a snapshot message (initial data for a symbol).
     * In LITE mode, outputs to liteQuotes/liteIndices. In FULL mode, outputs to quotes/indices/depths.
     */
    private fun parseSnapshot(
        buffer: ByteBuffer,
        liteMode: Boolean,
        quotes: MutableList<MarketQuoteUpdate>,
        indices: MutableList<MarketIndexUpdate>,
        depths: MutableList<MarketDepthUpdate>,
        liteQuotes: MutableList<LiteQuoteUpdate>,
        liteIndices: MutableList<LiteIndexUpdate>
    ) {
        // Topic ID (2 bytes, little-endian)
        val topicId = buffer.getShortLE()

        // Topic name length (1 byte)
        val topicNameLen = buffer.get().toInt() and 0xFF

        // Bounds check before reading topic name
        if (buffer.remaining() < topicNameLen) return

        // Topic name
        val topicNameBytes = ByteArray(topicNameLen)
        buffer.get(topicNameBytes)
        val topicName = String(topicNameBytes, Charsets.UTF_8)

        // Determine feed type from prefix
        val prefix = topicName.take(2)

        // Field count (1 byte)
        val fieldCount = buffer.get().toInt() and 0xFF

        // Parse field values (4 bytes each, signed)
        val values = mutableMapOf<String, Long>()
        val fields = when (prefix) {
            "dp" -> depthFields
            "if" -> indexFields
            else -> dataFields
        }

        for (index in 0 until fieldCount) {
            val value = buffer.getInt().toLong()
            if (value != -2147483648L && index < fields.size) { // -2147483648 = null marker
                values[fields[index]] = value
            }
        }

        // Skip 2 bytes (padding?)
        buffer.position(buffer.position() + 2)

        // Multiplier (2 bytes)
        val multiplier = buffer.getShort().toInt() and 0xFFFF

        // Precision (1 byte)
        val precision = buffer.get().toInt() and 0xFF

        // Parse string fields: exchange, exchange_token, symbol (skip exchange fields, only need symbol)
        parseString(buffer) // exchange - skip
        parseString(buffer) // exchangeToken - skip
        var symbol = parseString(buffer)

        // Use original symbol from token mapping
        val originalSymbol = tokenToSymbol[topicName] ?: symbol
        symbol = originalSymbol

        // Cache the topic mapping
        when (prefix) {
            "dp" -> {
                depthSymbols[topicId] = topicName
                @Suppress("UNCHECKED_CAST")
                depthData[topicName] = (values.toMutableMap() as MutableMap<String, Any>).also {
                    it["multiplier"] = multiplier.toLong()
                    it["precision"] = precision.toLong()
                }
                // Depth is always full (no lite version)
                depths.add(buildDepthUpdate(symbol, values, precision, multiplier))
            }
            "if" -> {
                indexSymbols[topicId] = topicName
                @Suppress("UNCHECKED_CAST")
                indexData[topicName] = (values.toMutableMap() as MutableMap<String, Any>).also {
                    it["multiplier"] = multiplier.toLong()
                    it["precision"] = precision.toLong()
                }
                // Dispatch based on mode
                if (liteMode) {
                    val ltp = values["ltp"] ?: 0L
                    val prevClose = values["prev_close_price"] ?: 0L
                    liteIndices.add(buildLiteIndexUpdate(symbol, ltp, prevClose, precision, multiplier))
                } else {
                    indices.add(buildIndexUpdate(symbol, values, precision, multiplier))
                }
            }
            else -> { // "sf" or others
                scripSymbols[topicId] = topicName
                @Suppress("UNCHECKED_CAST")
                scripData[topicName] = (values.toMutableMap() as MutableMap<String, Any>).also {
                    it["multiplier"] = multiplier.toLong()
                    it["precision"] = precision.toLong()
                }
                // Dispatch based on mode
                if (liteMode) {
                    val ltp = values["ltp"] ?: 0L
                    val prevClose = values["prev_close_price"] ?: 0L
                    liteQuotes.add(buildLiteQuoteUpdate(symbol, ltp, prevClose, precision, multiplier))
                } else {
                    quotes.add(buildQuoteUpdate(symbol, values, precision, multiplier))
                }
            }
        }
    }

    /**
     * Parses an incremental update message.
     * In LITE mode, outputs to liteQuotes/liteIndices. In FULL mode, outputs to quotes/indices/depths.
     */
    private fun parseUpdate(
        buffer: ByteBuffer,
        liteMode: Boolean,
        quotes: MutableList<MarketQuoteUpdate>,
        indices: MutableList<MarketIndexUpdate>,
        depths: MutableList<MarketDepthUpdate>,
        liteQuotes: MutableList<LiteQuoteUpdate>,
        liteIndices: MutableList<LiteIndexUpdate>
    ) {
        // Topic ID (2 bytes, little-endian)
        val topicId = buffer.getShortLE()

        // Field count (1 byte)
        val fieldCount = buffer.get().toInt() and 0xFF

        // Determine feed type from cached mapping
        when {
            scripSymbols.containsKey(topicId) -> {
                val topicName = scripSymbols.getValue(topicId)
                val cachedData = scripData[topicName] ?: return
                val updated = updateCachedFields(buffer, fieldCount, dataFields, cachedData)

                if (updated) {
                    val symbol = tokenToSymbol[topicName] ?: topicName
                    val (precision, multiplier) = extractPrecisionMultiplier(cachedData)
                    if (liteMode) {
                        val ltp = (cachedData["ltp"] as? Long) ?: 0L
                        val prevClose = (cachedData["prev_close_price"] as? Long) ?: 0L
                        liteQuotes.add(buildLiteQuoteUpdate(symbol, ltp, prevClose, precision, multiplier))
                    } else {
                        quotes.add(buildQuoteUpdate(symbol, cachedData.filterValues { it is Long }.mapValues { it.value as Long }, precision, multiplier))
                    }
                }
            }
            indexSymbols.containsKey(topicId) -> {
                val topicName = indexSymbols.getValue(topicId)
                val cachedData = indexData[topicName] ?: return
                val updated = updateCachedFields(buffer, fieldCount, indexFields, cachedData)

                if (updated) {
                    val symbol = tokenToSymbol[topicName] ?: topicName
                    val (precision, multiplier) = extractPrecisionMultiplier(cachedData)
                    if (liteMode) {
                        val ltp = (cachedData["ltp"] as? Long) ?: 0L
                        val prevClose = (cachedData["prev_close_price"] as? Long) ?: 0L
                        liteIndices.add(buildLiteIndexUpdate(symbol, ltp, prevClose, precision, multiplier))
                    } else {
                        indices.add(buildIndexUpdate(symbol, cachedData.filterValues { it is Long }.mapValues { it.value as Long }, precision, multiplier))
                    }
                }
            }
            depthSymbols.containsKey(topicId) -> {
                val topicName = depthSymbols.getValue(topicId)
                val cachedData = depthData[topicName] ?: return
                val updated = updateCachedFields(buffer, fieldCount, depthFields, cachedData)

                if (updated) {
                    val symbol = tokenToSymbol[topicName] ?: topicName
                    val (precision, multiplier) = extractPrecisionMultiplier(cachedData)
                    depths.add(buildDepthUpdate(symbol, cachedData.filterValues { it is Long }.mapValues { it.value as Long }, precision, multiplier))
                }
            }
            else -> {
                // Unknown topic, skip field values
                buffer.position(buffer.position() + fieldCount * 4)
            }
        }
    }

    /**
     * Parses a lite mode update (LTP only from server).
     * In FULL mode: enriches from cache and outputs to quotes/indices.
     * In LITE mode: outputs minimal data to liteQuotes/liteIndices.
     */
    private fun parseLiteUpdate(
        buffer: ByteBuffer,
        liteMode: Boolean,
        quotes: MutableList<MarketQuoteUpdate>,
        indices: MutableList<MarketIndexUpdate>,
        liteQuotes: MutableList<LiteQuoteUpdate>,
        liteIndices: MutableList<LiteIndexUpdate>
    ) {
        // Topic ID (2 bytes, little-endian)
        val topicId = buffer.getShortLE()

        // LTP value (4 bytes)
        val ltpValue = buffer.getInt().toLong()
        if (ltpValue == -2147483648L) return

        when {
            scripSymbols.containsKey(topicId) -> {
                val topicName = scripSymbols.getValue(topicId)
                val cachedData = scripData[topicName] ?: return
                if (cachedData["ltp"] != ltpValue) {
                    cachedData["ltp"] = ltpValue
                    val symbol = tokenToSymbol[topicName] ?: topicName
                    val (precision, multiplier) = extractPrecisionMultiplier(cachedData)
                    val prevClose = (cachedData["prev_close_price"] as? Long) ?: 0L
                    if (liteMode) {
                        liteQuotes.add(buildLiteQuoteUpdate(symbol, ltpValue, prevClose, precision, multiplier))
                    } else {
                        quotes.add(buildQuoteUpdate(symbol, cachedData.filterValues { it is Long }.mapValues { it.value as Long }, precision, multiplier))
                    }
                }
            }
            indexSymbols.containsKey(topicId) -> {
                val topicName = indexSymbols.getValue(topicId)
                val cachedData = indexData[topicName] ?: return
                if (cachedData["ltp"] != ltpValue) {
                    cachedData["ltp"] = ltpValue
                    val symbol = tokenToSymbol[topicName] ?: topicName
                    val (precision, multiplier) = extractPrecisionMultiplier(cachedData)
                    val prevClose = (cachedData["prev_close_price"] as? Long) ?: 0L
                    if (liteMode) {
                        liteIndices.add(buildLiteIndexUpdate(symbol, ltpValue, prevClose, precision, multiplier))
                    } else {
                        indices.add(buildIndexUpdate(symbol, cachedData.filterValues { it is Long }.mapValues { it.value as Long }, precision, multiplier))
                    }
                }
            }
        }
    }

    /**
     * Updates cached data fields from buffer and returns whether any field was updated.
     */
    private fun updateCachedFields(
        buffer: ByteBuffer,
        fieldCount: Int,
        fields: List<String>,
        cachedData: MutableMap<String, Any>
    ): Boolean {
        var updated = false
        for (index in 0 until fieldCount) {
            val value = buffer.getInt().toLong()
            if (value != -2147483648L && index < fields.size) {
                val currentVal = cachedData[fields[index]]
                if (currentVal != value) {
                    cachedData[fields[index]] = value
                    updated = true
                }
            }
        }
        return updated
    }

    /**
     * Extracts precision and multiplier from cached data.
     */
    private fun extractPrecisionMultiplier(cachedData: Map<String, Any>): Pair<Int, Int> {
        val precision = (cachedData["precision"] as? Long)?.toInt() ?: 2
        val multiplier = (cachedData["multiplier"] as? Long)?.toInt() ?: 1
        return Pair(precision, multiplier)
    }

    /**
     * Parses a string field (1 byte length + string bytes).
     */
    private fun parseString(buffer: ByteBuffer): String {
        val len = buffer.get().toInt() and 0xFF
        val bytes = ByteArray(len)
        buffer.get(bytes)
        return String(bytes, Charsets.UTF_8)
    }

    /**
     * Applies precision scaling to a value.
     */
    private fun applyPrecision(value: Long, precision: Int, multiplier: Int): Double {
        if (multiplier == 0) return value.toDouble()
        val divisor = 10.0.pow(precision.toDouble()) * multiplier
        return value / divisor
    }

    /**
     * Calculates price change values from LTP and previous close.
     * @return Triple of (ltp, change, changePercent)
     */
    private fun calculatePriceChange(
        ltpValue: Long,
        prevCloseValue: Long,
        precision: Int,
        multiplier: Int
    ): Triple<Double, Double, Double> {
        val ltp = applyPrecision(ltpValue, precision, multiplier)
        val prevClose = applyPrecision(prevCloseValue, precision, multiplier)
        val change = if (prevClose != 0.0) ltp - prevClose else 0.0
        val changePercent = if (prevClose != 0.0) (change / prevClose) * 100 else 0.0
        return Triple(ltp, change, changePercent)
    }

    /**
     * Builds MarketQuoteUpdate from parsed values.
     */
    private fun buildQuoteUpdate(
        symbol: String,
        values: Map<String, Long>,
        precision: Int,
        multiplier: Int
    ): MarketQuoteUpdate {
        val (ltp, change, changePercent) = calculatePriceChange(
            values["ltp"] ?: 0, values["prev_close_price"] ?: 0, precision, multiplier
        )
        val prevClose = applyPrecision(values["prev_close_price"] ?: 0, precision, multiplier)

        return MarketQuoteUpdate(
            symbol = symbol,
            ltp = ltp,
            open = applyPrecision(values["open_price"] ?: 0, precision, multiplier),
            high = applyPrecision(values["high_price"] ?: 0, precision, multiplier),
            low = applyPrecision(values["low_price"] ?: 0, precision, multiplier),
            prevClose = prevClose,
            change = round(change * 10000) / 10000,
            changePercent = round(changePercent * 100) / 100,
            volume = values["vol_traded_today"] ?: 0,
            avgTradePrice = applyPrecision(values["avg_trade_price"] ?: 0, precision, multiplier),
            lastTradedQty = (values["last_traded_qty"] ?: 0).toInt(),
            lastTradedTime = values["last_traded_time"] ?: 0,
            exchFeedTime = values["exch_feed_time"] ?: 0,
            totalBuyQty = values["tot_buy_qty"] ?: 0,
            totalSellQty = values["tot_sell_qty"] ?: 0,
            bidPrice = applyPrecision(values["bid_price"] ?: 0, precision, multiplier),
            bidQty = (values["bid_size"] ?: 0).toInt(),
            askPrice = applyPrecision(values["ask_price"] ?: 0, precision, multiplier),
            askQty = (values["ask_size"] ?: 0).toInt(),
            openInterest = values["oi"] ?: 0
        )
    }

    /**
     * Builds MarketIndexUpdate from parsed values.
     */
    private fun buildIndexUpdate(
        symbol: String,
        values: Map<String, Long>,
        precision: Int,
        multiplier: Int
    ): MarketIndexUpdate {
        val (ltp, change, changePercent) = calculatePriceChange(
            values["ltp"] ?: 0, values["prev_close_price"] ?: 0, precision, multiplier
        )
        val prevClose = applyPrecision(values["prev_close_price"] ?: 0, precision, multiplier)

        return MarketIndexUpdate(
            symbol = symbol,
            ltp = ltp,
            open = applyPrecision(values["open_price"] ?: 0, precision, multiplier),
            high = applyPrecision(values["high_price"] ?: 0, precision, multiplier),
            low = applyPrecision(values["low_price"] ?: 0, precision, multiplier),
            prevClose = prevClose,
            change = round(change * 100) / 100,
            changePercent = round(changePercent * 100) / 100,
            exchFeedTime = values["exch_feed_time"] ?: 0
        )
    }

    /**
     * Builds LiteQuoteUpdate from LTP value and cached prevClose.
     * Contains only: symbol, ltp, change, changePercent.
     */
    private fun buildLiteQuoteUpdate(
        symbol: String,
        ltpValue: Long,
        prevCloseValue: Long,
        precision: Int,
        multiplier: Int
    ): LiteQuoteUpdate {
        val (ltp, change, changePercent) = calculatePriceChange(ltpValue, prevCloseValue, precision, multiplier)

        return LiteQuoteUpdate(
            symbol = symbol,
            ltp = ltp,
            change = round(change * 10000) / 10000,
            changePercent = round(changePercent * 100) / 100
        )
    }

    /**
     * Builds LiteIndexUpdate from LTP value and cached prevClose.
     * Contains only: symbol, ltp, change, changePercent.
     */
    private fun buildLiteIndexUpdate(
        symbol: String,
        ltpValue: Long,
        prevCloseValue: Long,
        precision: Int,
        multiplier: Int
    ): LiteIndexUpdate {
        val (ltp, change, changePercent) = calculatePriceChange(ltpValue, prevCloseValue, precision, multiplier)

        return LiteIndexUpdate(
            symbol = symbol,
            ltp = ltp,
            change = round(change * 100) / 100,
            changePercent = round(changePercent * 100) / 100
        )
    }

    /**
     * Builds MarketDepthUpdate from parsed values.
     */
    private fun buildDepthUpdate(
        symbol: String,
        values: Map<String, Long>,
        precision: Int,
        multiplier: Int
    ): MarketDepthUpdate {
        val bids = (1..5).map { level ->
            MarketDepthLevel(
                price = applyPrecision(values["bid_price$level"] ?: 0, precision, multiplier),
                quantity = (values["bid_size$level"] ?: 0).toInt(),
                orders = (values["bid_order$level"] ?: 0).toInt()
            )
        }

        val asks = (1..5).map { level ->
            MarketDepthLevel(
                price = applyPrecision(values["ask_price$level"] ?: 0, precision, multiplier),
                quantity = (values["ask_size$level"] ?: 0).toInt(),
                orders = (values["ask_order$level"] ?: 0).toInt()
            )
        }

        // Total quantities not directly in depth feed, sum from levels
        val totalBuyQty = bids.sumOf { it.quantity.toLong() }
        val totalSellQty = asks.sumOf { it.quantity.toLong() }

        return MarketDepthUpdate(
            symbol = symbol,
            bids = bids,
            asks = asks,
            totalBuyQty = totalBuyQty,
            totalSellQty = totalSellQty
        )
    }

    /**
     * Clears all cached data (call on reconnect).
     */
    fun clearCache() {
        scripSymbols.clear()
        indexSymbols.clear()
        depthSymbols.clear()
        scripData.clear()
        indexData.clear()
        depthData.clear()
    }
}

/**
 * Result of parsing a data feed message.
 */
internal data class DataFeedResult(
    val messageNumber: Int,
    val quotes: List<MarketQuoteUpdate>,
    val indices: List<MarketIndexUpdate>,
    val depths: List<MarketDepthUpdate>,
    val liteQuotes: List<LiteQuoteUpdate>,
    val liteIndices: List<LiteIndexUpdate>
)
