package io.github.sonicalgo.fyers.websocket.tbt

import io.github.sonicalgo.fyers.websocket.marketFeed.MarketFeedClient

/**
 * TBT (Tick-by-Tick) WebSocket data models.
 *
 * These models represent real-time market data updates from the TBT WebSocket feed
 * which provides 50-level market depth using protobuf protocol.
 *
 * Note: Use [MarketFeedClient] for LTP, OHLC, and general quotes. TBT should only be
 * used when you specifically need 50-level depth data.
 */

/**
 * Symbol update from TBT feed.
 *
 * Contains basic quote data parsed from protobuf.
 *
 * @property symbol Fyers symbol (e.g., "NSE:SBIN-EQ")
 * @property ltp Last traded price
 * @property volume Volume traded today
 * @property openInterest Open interest (for derivatives)
 * @property change Price change
 * @property lastTradedQty Last traded quantity
 * @property lastTradedTime Last traded time (epoch seconds)
 * @property timestamp Update timestamp (epoch milliseconds)
 */
data class WsSymbolUpdate(
    val symbol: String,
    val ltp: Double,
    val volume: Long,
    val openInterest: Long,
    val change: Double,
    val lastTradedQty: Int = 0,
    val lastTradedTime: Long = 0,
    val timestamp: Long
)

/**
 * 50-level market depth update from TBT feed.
 *
 * @property symbol Fyers symbol
 * @property bids List of up to 50 bid levels (best to worst)
 * @property asks List of up to 50 ask levels (best to worst)
 * @property totalBuyQty Total buy quantity across all levels
 * @property totalSellQty Total sell quantity across all levels
 * @property timestamp Update timestamp (epoch milliseconds)
 * @property isSnapshot Whether this is a full snapshot or incremental update
 */
data class WsDepthUpdate(
    val symbol: String,
    val bids: List<WsDepthLevel>,
    val asks: List<WsDepthLevel>,
    val totalBuyQty: Long,
    val totalSellQty: Long,
    val timestamp: Long,
    val isSnapshot: Boolean = false
)

/**
 * Single depth level in 50-level market depth.
 *
 * @property price Price at this level
 * @property quantity Total quantity at this level
 * @property orders Number of orders at this level
 * @property level Level index (0-based)
 */
data class WsDepthLevel(
    val price: Double,
    val quantity: Long,
    val orders: Int,
    val level: Int = 0
)
