package io.github.sonicalgo.fyers

import io.github.sonicalgo.fyers.common.MultiOrderResult
import io.github.sonicalgo.fyers.common.TokenData
import io.github.sonicalgo.fyers.config.*
import io.github.sonicalgo.fyers.exception.FyersApiException
import io.github.sonicalgo.fyers.usecase.*
import io.github.sonicalgo.fyers.websocket.marketFeed.MarketFeedClient
import io.github.sonicalgo.fyers.websocket.order.OrderStreamClient
import io.github.sonicalgo.fyers.websocket.tbt.TbtStreamClient
import java.io.Closeable
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Main entry point for the Fyers SDK.
 *
 * Provides direct access to all Fyers trading operations including orders, portfolio,
 * market data, and WebSocket clients for real-time updates.
 *
 * ## Getting Started
 *
 * Create an instance using the builder:
 * ```kotlin
 * val fyers = Fyers.builder()
 *     .appId("your-app-id")
 *     .accessToken("your-access-token")
 *     .loggingEnabled(true)
 *     .build()
 *
 * // Get user profile
 * val profile = fyers.getProfile()
 * println("Welcome, ${profile.name}!")
 * ```
 *
 * ## Authentication Flow
 *
 * For initial authentication, create an instance with appId, then use login methods:
 * ```kotlin
 * val fyers = Fyers.builder()
 *     .appId("your-app-id")
 *     .build()
 *
 * // Step 1: Get authorization URL
 * val authUrl = fyers.getAuthorizationUrl(GetAuthUrlParams(
 *     redirectUri = "https://yourapp.com/callback"
 * ))
 * // Redirect user to authUrl
 *
 * // Step 2: Exchange code for token (in callback handler)
 * val tokenData = fyers.validateAuthCode(ValidateAuthCodeParams(
 *     appSecret = "your-app-secret",
 *     code = "authorization-code"
 * ))
 *
 * // Step 3: Set the access token
 * fyers.setAccessToken(tokenData.accessToken!!)
 * ```
 *
 * ## Placing Orders
 *
 * ```kotlin
 * val orderId = fyers.placeOrder(PlaceOrderParams(
 *     symbol = "NSE:SBIN-EQ",
 *     qty = 1,
 *     type = OrderType.MARKET,
 *     side = OrderSide.BUY,
 *     productType = ProductType.INTRADAY,
 *     validity = OrderValidity.DAY
 * ))
 * println("Order ID: $orderId")
 * ```
 *
 * ## Real-Time Market Data (50-Level Depth)
 *
 * ```kotlin
 * val tbtClient = fyers.createTbtStreamClient()
 * tbtClient.addListener(object : TbtStreamListener {
 *     override fun onConnected() {
 *         tbtClient.subscribe(listOf("NSE:SBIN-EQ"))
 *     }
 *     override fun onSymbolUpdate(update: WsSymbolUpdate) {
 *         println("${update.symbol}: LTP=${update.ltp}")
 *     }
 *     override fun onDepthUpdate(update: WsDepthUpdate) {
 *         println("${update.symbol}: ${update.bids.size} bid levels")
 *     }
 *     override fun onDisconnected(code: Int, reason: String) {}
 *     override fun onError(error: Throwable) { error.printStackTrace() }
 * })
 *
 * tbtClient.connect()
 * ```
 *
 * @see <a href="https://myapi.fyers.in/docsv3">Fyers API Documentation</a>
 */
class Fyers private constructor(internal val config: FyersConfig) : Closeable {

    // Per-instance infrastructure
    private val headerProvider = FyersHeaderProvider()
    private val clientProvider = FyersHttpClientProvider(config, headerProvider, FyersConstants.SHUTDOWN_TIMEOUT_SECONDS)
    internal val apiClient = ApiClient(config, clientProvider)

    // Track WebSocket clients for unified lifecycle management
    private val webSocketClients = CopyOnWriteArrayList<Closeable>()

    // ==================== Mutable State ====================

    /**
     * Sets the application ID for API authentication.
     *
     * Provide the app ID without the `-100` suffix. The SDK automatically appends
     * the app type suffix for authentication.
     *
     * Example: Use `"YNQ714JLSH"`, not `"YNQ714JLSH-100"`
     *
     * @param appId Application ID from Fyers (without -100 suffix)
     * @return This instance for chaining
     * @throws IllegalArgumentException if appId is blank
     */
    fun setAppId(appId: String): Fyers {
        require(appId.isNotBlank()) { "App ID cannot be blank" }
        config.appId = appId
        return this
    }

    /**
     * Gets the current application ID.
     */
    fun getAppId(): String = config.appId

    /**
     * Sets the OAuth access token for API authentication.
     *
     * @param token Access token from Fyers
     * @return This instance for chaining
     * @throws IllegalArgumentException if token is blank
     */
    fun setAccessToken(token: String): Fyers {
        require(token.isNotBlank()) { "Access token cannot be blank" }
        config.accessToken = token
        return this
    }

    /**
     * Gets the current access token.
     */
    fun getAccessToken(): String = config.accessToken

    /**
     * Checks if HTTP logging is enabled.
     */
    fun isLoggingEnabled(): Boolean = config.loggingEnabled

    /**
     * Gets the rate limit retry count.
     */
    fun getRateLimitRetries(): Int = config.rateLimitRetries

    // ==================== Authentication ====================

    /**
     * Constructs the authorization URL for initiating OAuth flow.
     *
     * Redirect the user to this URL to begin the authorization process.
     *
     * Example:
     * ```kotlin
     * val authUrl = fyers.getAuthorizationUrl(GetAuthUrlParams(
     *     redirectUri = "https://yourapp.com/callback",
     *     state = "random-state-for-csrf-protection"
     * ))
     * // Redirect user to authUrl
     * ```
     *
     * @param params Authorization URL parameters
     * @return The authorization URL to redirect the user to
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Authorization-v3">API Docs</a>
     */
    fun getAuthorizationUrl(params: GetAuthUrlParams): String =
        executeGetAuthorizationUrl(config, params)

