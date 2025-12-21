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
 * val authUrl = fyers.getAuthorizationUrl(redirectUri = "https://yourapp.com/callback")
 * // Redirect user to authUrl
 *
 * // Step 2: Exchange code for token (in callback handler)
 * val tokenData = fyers.validateAuthCode(
 *     appSecret = "your-app-secret",
 *     code = "authorization-code"
 * )
 *
 * // Step 3: Set the access token
 * fyers.setAccessToken(tokenData.accessToken!!)
 * ```
 *
 * ## Placing Orders
 *
 * ```kotlin
 * val params = PlaceOrderParams {
 *     symbol = "NSE:SBIN-EQ"
 *     qty = 1
 *     type = OrderType.MARKET
 *     side = OrderSide.BUY
 *     productType = ProductType.INTRADAY
 *     validity = OrderValidity.DAY
 * }
 * val orderId = fyers.placeOrder(params)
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
     * val authUrl = fyers.getAuthorizationUrl(
     *     redirectUri = "https://yourapp.com/callback",
     *     state = "random-state-for-csrf-protection"
     * )
     * // Redirect user to authUrl
     * ```
     *
     * @param redirectUri The callback URL where user will be redirected after authorization
     * @param state Optional state parameter for CSRF protection
     * @param responseType Response type (default: "code")
     * @param scope OAuth scope (default: "openid")
     * @return The authorization URL to redirect the user to
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Authorization-v3">API Docs</a>
     */
    @JvmOverloads
    fun getAuthorizationUrl(
        redirectUri: String,
        state: String? = null,
        responseType: String = "code",
        scope: String = "openid"
    ): String = executeGetAuthorizationUrl(config, redirectUri, state, responseType, scope)

    /**
     * Exchanges an authorization code for access token.
     *
     * Example:
     * ```kotlin
     * val tokenData = fyers.validateAuthCode(
     *     appSecret = "your-app-secret",
     *     code = "authorization-code"
     * )
     * fyers.setAccessToken(tokenData.accessToken!!)
     * ```
     *
     * @param appSecret The application secret (from Fyers dashboard)
     * @param code The authorization code received from the callback
     * @return [TokenData] containing access token and refresh token
     * @throws FyersApiException if API call fails or invalid code
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Authorization-v3/paths/~1api~1v3~1validate-authcode/post">API Docs</a>
     */
    fun validateAuthCode(appSecret: String, code: String): TokenData =
        executeValidateAuthCode(apiClient, config, appSecret, code)

    /**
     * Refreshes access token using refresh token.
     *
     * Example:
     * ```kotlin
     * val newAccessToken = fyers.validateRefreshToken(
     *     appSecret = "your-app-secret",
     *     refreshToken = "your-refresh-token",
     *     pin = "1234"
     * )
     * fyers.setAccessToken(newAccessToken)
     * ```
     *
     * @param appSecret The application secret (from Fyers dashboard)
     * @param refreshToken The refresh token previously obtained from validateAuthCode
     * @param pin The user's 4-digit PIN
     * @return New access token string
     * @throws FyersApiException if API call fails or invalid token
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Authorization-v3/paths/~1api~1v3~1validate-refresh-token/post">API Docs</a>
     */
    fun validateRefreshToken(appSecret: String, refreshToken: String, pin: String): String =
        executeValidateRefreshToken(apiClient, config, appSecret, refreshToken, pin)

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
     * **Kotlin:**
     * ```kotlin
     * val tokenData = fyers.login(
     *     clientId = "FY12345",
     *     totpSecret = "your-totp-secret",
     *     pin = "1234",
     *     appSecret = "your-app-secret",
     *     redirectUri = "https://yourapp.com/callback"
     * )
     * // Access token is auto-configured - ready to use!
     * val profile = fyers.getProfile()
     * ```
     *
     * **Java:**
     * ```java
     * TokenData tokenData = fyers.login(
     *     "FY12345",
     *     "your-totp-secret",
     *     "1234",
     *     "your-app-secret",
     *     "https://yourapp.com/callback"
     * );
     * ```
     *
     * @param clientId The Fyers client ID (e.g., "FY12345")
     * @param totpSecret The Base32 encoded TOTP secret from authenticator setup
     * @param pin The PIN for Fyers account
     * @param appSecret The application secret (from Fyers dashboard)
     * @param redirectUri The callback URL configured in the app
     * @return [TokenData] containing access token and refresh token
     * @throws FyersApiException if login fails
     */
    fun login(
        clientId: String,
        totpSecret: String,
        pin: String,
        appSecret: String,
        redirectUri: String
    ): TokenData = executeLogin(apiClient, config, clientId, totpSecret, pin, appSecret, redirectUri)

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
     * **Kotlin:**
     * ```kotlin
     * val params = PlaceOrderParams {
     *     symbol = "NSE:SBIN-EQ"
     *     qty = 1
     *     type = OrderType.MARKET
     *     side = OrderSide.BUY
     *     productType = ProductType.INTRADAY
     *     validity = OrderValidity.DAY
     * }
     * val orderId = fyers.placeOrder(params)
     * ```
     *
     * **Java:**
     * ```java
     * PlaceOrderParams params = new PlaceOrderParamsBuilder()
     *     .symbol("NSE:SBIN-EQ")
     *     .qty(1)
     *     .type(OrderType.MARKET)
     *     .side(OrderSide.BUY)
     *     .productType(ProductType.INTRADAY)
     *     .validity(OrderValidity.DAY)
     *     .build();
     *
     * String orderId = fyers.placeOrder(params);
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
     * **Kotlin:**
     * ```kotlin
     * val orders = listOf(
     *     PlaceOrderParams { symbol = "NSE:SBIN-EQ"; qty = 1; type = OrderType.MARKET; side = OrderSide.BUY; productType = ProductType.INTRADAY; validity = OrderValidity.DAY },
     *     PlaceOrderParams { symbol = "NSE:RELIANCE-EQ"; qty = 2; type = OrderType.MARKET; side = OrderSide.BUY; productType = ProductType.INTRADAY; validity = OrderValidity.DAY }
     * )
     * val results = fyers.placeMultiOrder(orders)
     * ```
     *
     * **Java:**
     * ```java
     * List<PlaceOrderParams> orders = Arrays.asList(
     *     new PlaceOrderParamsBuilder().symbol("NSE:SBIN-EQ").qty(1).type(OrderType.MARKET).side(OrderSide.BUY).productType(ProductType.INTRADAY).validity(OrderValidity.DAY).build(),
     *     new PlaceOrderParamsBuilder().symbol("NSE:RELIANCE-EQ").qty(2).type(OrderType.MARKET).side(OrderSide.BUY).productType(ProductType.INTRADAY).validity(OrderValidity.DAY).build()
     * );
     *
     * List<MultiOrderResult> results = fyers.placeMultiOrder(orders);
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
     * **Kotlin:**
     * ```kotlin
     * val params = PlaceMultiLegOrderParams {
     *     productType = ProductType.INTRADAY
     *     orderType = MultiLegOrderType.TWO_LEG
     *     legs = MultiLegOrderLegs {
     *         leg1 = MultiLegOrderLeg { symbol = "NSE:NIFTY24JUN22500CE"; side = OrderSide.BUY; qty = 50; type = OrderType.LIMIT; limitPrice = 100.0 }
     *         leg2 = MultiLegOrderLeg { symbol = "NSE:NIFTY24JUN22500PE"; side = OrderSide.SELL; qty = 50; type = OrderType.LIMIT; limitPrice = 100.0 }
     *     }
     * }
     * val orderId = fyers.placeMultiLegOrder(params)
     * ```
     *
     * **Java:**
     * ```java
     * PlaceMultiLegOrderParams params = new PlaceMultiLegOrderParamsBuilder()
     *     .productType(ProductType.INTRADAY)
     *     .orderType(MultiLegOrderType.TWO_LEG)
     *     .legs(new MultiLegOrderLegsBuilder()
     *         .leg1(new MultiLegOrderLegBuilder().symbol("NSE:NIFTY24JUN22500CE").side(OrderSide.BUY).qty(50).type(OrderType.LIMIT).limitPrice(100.0).build())
     *         .leg2(new MultiLegOrderLegBuilder().symbol("NSE:NIFTY24JUN22500PE").side(OrderSide.SELL).qty(50).type(OrderType.LIMIT).limitPrice(100.0).build())
     *         .build())
     *     .build();
     *
     * String orderId = fyers.placeMultiLegOrder(params);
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
     * **Kotlin:**
     * ```kotlin
     * val params = ModifyOrderParams {
     *     id = "order-123"
     *     qty = 2
     *     type = OrderType.LIMIT
     *     limitPrice = 500.0
     * }
     * val orderId = fyers.modifyOrder(params)
     * ```
     *
     * **Java:**
     * ```java
     * ModifyOrderParams params = new ModifyOrderParamsBuilder()
     *     .id("order-123")
     *     .qty(2)
     *     .type(OrderType.LIMIT)
     *     .limitPrice(500.0)
     *     .build();
     *
     * String orderId = fyers.modifyOrder(params);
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
     * **Kotlin:**
     * ```kotlin
     * val orders = listOf(
     *     ModifyOrderParams { id = "order-123"; qty = 15; type = OrderType.LIMIT; limitPrice = 655.0 },
     *     ModifyOrderParams { id = "order-456"; qty = 20; type = OrderType.LIMIT; limitPrice = 700.0 }
     * )
     * val results = fyers.modifyMultiOrder(orders)
     * ```
     *
     * **Java:**
     * ```java
     * List<ModifyOrderParams> orders = Arrays.asList(
     *     new ModifyOrderParamsBuilder().id("order-123").qty(15).type(OrderType.LIMIT).limitPrice(655.0).build(),
     *     new ModifyOrderParamsBuilder().id("order-456").qty(20).type(OrderType.LIMIT).limitPrice(700.0).build()
     * );
     *
     * List<MultiOrderResult> results = fyers.modifyMultiOrder(orders);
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
     * val params = PlaceOrderParams {
     *     symbol = "NSE:SBIN-EQ"
     *     qty = 1
     *     type = OrderType.MARKET
     *     side = OrderSide.BUY
     *     productType = ProductType.INTRADAY
     *     validity = OrderValidity.DAY
     *     orderTag = "my-strategy-1"
     * }
     * fyers.placeOrder(params)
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
     * **Kotlin:**
     * ```kotlin
     * val params = ExitPositionByFilterParams {
     *     segment = listOf(Segment.EQUITY)
     *     productType = listOf(ProductType.INTRADAY)
     *     side = listOf(PositionSide.LONG)
     * }
     * fyers.exitPositionsByFilter(params)
     * ```
     *
     * **Java:**
     * ```java
     * ExitPositionByFilterParams params = new ExitPositionByFilterParamsBuilder()
     *     .segment(List.of(Segment.EQUITY))
     *     .productType(List.of(ProductType.INTRADAY))
     *     .side(List.of(PositionSide.LONG))
     *     .build();
     *
     * fyers.exitPositionsByFilter(params);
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
     * **Kotlin:**
     * ```kotlin
     * val params = ConvertPositionParams {
     *     symbol = "NSE:SBIN-EQ"
     *     positionSide = PositionSide.LONG
     *     convertFrom = ProductType.INTRADAY
     *     convertTo = ProductType.CNC
     *     convertQty = 10
     *     overnight = 0
     * }
     * fyers.convertPosition(params)
     * ```
     *
     * **Java:**
     * ```java
     * ConvertPositionParams params = new ConvertPositionParamsBuilder()
     *     .symbol("NSE:SBIN-EQ")
     *     .positionSide(PositionSide.LONG)
     *     .convertFrom(ProductType.INTRADAY)
     *     .convertTo(ProductType.CNC)
     *     .convertQty(10)
     *     .overnight(0)
     *     .build();
     *
     * fyers.convertPosition(params);
     * ```
     *
     * @param params Conversion parameters (symbol, side, from/to product types, quantity)
     * @throws FyersApiException if API call fails or conversion not allowed
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Positions/paths/~1api~1v3~1positions/put">API Docs</a>
     */
    fun convertPosition(params: ConvertPositionParams) =
        executeConvertPosition(apiClient, params)

    /**
     * Cancels pending orders linked to positions.
     *
     * Useful for quickly canceling pending orders linked to a specific position
     * or all pending orders if no position ID is specified.
     *
     * Example:
     * ```kotlin
     * // Cancel all pending orders
     * fyers.cancelPendingOrders()
     *
     * // Cancel pending orders for a specific position
     * fyers.cancelPendingOrders(positionId = "position-123")
     * ```
     *
     * @param positionId Optional position ID to cancel specific position's pending orders
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Positions/paths/~1api~1v3~1positions/delete">API Docs</a>
     */
    @JvmOverloads
    fun cancelPendingOrders(positionId: String? = null) =
        executeCancelPendingOrders(apiClient, positionId)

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
     * **Kotlin:**
     * ```kotlin
     * val params = HistoryParams {
     *     symbol = "NSE:SBIN-EQ"
     *     resolution = Resolution.DAY
     *     dateFormat = DateFormat.EPOCH
     *     rangeFrom = "1609459200"
     *     rangeTo = "1640995200"
     * }
     * val candles = fyers.getHistory(params)
     * ```
     *
     * **Java:**
     * ```java
     * HistoryParams params = new HistoryParamsBuilder()
     *     .symbol("NSE:SBIN-EQ")
     *     .resolution(Resolution.DAY)
     *     .dateFormat(DateFormat.EPOCH)
     *     .rangeFrom("1609459200")
     *     .rangeTo("1640995200")
     *     .build();
     *
     * List<Candle> candles = fyers.getHistory(params);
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
     * val depth = fyers.getMarketDepth(symbol = "NSE:SBIN-EQ")
     * depth.forEach { (symbol, data) ->
     *     println("$symbol: ${data.bids}, ${data.asks}")
     * }
     * ```
     *
     * @param symbol Symbol in FYERS format (e.g., "NSE:SBIN-EQ")
     * @param includeOhlcv Whether to include OHLCV data in response (default: true)
     * @return Map of symbol to [MarketDepthData]
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Data/paths/~1data~1depth/get">API Docs</a>
     */
    @JvmOverloads
    fun getMarketDepth(symbol: String, includeOhlcv: Boolean = true): Map<String, MarketDepthData> =
        executeGetMarketDepth(apiClient, symbol, includeOhlcv)

    /**
     * Gets option chain data.
     *
     * Example:
     * ```kotlin
     * val optionChain = fyers.getOptionChain(
     *     symbol = "NSE:NIFTY50-INDEX",
     *     strikeCount = 10
     * )
     * optionChain.optionsChain?.forEach { entry ->
     *     println("Strike: ${entry.strikePrice}, LTP: ${entry.lastPrice}")
     * }
     * ```
     *
     * @param symbol Underlying symbol in FYERS format (e.g., "NSE:NIFTY50-INDEX")
     * @param strikeCount Number of strikes above and below ATM to fetch
     * @param timestamp Optional timestamp filter
     * @return [OptionChainData] containing option chain entries
     * @throws FyersApiException if API call fails
     * @see <a href="https://myapi.fyers.in/docsv3#tag/Data/paths/~1data~1options~1chain/get">API Docs</a>
     */
    @JvmOverloads
    fun getOptionChain(symbol: String, strikeCount: Int, timestamp: String? = null): OptionChainData =
        executeGetOptionChain(apiClient, symbol, strikeCount, timestamp)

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
     * **Kotlin:**
     * ```kotlin
     * val items = listOf(SpanMarginItem {
     *     symbol = "NSE:NIFTY24JUNFUT"
     *     qty = 50
     *     side = OrderSide.BUY
     *     type = OrderType.MARKET
     *     productType = ProductType.MARGIN
     * })
     * val margin = fyers.getSpanMargin(items)
     * ```
     *
     * **Java:**
     * ```java
     * List<SpanMarginItem> items = Arrays.asList(
     *     new SpanMarginItemBuilder()
     *         .symbol("NSE:NIFTY24JUNFUT")
     *         .qty(50)
     *         .side(OrderSide.BUY)
     *         .type(OrderType.MARKET)
     *         .productType(ProductType.MARGIN)
     *         .build()
     * );
     *
     * SpanMarginData margin = fyers.getSpanMargin(items);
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
     * **Kotlin:**
     * ```kotlin
     * val items = listOf(MultiOrderMarginItem {
     *     symbol = "NSE:SBIN-EQ"
     *     qty = 100
     *     side = OrderSide.BUY
     *     type = OrderType.MARKET
     *     productType = ProductType.INTRADAY
     * })
     * val margin = fyers.getMultiOrderMargin(items)
     * ```
     *
     * **Java:**
     * ```java
     * List<MultiOrderMarginItem> items = Arrays.asList(
     *     new MultiOrderMarginItemBuilder()
     *         .symbol("NSE:SBIN-EQ")
     *         .qty(100)
     *         .side(OrderSide.BUY)
     *         .type(OrderType.MARKET)
     *         .productType(ProductType.INTRADAY)
     *         .build()
     * );
     *
     * MultiOrderMarginData margin = fyers.getMultiOrderMargin(items);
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
     * **Kotlin:**
     * ```kotlin
     * val params = PlaceGttOrderParams {
     *     side = OrderSide.BUY
     *     symbol = "NSE:SBIN-EQ"
     *     productType = ProductType.CNC
     *     orderInfo = GttOrderInfo {
     *         leg1 = GttOrderLeg { price = 605.0; triggerPrice = 600.0; qty = 10 }
     *     }
     * }
     * val orderId = fyers.placeGttOrder(params)
     * ```
     *
     * **Java:**
     * ```java
     * PlaceGttOrderParams params = new PlaceGttOrderParamsBuilder()
     *     .side(OrderSide.BUY)
     *     .symbol("NSE:SBIN-EQ")
     *     .productType(ProductType.CNC)
     *     .orderInfo(new GttOrderInfoBuilder()
     *         .leg1(new GttOrderLegBuilder().price(605.0).triggerPrice(600.0).qty(10).build())
     *         .build())
     *     .build();
     *
     * String orderId = fyers.placeGttOrder(params);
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
     * **Kotlin:**
     * ```kotlin
     * val params = ModifyGttOrderParams {
     *     id = "gtt-order-123"
     *     orderInfo = GttOrderInfo {
     *         leg1 = GttOrderLeg { price = 610.0; triggerPrice = 605.0; qty = 15 }
     *     }
     * }
     * val modifiedId = fyers.modifyGttOrder(params)
     * ```
     *
     * **Java:**
     * ```java
     * ModifyGttOrderParams params = new ModifyGttOrderParamsBuilder()
     *     .id("gtt-order-123")
     *     .orderInfo(new GttOrderInfoBuilder()
     *         .leg1(new GttOrderLegBuilder().price(610.0).triggerPrice(605.0).qty(15).build())
     *         .build())
     *     .build();
     *
     * String modifiedId = fyers.modifyGttOrder(params);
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
     * **Kotlin:**
     * ```kotlin
     * val records = listOf(EdisRecord {
     *     isinCode = "INE114A01011"
     *     qty = "1"
     *     symbol = "NSE:SAIL-EQ"
     * })
     * val cdslForm = fyers.initiateEdis(records)
     * ```
     *
     * **Java:**
     * ```java
     * List<EdisRecord> records = Arrays.asList(
     *     new EdisRecordBuilder()
     *         .isinCode("INE114A01011")
     *         .qty("1")
     *         .symbol("NSE:SAIL-EQ")
     *         .build()
     * );
     *
     * String cdslForm = fyers.initiateEdis(records);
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
