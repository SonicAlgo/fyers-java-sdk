package io.github.sonicalgo.fyers.websocket.marketFeed

/**
 * Market Feed WebSocket data models.
 *
 * These models represent real-time market data updates from the Market Feed (High Speed Market data)
 * WebSocket feed. HSM provides LTP, OHLC, volume, and 5-level market depth.
 */

/**
 * Quote update from Market Feed.
 *
 * Contains real-time price and volume data for a symbol.
 *
 * @property symbol Fyers symbol (e.g., "NSE:SBIN-EQ")
 * @property ltp Last traded price
 * @property open Day open price
 * @property high Day high price
 * @property low Day low price
 * @property prevClose Previous day close price
 * @property change Price change from previous close (ltp - prevClose)
 * @property changePercent Percentage change from previous close
 * @property volume Total volume traded today
 * @property avgTradePrice Average traded price
 * @property lastTradedQty Last traded quantity
 * @property lastTradedTime Last trade timestamp (epoch seconds)
 * @property exchFeedTime Exchange feed timestamp (epoch seconds)
 * @property totalBuyQty Total buy quantity across all levels
 * @property totalSellQty Total sell quantity across all levels
 * @property bidPrice Best bid price
 * @property bidQty Best bid quantity
 * @property askPrice Best ask price
 * @property askQty Best ask quantity
 * @property openInterest Open interest (for derivatives)
 */
data class MarketQuoteUpdate(
    val symbol: String,
    val ltp: Double,
    val open: Double,
    val high: Double,
    val low: Double,
    val prevClose: Double,
    val change: Double,
    val changePercent: Double,
    val volume: Long,
    val avgTradePrice: Double,
    val lastTradedQty: Int,
    val lastTradedTime: Long,
    val exchFeedTime: Long,
    val totalBuyQty: Long,
    val totalSellQty: Long,
    val bidPrice: Double,
    val bidQty: Int,
    val askPrice: Double,
    val askQty: Int,
    val openInterest: Long
)

/**
 * Index update from Market Feed.
 *
 * Contains real-time index data. Index updates don't include depth or volume data.
 *
 * @property symbol Fyers index symbol (e.g., "NSE:NIFTY50-INDEX")
 * @property ltp Current index value
 * @property open Day open value
 * @property high Day high value
 * @property low Day low value
 * @property prevClose Previous day close value
 * @property change Change from previous close
 * @property changePercent Percentage change from previous close
 * @property exchFeedTime Exchange feed timestamp (epoch seconds)
 */
data class MarketIndexUpdate(
    val symbol: String,
    val ltp: Double,
    val open: Double,
    val high: Double,
    val low: Double,
    val prevClose: Double,
    val change: Double,
    val changePercent: Double,
    val exchFeedTime: Long
)

/**
 * 5-level market depth update from Market Feed.
 *
 * @property symbol Fyers symbol
 * @property bids List of 5 bid levels (best to worst)
 * @property asks List of 5 ask levels (best to worst)
 * @property totalBuyQty Total buy quantity across all levels
 * @property totalSellQty Total sell quantity across all levels
 */
data class MarketDepthUpdate(
    val symbol: String,
    val bids: List<MarketDepthLevel>,
    val asks: List<MarketDepthLevel>,
    val totalBuyQty: Long,
    val totalSellQty: Long
)

/**
 * Single depth level in market depth.
 *
 * @property price Price at this level
 * @property quantity Total quantity at this level
 * @property orders Number of orders at this level
 */
data class MarketDepthLevel(
    val price: Double,
    val quantity: Int,
    val orders: Int
)

/**
 * Lite quote update from Market Feed (LITE mode).
 *
 * Contains only essential price data with minimal bandwidth usage.
 * In LITE mode, server sends only LTP; change values are calculated from cached prevClose.
 *
 * @property symbol Fyers symbol (e.g., "NSE:SBIN-EQ")
 * @property ltp Last traded price (fresh from server)
 * @property change Price change from previous close (ltp - prevClose)
 * @property changePercent Percentage change from previous close
 */
data class LiteQuoteUpdate(
    val symbol: String,
    val ltp: Double,
    val change: Double,
    val changePercent: Double
)

/**
 * Lite index update from Market Feed (LITE mode).
 *
 * Contains only essential index data with minimal bandwidth usage.
 * In LITE mode, server sends only LTP; change values are calculated from cached prevClose.
 *
 * @property symbol Fyers index symbol (e.g., "NSE:NIFTY50-INDEX")
 * @property ltp Current index value (fresh from server)
 * @property change Change from previous close
 * @property changePercent Percentage change from previous close
 */
data class LiteIndexUpdate(
    val symbol: String,
    val ltp: Double,
    val change: Double,
    val changePercent: Double
)