    /**
     * Exchanges an authorization code for access token.
     *
     * Example:
     * ```kotlin
     * val tokenData = fyers.validateAuthCode(ValidateAuthCodeParams(
     *     appSecret = "your-app-secret",
     *     code = "authorization-code"
     * ))
     * fyers.setAccessToken(tokenData.accessToken!!)
     * ```
     *
     * @param params Validation parameters containing appSecret and code
     * @return [TokenData] containing access token and refresh token
     * @throws FyersApiException if API call fails or invalid code
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Authorization-v3/paths/~1api~1v3~1validate-authcode/post">API Docs</a>
     */
    fun validateAuthCode(params: ValidateAuthCodeParams): TokenData =
        executeValidateAuthCode(apiClient, config, params)

    /**
     * Refreshes access token using refresh token.
     *
     * Example:
     * ```kotlin
     * val newAccessToken = fyers.validateRefreshToken(ValidateRefreshTokenParams(
     *     appSecret = "your-app-secret",
     *     refreshToken = "your-refresh-token",
     *     pin = "1234"
     * ))
     * fyers.setAccessToken(newAccessToken)
     * ```
     *
     * @param params Refresh parameters containing appSecret, refreshToken, and pin
     * @return New access token string
     * @throws FyersApiException if API call fails or invalid token
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Authorization-v3/paths/~1api~1v3~1validate-refresh-token/post">API Docs</a>
     */
    fun validateRefreshToken(params: ValidateRefreshTokenParams): String =
        executeValidateRefreshToken(apiClient, config, params)

    /**
     * Logs out the user and invalidates the current session.
     *
     * Example:
     * ```kotlin
     * fyers.logout()
     * ```
     *
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Authorization-v3/paths/~1api~1v3~1logout/delete">API Docs</a>
     */
    fun logout() = executeLogout(apiClient)

    /**
     * Performs automatic/programmatic login without browser redirection.
     *
     * This method chains the complete authentication flow and auto-configures
     * the access token upon success.
     *
     * Example:
     * ```kotlin
     * val tokenData = fyers.login(LoginParams(
     *     clientId = "FY12345",
     *     totpSecret = "your-totp-secret",
     *     pin = "1234",
     *     appSecret = "your-app-secret",
     *     redirectUri = "https://yourapp.com/callback"
     * ))
     * // Access token is auto-configured - ready to use!
     * val profile = fyers.getProfile()
     * ```
     *
     * @param params Login parameters
     * @return [TokenData] containing access token and refresh token
     * @throws FyersApiException if login fails
     */
    fun login(params: LoginParams): TokenData =
        executeLogin(apiClient, config, params)

    // ==================== User ====================

    /**
     * Gets the user profile information.
     *
     * Example:
     * ```kotlin
     * val profile = fyers.getProfile()
     * println("Name: ${profile.name}")
     * println("Email: ${profile.emailId}")
     * ```
     *
     * @return [ProfileData] containing user profile information
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/User/paths/~1api~1v3~1profile/get">API Docs</a>
     */
    fun getProfile(): ProfileData = executeGetProfile(apiClient)

    /**
     * Gets the user's fund/margin information.
     *
     * Example:
     * ```kotlin
     * val funds = fyers.getFunds()
     * funds.forEach { fund ->
     *     println("${fund.title}: ${fund.equityAmount}")
     * }
     * ```
     *
     * @return List of [FundItem] containing fund details
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/User/paths/~1api~1v3~1funds/get">API Docs</a>
     */
    fun getFunds(): List<FundItem> = executeGetFunds(apiClient)

    // ==================== Orders ====================

    /**
     * Places a new order.
     *
     * Example:
     * ```kotlin
     * val orderId = fyers.placeOrder(PlaceOrderParams(
     *     symbol = "NSE:SBIN-EQ",
     *     qty = 1,
     *     type = OrderType.MARKET,
     *     side = OrderSide.BUY,
     *     productType = ProductType.INTRADAY,
     *     validity = OrderValidity.DAY
     * ))
     * println("Order placed: $orderId")
     * ```
     *
     * @param params Order parameters
     * @return Order ID string
     * @throws FyersApiException if API call fails or order rejected
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Orders/paths/~1api~1v3~1orders~1sync/post">API Docs</a>
     */
    fun placeOrder(params: PlaceOrderParams): String =
        executePlaceOrder(apiClient, params)

    /**
     * Places multiple orders in a single request.
     *
     * Example:
     * ```kotlin
     * val results = fyers.placeMultiOrder(listOf(
     *     PlaceOrderParams(symbol = "NSE:SBIN-EQ", qty = 1, ...),
     *     PlaceOrderParams(symbol = "NSE:RELIANCE-EQ", qty = 2, ...)
     * ))
     * results.forEach { result ->
     *     println("${result.id}: ${result.statusDescription}")
     * }
     * ```
     *
     * @param orders List of order parameters (max 10)
     * @return List of [MultiOrderResult] with status for each order
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Orders/paths/~1api~1v3~1multi-order~1sync/post">API Docs</a>
     */
    fun placeMultiOrder(orders: List<PlaceOrderParams>): List<MultiOrderResult> =
        executePlaceMultiOrder(apiClient, orders)

    /**
     * Places a multi-leg order (e.g., spread, straddle).
     *
     * Example:
     * ```kotlin
     * val orderId = fyers.placeMultiLegOrder(PlaceMultiLegOrderParams(
     *     productType = ProductType.INTRADAY,
     *     legs = listOf(
     *         MultiLegItem(symbol = "NSE:NIFTY24JUN22500CE", side = OrderSide.BUY, qty = 50),
     *         MultiLegItem(symbol = "NSE:NIFTY24JUN22500PE", side = OrderSide.SELL, qty = 50)
     *     )
     * ))
     * ```
     *
     * @param params Multi-leg order parameters
     * @return Order ID string
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Orders/paths/~1api~1v3~1multileg-order~1sync/post">API Docs</a>
     */
    fun placeMultiLegOrder(params: PlaceMultiLegOrderParams): String =
        executePlaceMultiLegOrder(apiClient, params)

    /**
     * Modifies an existing order.
     *
     * Example:
     * ```kotlin
     * val orderId = fyers.modifyOrder(ModifyOrderParams(
     *     id = "order-123",
     *     qty = 2,
     *     type = OrderType.LIMIT,
     *     limitPrice = 500.0
     * ))
     * ```
     *
     * @param params Modification parameters
     * @return Modified order ID string
     * @throws FyersApiException if API call fails or order not found
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Orders/paths/~1api~1v3~1orders~1sync/patch">API Docs</a>
     */
    fun modifyOrder(params: ModifyOrderParams): String =
        executeModifyOrder(apiClient, params)

    /**
     * Modifies multiple orders in a single request.
     *
     * Example:
     * ```kotlin
     * val results = fyers.modifyMultiOrder(listOf(
     *     ModifyOrderParams(id = "order-123", qty = 15, type = OrderType.LIMIT, limitPrice = 655.0),
     *     ModifyOrderParams(id = "order-456", qty = 20, type = OrderType.LIMIT, limitPrice = 700.0)
     * ))
     * results.forEach { result ->
     *     if (result.isSuccess) {
     *         println("Modified: ${result.body?.id}")
     *     } else {
     *         println("Failed: ${result.body?.message}")
     *     }
     * }
     * ```
     *
     * @param orders List of modification parameters (max 10)
     * @return List of [MultiOrderResult] with status for each order
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Orders/paths/~1api~1v3~1multi-order~1sync/patch">API Docs</a>
     */
    fun modifyMultiOrder(orders: List<ModifyOrderParams>): List<MultiOrderResult> =
        executeModifyMultiOrder(apiClient, orders)

    /**
     * Cancels an existing order.
     *
     * Example:
     * ```kotlin
     * val orderId = fyers.cancelOrder("order-123")
     * println("Cancelled: $orderId")
     * ```
     *
     * @param orderId The order ID to cancel
     * @return Cancelled order ID string
     * @throws FyersApiException if API call fails or order not found
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Orders/paths/~1api~1v3~1orders~1sync/delete">API Docs</a>
     */
    fun cancelOrder(orderId: String): String =
        executeCancelOrder(apiClient, orderId)

    /**
     * Cancels multiple orders in a single request.
     *
     * Example:
     * ```kotlin
     * val results = fyers.cancelMultiOrder(listOf("order-123", "order-456"))
     * results.forEach { result ->
     *     if (result.isSuccess) {
     *         println("Cancelled: ${result.body?.id}")
     *     } else {
     *         println("Failed: ${result.body?.message}")
     *     }
     * }
     * ```
     *
     * @param orderIds List of order IDs to cancel (max 10)
     * @return List of [MultiOrderResult] with status for each order
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Orders/paths/~1api~1v3~1multi-order~1sync/delete">API Docs</a>
     */
    fun cancelMultiOrder(orderIds: List<String>): List<MultiOrderResult> =
        executeCancelMultiOrder(apiClient, orderIds)

    /**
     * Gets all orders (order book).
     *
     * Example:
     * ```kotlin
     * val orders = fyers.getOrders()
     * orders.forEach { order ->
     *     println("${order.id}: ${order.symbol} - ${order.status}")
     * }
     * ```
     *
     * @return List of [OrderItem] orders
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Orders/paths/~1api~1v3~1orders/get">API Docs</a>
     */
    fun getOrders(): List<OrderItem> = executeGetOrders(apiClient)

    /**
     * Gets a specific order by ID.
     *
     * Example:
     * ```kotlin
     * val order = fyers.getOrderById("2420611000001")
     * order?.let {
     *     println("Order: ${it.symbol} - Status: ${it.status}")
     *     println("Quantity: ${it.quantity}, Price: ${it.limitPrice}")
     * }
     * ```
     *
     * @param orderId The order ID to fetch
     * @return [OrderItem] or null if not found
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Orders/paths/~1api~1v3~1orders/get">API Docs</a>
     */
    fun getOrderById(orderId: String): OrderItem? =
        executeGetOrderById(apiClient, orderId)

    /**
     * Gets orders by order tag.
     *
     * Order tags are custom identifiers you can assign when placing orders.
     * This method filters the order book to return only orders with the specified tag.
     *
     * Example:
     * ```kotlin
     * // Place order with tag
     * fyers.placeOrder(PlaceOrderParams(
     *     symbol = "NSE:SBIN-EQ",
     *     qty = 1,
     *     type = OrderType.MARKET,
     *     side = OrderSide.BUY,
     *     productType = ProductType.INTRADAY,
     *     validity = OrderValidity.DAY,
     *     orderTag = "my-strategy-1"
     * ))
     *
     * // Later, retrieve orders by tag
     * val orders = fyers.getOrdersByTag("my-strategy-1")
     * orders.forEach { order ->
     *     println("${order.id}: ${order.symbol} - ${order.status}")
     * }
     * ```
     *
     * @param orderTag The order tag to filter by
     * @return List of [OrderItem] orders matching the tag
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Orders/paths/~1api~1v3~1orders/get">API Docs</a>
     */
    fun getOrdersByTag(orderTag: String): List<OrderItem> =
        executeGetOrdersByTag(apiClient, orderTag)

    /**
     * Gets all trades (trade book).
     *
     * Example:
     * ```kotlin
     * val trades = fyers.getTrades()
     * trades.forEach { trade ->
     *     println("${trade.symbol}: ${trade.tradedQuantity} @ ${trade.tradedPrice}")
     * }
     * ```
     *
     * @return List of [TradeItem] trades
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Orders/paths/~1api~1v3~1tradebook/get">API Docs</a>
     */
    fun getTrades(): List<TradeItem> = executeGetTrades(apiClient)

    /**
     * Gets trades by order tag.
     *
     * Returns all executed trades for orders placed with the specified tag.
     * Useful for tracking trades from a specific strategy or batch of orders.
     *
     * Example:
     * ```kotlin
     * val trades = fyers.getTradesByTag("my-strategy-1")
     * trades.forEach { trade ->
     *     println("${trade.symbol}: ${trade.tradedQuantity} @ ${trade.tradedPrice}")
     *     println("Order ID: ${trade.orderId}")
     * }
     * ```
     *
     * @param orderTag The order tag to filter by
     * @return List of [TradeItem] trades matching the tag
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Orders/paths/~1api~1v3~1tradebook/get">API Docs</a>
     */
    fun getTradesByTag(orderTag: String): List<TradeItem> =
        executeGetTradesByTag(apiClient, orderTag)

    // ==================== Positions ====================

    /**
     * Gets all positions.
     *
     * Example:
     * ```kotlin
     * val positions = fyers.getPositions()
     * positions.netPositions.forEach { position ->
     *     println("${position.symbol}: PnL=${position.realizedPl}")
     * }
     * ```
     *
     * @return [PositionsData] containing net positions and overall summary
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Positions/paths/~1api~1v3~1positions/get">API Docs</a>
     */
    fun getPositions(): PositionsData = executeGetPositions(apiClient)

    /**
     * Exits a position by position ID.
     *
     * Places a market order to close the specified position. The position ID
     * can be obtained from [getPositions].
     *
     * Example:
     * ```kotlin
     * // Get positions and exit a specific one
     * val positions = fyers.getPositions()
     * positions.netPositions.firstOrNull()?.let { position ->
     *     fyers.exitPositionById(position.id)
     *     println("Exited position: ${position.symbol}")
     * }
     * ```
     *
     * @param positionId The position ID to exit
     * @throws FyersApiException if API call fails or position not found
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Positions/paths/~1api~1v3~1positions/delete">API Docs</a>
     */
    fun exitPositionById(positionId: String) =
        executeExitPositionById(apiClient, positionId)

    /**
     * Exits multiple positions by their IDs.
     *
     * Places market orders to close all specified positions in a single API call.
     * More efficient than calling [exitPositionById] multiple times.
     *
     * Example:
     * ```kotlin
     * // Exit specific positions
     * val positionIds = listOf("position-123", "position-456")
     * fyers.exitPositionsByIds(positionIds)
     * println("Exited ${positionIds.size} positions")
     * ```
     *
     * @param positionIds List of position IDs to exit
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Positions/paths/~1api~1v3~1positions/delete">API Docs</a>
     */
    fun exitPositionsByIds(positionIds: List<String>) =
        executeExitPositionsByIds(apiClient, positionIds)

    /**
     * Exits all open positions.
     *
     * Places market orders to close all open positions across all segments.
     * Use with caution as this affects all positions in the account.
     *
     * Example:
     * ```kotlin
     * // Emergency exit all positions
     * fyers.exitAllPositions()
     * println("All positions closed")
     * ```
     *
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Positions/paths/~1api~1v3~1positions/delete">API Docs</a>
     */
    fun exitAllPositions() = executeExitAllPositions(apiClient)

    /**
     * Exits positions matching filter criteria.
     *
     * Closes all positions that match the specified segment, product type, and/or side.
     * Useful for closing all intraday positions at end of day or exiting specific segments.
     *
     * Example:
     * ```kotlin
     * // Exit all intraday long positions in equity segment
     * fyers.exitPositionsByFilter(ExitPositionByFilterParams(
     *     segment = Segment.EQUITY,
     *     productType = ProductType.INTRADAY,
     *     side = PositionSide.LONG
     * ))
     *
     * // Exit all F&O positions
     * fyers.exitPositionsByFilter(ExitPositionByFilterParams(
     *     segment = Segment.FNO
     * ))
     * ```
     *
     * @param params Filter parameters (segment, productType, side)
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Positions/paths/~1api~1v3~1positions/delete">API Docs</a>
     */
    fun exitPositionsByFilter(params: ExitPositionByFilterParams) =
        executeExitPositionsByFilter(apiClient, params)

    /**
     * Converts a position from one product type to another.
     *
     * Allows converting between product types (e.g., INTRADAY to CNC for delivery,
     * or CNC to MARGIN for leverage). Commonly used to convert intraday positions
     * to delivery before market close.
     *
     * Example:
     * ```kotlin
     * // Convert intraday position to delivery (CNC)
     * fyers.convertPosition(ConvertPositionParams(
     *     symbol = "NSE:SBIN-EQ",
     *     positionSide = PositionSide.LONG,
     *     convertFrom = ProductType.INTRADAY,
     *     convertTo = ProductType.CNC,
     *     convertQty = 10
     * ))
     *
     * // Convert short position
     * fyers.convertPosition(ConvertPositionParams(
     *     symbol = "NSE:RELIANCE-EQ",
     *     positionSide = PositionSide.SHORT,
     *     convertFrom = ProductType.MARGIN,
     *     convertTo = ProductType.INTRADAY,
     *     convertQty = 5
     * ))
     * ```
     *
     * @param params Conversion parameters (symbol, side, from/to product types, quantity)
     * @throws FyersApiException if API call fails or conversion not allowed
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Positions/paths/~1api~1v3~1positions/put">API Docs</a>
     */
    fun convertPosition(params: ConvertPositionParams) =
        executeConvertPosition(apiClient, params)

    /**
     * Cancels all pending orders for positions matching filter criteria.
     *
     * Useful for quickly canceling all pending orders in a specific segment
     * or for a specific product type without fetching and canceling each order individually.
     *
     * Example:
     * ```kotlin
     * // Cancel all pending equity intraday orders
     * fyers.cancelPendingOrders(CancelPendingOrdersParams(
     *     segment = Segment.EQUITY,
     *     productType = ProductType.INTRADAY,
     *     side = PositionSide.LONG
     * ))
     *
     * // Cancel all pending F&O orders
     * fyers.cancelPendingOrders(CancelPendingOrdersParams(
     *     segment = Segment.FNO
     * ))
     * ```
     *
     * @param params Cancellation filter parameters (segment, productType, side)
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Orders/paths/~1api~1v3~1orders/delete">API Docs</a>
     */
    fun cancelPendingOrders(params: CancelPendingOrdersParams) =
        executeCancelPendingOrders(apiClient, params)

    // ==================== Portfolio ====================

    /**
     * Gets holdings (portfolio).
     *
     * Example:
     * ```kotlin
     * val holdings = fyers.getHoldings()
     * holdings.holdings.forEach { holding ->
     *     println("${holding.symbol}: ${holding.quantity} shares")
     * }
     * ```
     *
     * @return [HoldingsData] containing holdings and overall summary
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Portfolio/paths/~1api~1v3~1holdings/get">API Docs</a>
     */
    fun getHoldings(): HoldingsData = executeGetHoldings(apiClient)

    // ==================== Data ====================

    /**
     * Gets historical candle data.
     *
     * Example:
     * ```kotlin
     * val candles = fyers.getHistory(HistoryParams(
     *     symbol = "NSE:SBIN-EQ",
     *     resolution = Resolution.DAY,
     *     dateFormat = DateFormat.EPOCH,
     *     rangeFrom = "1609459200",
     *     rangeTo = "1640995200"
     * ))
     * candles.forEach { candle ->
     *     println("Open: ${candle.open}, High: ${candle.high}, Low: ${candle.low}, Close: ${candle.close}")
     * }
     * ```
     *
     * @param params History parameters
     * @return List of [Candle] objects with timestamp, OHLCV, and optionally open interest
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Data/paths/~1data~1history/get">API Docs</a>
     */
    fun getHistory(params: HistoryParams): List<Candle> =
        executeGetHistory(apiClient, params)

    /**
     * Gets real-time quotes for symbols.
     *
     * Example:
     * ```kotlin
     * val quotes = fyers.getQuotes(listOf("NSE:SBIN-EQ", "NSE:RELIANCE-EQ"))
     * quotes.forEach { quote ->
     *     println("${quote.name}: LTP=${quote.values?.lastPrice}")
     * }
     * ```
     *
     * @param symbols List of symbols in Fyers format
     * @return List of [QuoteItem] quotes
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Data/paths/~1data~1quotes/get">API Docs</a>
     */
    fun getQuotes(symbols: List<String>): List<QuoteItem> =
        executeGetQuotes(apiClient, symbols)

    /**
     * Gets market depth (Level 2) data.
     *
     * Example:
     * ```kotlin
     * val depth = fyers.getMarketDepth(MarketDepthParams(
     *     symbol = "NSE:SBIN-EQ",
     *     ohlcvFlag = 1
     * ))
     * depth.forEach { (symbol, data) ->
     *     println("$symbol: ${data.bids}, ${data.asks}")
     * }
     * ```
     *
     * @param params Market depth parameters
     * @return Map of symbol to [MarketDepthData]
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Data/paths/~1data~1depth/get">API Docs</a>
     */
    fun getMarketDepth(params: MarketDepthParams): Map<String, MarketDepthData> =
        executeGetMarketDepth(apiClient, params)

    /**
     * Gets option chain data.
     *
     * Example:
     * ```kotlin
     * val optionChain = fyers.getOptionChain(OptionChainParams(
     *     symbol = "NSE:NIFTY50-INDEX",
     *     strikeCount = 10
     * ))
     * optionChain.optionsChain?.forEach { entry ->
     *     println("Strike: ${entry.strikePrice}, LTP: ${entry.lastPrice}")
     * }
     * ```
     *
     * @param params Option chain parameters
     * @return [OptionChainData] containing option chain entries
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Data/paths/~1data~1options~1chain/get">API Docs</a>
     */
    fun getOptionChain(params: OptionChainParams): OptionChainData =
        executeGetOptionChain(apiClient, params)

    /**
     * Gets market status for all exchanges and segments.
     *
     * Example:
     * ```kotlin
     * val status = fyers.getMarketStatus()
     * status.forEach { item ->
     *     println("${item.exchange}/${item.segment}: ${item.status}")
     * }
     * ```
     *
     * @return List of [MarketStatusItem] status items
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Data/paths/~1data~1marketstatus/get">API Docs</a>
     */
    fun getMarketStatus(): List<MarketStatusItem> =
        executeGetMarketStatus(apiClient)

    /**
     * Gets symbol master data for a specific exchange/segment.
     *
     * Example:
     * ```kotlin
     * val symbols = fyers.getSymbolMaster(SymbolMasterSegment.NSE_CM)
     * symbols.forEach { (symbol, data) ->
     *     println("$symbol: ${data.symDetails}")
     * }
     * ```
     *
     * @param segment The exchange/segment to fetch
     * @return Map of symbol to [SymbolMasterItem]
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Data/paths/~1data~1symbols/get">API Docs</a>
     */
    fun getSymbolMaster(segment: SymbolMasterSegment): Map<String, SymbolMasterItem> =
        executeGetSymbolMaster(apiClient, segment)

    // ==================== Margin ====================

    /**
     * Calculates SPAN margin for F&O positions.
     *
     * Example:
     * ```kotlin
     * val margin = fyers.getSpanMargin(listOf(SpanMarginItem(
     *     symbol = "NSE:NIFTY24JUNFUT",
     *     qty = 50,
     *     side = OrderSide.BUY,
     *     type = OrderType.MARKET,
     *     productType = ProductType.MARGIN
     * )))
     * println("Total margin: ${margin.totalMargin}")
     * ```
     *
     * @param items List of positions/orders to calculate margin for
     * @return [SpanMarginData] containing margin details
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Margin/paths/~1api~1v3~1span_margin/post">API Docs</a>
     */
    fun getSpanMargin(items: List<SpanMarginItem>): SpanMarginData =
        executeGetSpanMargin(apiClient, items)

    /**
     * Calculates margin requirements for multiple orders.
     *
     * Example:
     * ```kotlin
     * val margin = fyers.getMultiOrderMargin(listOf(MultiOrderMarginItem(
     *     symbol = "NSE:SBIN-EQ",
     *     qty = 100,
     *     side = OrderSide.BUY,
     *     type = OrderType.MARKET,
     *     productType = ProductType.INTRADAY
     * )))
     * println("New order margin: ${margin.newOrderMargin}")
     * ```
     *
     * @param items List of orders to calculate margin for
     * @return [MultiOrderMarginData] containing margin details
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Margin/paths/~1api~1v3~1multi_order_margin/post">API Docs</a>
     */
    fun getMultiOrderMargin(items: List<MultiOrderMarginItem>): MultiOrderMarginData =
        executeGetMultiOrderMargin(apiClient, items)

    // ==================== GTT Orders ====================

    /**
     * Places a GTT (Good Till Triggered) order.
     *
     * Example:
     * ```kotlin
     * val orderId = fyers.placeGttOrder(PlaceGttOrderParams(
     *     side = OrderSide.BUY,
     *     symbol = "NSE:SBIN-EQ",
     *     productType = ProductType.CNC,
     *     orderInfo = GttOrderInfo(
     *         leg1 = GttOrderLeg(price = 605.0, triggerPrice = 600.0, qty = 10)
     *     )
     * ))
     * println("GTT Order ID: $orderId")
     * ```
     *
     * @param params GTT order parameters
     * @return GTT order ID string
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/GTT-Orders/paths/~1api~1v3~1gtt~1orders/post">API Docs</a>
     */
    fun placeGttOrder(params: PlaceGttOrderParams): String =
        executePlaceGttOrder(apiClient, params)

    /**
     * Modifies an existing GTT (Good Till Triggered) order.
     *
     * Allows updating trigger price, limit price, quantity, or other parameters
     * of an existing GTT order without canceling and recreating it.
     *
     * Example:
     * ```kotlin
     * // Modify GTT order trigger and limit price
     * val modifiedId = fyers.modifyGttOrder(ModifyGttOrderParams(
     *     id = "gtt-order-123",
     *     side = OrderSide.BUY,
     *     symbol = "NSE:SBIN-EQ",
     *     productType = ProductType.CNC,
     *     orderInfo = GttOrderInfo(
     *         leg1 = GttOrderLeg(price = 610.0, triggerPrice = 605.0, qty = 15)
     *     )
     * ))
     * println("Modified GTT order: $modifiedId")
     * ```
     *
     * @param params GTT modification parameters including id and new order info
     * @return Modified GTT order ID string
     * @throws FyersApiException if API call fails or order not found
     * @see <a href="https://myapi.fyers.in/docsv3#tag/GTT-Orders/paths/~1api~1v3~1gtt~1orders/patch">API Docs</a>
     */
    fun modifyGttOrder(params: ModifyGttOrderParams): String =
        executeModifyGttOrder(apiClient, params)

    /**
     * Cancels an existing GTT (Good Till Triggered) order.
     *
     * Removes the GTT order from the system. Once cancelled, the order will no longer
     * trigger even if the price condition is met.
     *
     * Example:
     * ```kotlin
     * // Cancel a specific GTT order
     * fyers.cancelGttOrder("gtt-order-123")
     * println("GTT order cancelled")
     *
     * // Cancel all GTT orders
     * val gttOrders = fyers.getGttOrders()
     * gttOrders.forEach { order ->
     *     fyers.cancelGttOrder(order.id)
     * }
     * ```
     *
     * @param id The GTT order ID to cancel
     * @return The cancelled GTT order ID
     * @throws FyersApiException if API call fails or order not found
     * @see <a href="https://myapi.fyers.in/docsv3#tag/GTT-Orders/paths/~1api~1v3~1gtt~1orders/delete">API Docs</a>
     */
    fun cancelGttOrder(id: String): String = executeCancelGttOrder(apiClient, id)

    /**
     * Gets all GTT orders (GTT order book).
     *
     * Example:
     * ```kotlin
     * val gttOrders = fyers.getGttOrders()
     * gttOrders.forEach { order ->
     *     println("${order.id}: ${order.symbol} - ${order.status}")
     * }
     * ```
     *
     * @return List of [GttOrderItem] GTT orders
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/GTT-Orders/paths/~1api~1v3~1gtt~1orders/get">API Docs</a>
     */
    fun getGttOrders(): List<GttOrderItem> = executeGetGttOrders(apiClient)

    // ==================== eDIS ====================

    /**
     * Triggers TPIN generation for CDSL/NSDL eDIS authorization.
     *
     * Sends a request to generate TPIN which will be delivered to the user via SMS/email.
     *
     * Example:
     * ```kotlin
     * fyers.generateTpin()
     * println("TPIN request sent. Check SMS/email.")
     * ```
     *
     * @return Empty string on success
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/e-DIS/paths/~1api~1v3~1edis~1tpin/get">API Docs</a>
     */
    fun generateTpin(): String = executeGenerateTpin(apiClient)

    /**
     * Gets eDIS details for holding authorizations.
     *
     * Example:
     * ```kotlin
     * val details = fyers.getEdisDetails()
     * details.forEach { item ->
     *     println("ISIN: ${item.isin}, Status: ${item.status}")
     * }
     * ```
     *
     * @return List of [EdisDetailsItem] eDIS transaction details
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/e-DIS/paths/~1api~1v3~1edis~1details/get">API Docs</a>
     */
    fun getEdisDetails(): List<EdisDetailsItem> = executeGetEdisDetails(apiClient)

    /**
     * Initiates eDIS transaction and returns CDSL authorization form HTML.
     *
     * Example:
     * ```kotlin
     * val cdslForm = fyers.initiateEdis(listOf(
     *     EdisRecord(isinCode = "INE114A01011", qty = "1", symbol = "NSE:SAIL-EQ")
     * ))
     * // Render the HTML form to redirect user to CDSL portal
     * ```
     *
     * @param records List of holdings to authorize
     * @return HTML string containing CDSL authorization form
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/e-DIS/paths/~1api~1v3~1edis~1index/post">API Docs</a>
     */
    fun initiateEdis(records: List<EdisRecord>): String =
        executeInitiateEdis(apiClient, records)

    /**
     * Inquires about eDIS transaction status.
     *
     * Checks the status of an eDIS (electronic Delivery Instruction Slip) transaction
     * to verify if the authorization was successful. Use this after the user completes
     * the CDSL authorization flow.
     *
     * Example:
     * ```kotlin
     * // Check eDIS transaction status
     * val inquiry = fyers.inquireEdis("base64EncodedTransactionId")
     * println("Success count: ${inquiry.successCount}")
     * println("Failed count: ${inquiry.failedCount}")
     * ```
     *
     * @param transactionId Base64 encoded transaction ID
     * @return [EdisInquiryData] with success/failed counts and details
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/e-DIS/paths/~1api~1v3~1edis~1inquire/get">API Docs</a>
     */
    fun inquireEdis(transactionId: String): EdisInquiryData =
        executeInquireEdis(apiClient, transactionId)

    // ==================== WebSocket Clients ====================

    /**
     * Creates a new TBT (Tick-by-Tick) Stream WebSocket client for 50-level market depth.
     *
     * Use this client specifically for 50-level order book depth data via protobuf protocol.
     * For LTP, quotes, and 5-level depth, use [createMarketFeedClient] instead (recommended).
     *
     * The client is automatically tracked and will be closed when [close] is called.
     *
     * Example:
     * ```kotlin
     * val client = fyers.createTbtStreamClient()
     * client.addListener(myListener)
     * client.connect()
     * client.subscribe(listOf("NSE:SBIN-EQ"))
     * ```
     *
     * @param maxReconnectAttempts Maximum reconnection attempts, 1-20 (default: 5)
     * @param autoReconnectEnabled Enable automatic reconnection (default: true)
     * @param autoResubscribeEnabled Enable auto-resubscription after reconnect (default: true)
     * @return New [TbtStreamClient] instance
     * @see createMarketFeedClient For LTP, quotes, and 5-level depth (recommended)
     */
    @JvmOverloads
    fun createTbtStreamClient(
        maxReconnectAttempts: Int = FyersConstants.WEBSOCKET_DEFAULT_MAX_RECONNECT_ATTEMPTS,
        autoReconnectEnabled: Boolean = true,
        autoResubscribeEnabled: Boolean = true
    ): TbtStreamClient {
        require(maxReconnectAttempts in 1..20) { "maxReconnectAttempts must be between 1 and 20" }
        val wsConfig = FyersWebSocketConfig(
            maxReconnectAttempts = maxReconnectAttempts,
            autoReconnectEnabled = autoReconnectEnabled,
            autoResubscribeEnabled = autoResubscribeEnabled
        )
        val client = TbtStreamClient(clientProvider.getWsHttpClient(FyersConstants.WEBSOCKET_PING_INTERVAL_MS), config, wsConfig, apiClient)
        webSocketClients.add(client)
        return client
    }

    /**
     * Creates a new Order Stream WebSocket client.
     *
     * The client automatically subscribes to all update types (orders, trades, positions, general)
     * on connect. Override only the listener callbacks you need - all have empty default implementations.
     *
     * The client is automatically tracked and will be closed when [close] is called.
     *
     * Example:
     * ```kotlin
     * val client = fyers.createOrderStreamClient()
     * client.addListener(object : OrderStreamListener {
     *     override fun onConnected() { println("Connected!") }
     *     override fun onOrderUpdate(order: WsOrderUpdate) { println("Order: ${order.id}") }
     *     override fun onDisconnected(code: Int, reason: String) {}
     *     override fun onError(error: Throwable) { error.printStackTrace() }
     * })
     * client.connect()
     * ```
     *
     * @param maxReconnectAttempts Maximum reconnection attempts, 1-20 (default: 5)
     * @param autoReconnectEnabled Enable automatic reconnection (default: true)
     * @return New [OrderStreamClient] instance
     */
    @JvmOverloads
    fun createOrderStreamClient(
        maxReconnectAttempts: Int = FyersConstants.WEBSOCKET_DEFAULT_MAX_RECONNECT_ATTEMPTS,
        autoReconnectEnabled: Boolean = true
    ): OrderStreamClient {
        require(maxReconnectAttempts in 1..20) { "maxReconnectAttempts must be between 1 and 20" }
        val wsConfig = FyersWebSocketConfig(
            maxReconnectAttempts = maxReconnectAttempts,
            autoReconnectEnabled = autoReconnectEnabled
        )
        val client = OrderStreamClient(clientProvider.getWsHttpClient(FyersConstants.WEBSOCKET_PING_INTERVAL_MS), config, wsConfig)
        webSocketClients.add(client)
        return client
    }

    /**
     * Creates a new HSM Data WebSocket client for real-time market data.
     *
     * **RECOMMENDED** for most market data use cases. Provides real-time market data
     * using Fyers' HSM binary protocol:
     * - Quote updates (LTP, OHLC, volume, bid/ask)
     * - Index updates
     * - 5-level market depth
     *
     * For 50-level depth, use [createTbtStreamClient] instead.
     *
     * The client is automatically tracked and will be closed when [close] is called.
     *
     * Example:
     * ```kotlin
     * val client = fyers.createMarketFeedClient()
     * client.addListener(object : MarketFeedListener {
     *     override fun onConnected() {
     *         client.subscribe(listOf("NSE:SBIN-EQ", "NSE:HDFCBANK-EQ"))  // Quotes (default)
     *         client.subscribe(listOf("NSE:SBIN-EQ"), DataType.DEPTH)    // 5-level depth
     *     }
     *     override fun onQuoteUpdate(update: MarketQuoteUpdate) {
     *         println("${update.symbol}: LTP=${update.ltp}")
     *     }
     *     override fun onIndexUpdate(update: MarketIndexUpdate) {
     *         println("${update.symbol}: ${update.ltp}")
     *     }
     *     override fun onDepthUpdate(update: MarketDepthUpdate) {
     *         println("${update.symbol}: ${update.bids.size} bid levels")
     *     }
     *     override fun onDisconnected(code: Int, reason: String) {}
     *     override fun onError(error: Throwable) { error.printStackTrace() }
     * })
     * client.connect()
     *
     * // Enable lite mode for LTP only (reduced bandwidth)
     * client.setMode(DataMode.LITE)
     * ```
     *
     * @param maxReconnectAttempts Maximum reconnection attempts, 1-20 (default: 5)
     * @param autoReconnectEnabled Enable automatic reconnection (default: true)
     * @param autoResubscribeEnabled Enable auto-resubscription after reconnect (default: true)
     * @return New [MarketFeedClient] instance
     * @see createTbtStreamClient For 50-level depth only
     */
    @JvmOverloads
    fun createMarketFeedClient(
        maxReconnectAttempts: Int = FyersConstants.WEBSOCKET_DEFAULT_MAX_RECONNECT_ATTEMPTS,
        autoReconnectEnabled: Boolean = true,
        autoResubscribeEnabled: Boolean = true
    ): MarketFeedClient {
        require(maxReconnectAttempts in 1..20) { "maxReconnectAttempts must be between 1 and 20" }
        val wsConfig = FyersWebSocketConfig(
            maxReconnectAttempts = maxReconnectAttempts,
            autoReconnectEnabled = autoReconnectEnabled,
            autoResubscribeEnabled = autoResubscribeEnabled
        )
        val client = MarketFeedClient(
            clientProvider.getWsHttpClient(FyersConstants.WEBSOCKET_PING_INTERVAL_MS),
            config,
            wsConfig,
            apiClient
        )
        webSocketClients.add(client)
        return client
    }

    // ==================== Lifecycle ====================

    /**
     * Closes this SDK instance and releases all resources.
     *
     * This method:
     * 1. Closes all WebSocket clients created by this instance
     * 2. Shuts down the HTTP client and connection pool
     *
     * This method is idempotent - calling it multiple times has no additional effect.
     * After calling this method, the SDK instance should not be used for new requests.
     */
    override fun close() {
        webSocketClients.forEach { client ->
            runCatching { client.close() }
        }
        webSocketClients.clear()
        clientProvider.shutdown()
    }

    // ==================== Builder ====================

    /**
     * Builder for creating [Fyers] instances.
     */
    class Builder {
        private var appId: String = ""
        private var accessToken: String = ""
        private var loggingEnabled: Boolean = false
        private var rateLimitRetries: Int = 0

        /**
         * Sets the application ID (required).
         *
         * Provide the app ID without the `-100` suffix. The SDK automatically appends
         * the app type suffix for authentication.
         *
         * Example: Use `"YNQ714JLSH"`, not `"YNQ714JLSH-100"`
         *
         * @param appId Application ID from Fyers (without -100 suffix)
         */
        fun appId(appId: String): Builder = apply {
            this.appId = appId
        }

        /**
         * Sets the OAuth access token (optional at build time).
         */
        fun accessToken(token: String): Builder = apply {
            this.accessToken = token
        }

        /**
         * Enables or disables HTTP request/response logging (default: false).
         */
        fun loggingEnabled(enabled: Boolean): Builder = apply {
            this.loggingEnabled = enabled
        }

        /**
         * Sets the number of automatic retries for rate-limited requests (default: 0).
         */
        fun rateLimitRetries(retries: Int): Builder = apply {
            require(retries in 0..5) { "rateLimitRetries must be between 0 and 5" }
            this.rateLimitRetries = retries
        }

        /**
         * Builds and returns a new [Fyers] instance.
         */
        fun build(): Fyers {
            require(appId.isNotEmpty()) { "appId is required. Use .appId(\"your-app-id\") in the builder." }

            val config = FyersConfig(
                appId = appId,
                accessToken = accessToken,
                loggingEnabled = loggingEnabled,
                rateLimitRetries = rateLimitRetries
            )

            return Fyers(config)
        }
    }

    companion object {
        /**
         * Creates a new builder for configuring a [Fyers] instance.
         *
         * Example:
         * ```kotlin
         * val fyers = Fyers.builder()
         *     .appId("your-app-id")
         *     .accessToken("your-token")
         *     .loggingEnabled(true)
         *     .build()
         *
         * val profile = fyers.getProfile()
         * val orders = fyers.getOrders()
         * ```
         */
        @JvmStatic
        fun builder(): Builder = Builder()
    }
}
