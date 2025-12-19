package io.github.sonicalgo.fyers.config

import io.github.sonicalgo.core.client.HeaderProvider
import io.github.sonicalgo.core.client.HttpClientProvider
import io.github.sonicalgo.fyers.exception.FyersApiException
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

/**
 * Fyers-specific HTTP client provider with endpoint-aware authentication.
 *
 * Extends [HttpClientProvider] to add Fyers-specific interceptor logic:
 * - Skips authentication for auth-exempt endpoints (OTP, PIN verification)
 * - Uses Bearer token for token exchange endpoint
 * - Uses appId-100:accessToken format for all other endpoints (100 is the web app type)
 *
 * @property config Fyers SDK configuration
 * @property headerProvider Provider for base headers (not used for auth in this implementation)
 * @property shutdownTimeoutSeconds Timeout for graceful shutdown
 */
internal class FyersHttpClientProvider(
    private val config: FyersConfig,
    headerProvider: HeaderProvider,
    shutdownTimeoutSeconds: Long = FyersConstants.SHUTDOWN_TIMEOUT_SECONDS
) : HttpClientProvider(config, headerProvider, shutdownTimeoutSeconds) {

    /**
     * Builds the HTTP client with Fyers-specific endpoint-aware authentication.
     *
     * Token selection logic:
     * - For auth-exempt endpoints: No authorization header added
     * - For bearer token endpoints: Uses Bearer token from config.accessToken
     * - For all other requests: Uses appId-100:accessToken format
     *
     * @see FyersConstants.AUTH_EXEMPT_ENDPOINTS
     * @see FyersConstants.BEARER_TOKEN_ENDPOINTS
     */
    override fun buildHttpClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(config.connectTimeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(config.readTimeoutMs, TimeUnit.MILLISECONDS)
            .writeTimeout(config.writeTimeoutMs, TimeUnit.MILLISECONDS)
            .addInterceptor { chain ->
                val request = chain.request()
                val endpoint = request.url.encodedPath

                // Skip auth logic if Authorization header is already present (e.g., from authOverride)
                val hasAuthHeader = request.header("Authorization") != null

                // Check if this endpoint is auth-exempt (OTP, PIN verification)
                val isAuthExempt = FyersConstants.AUTH_EXEMPT_ENDPOINTS.any {
                    endpoint.endsWith(it)
                }

                // Check if this endpoint uses Bearer token
                val isBearerToken = FyersConstants.BEARER_TOKEN_ENDPOINTS.any {
                    endpoint.endsWith(it)
                }

                val requestBuilder = request.newBuilder()
                    .addHeader("Accept", "application/json")

                when {
                    hasAuthHeader || isAuthExempt -> {
                        // Auth already provided or not needed - skip adding auth header
                    }
                    isBearerToken -> {
                        // Use Bearer token from config.accessToken
                        val accessToken = config.accessToken
                        if (accessToken.isNotBlank()) {
                            requestBuilder.addHeader("Authorization", "Bearer $accessToken")
                        }
                    }
                    else -> {
                        // Standard Fyers auth: appId-100:accessToken
                        val appId = config.appId
                        val accessToken = config.accessToken

                        if (appId.isBlank()) {
                            throw FyersApiException(
                                message = "App ID not set. Use Fyers.builder().appId(...) or call fyers.setAppId(appId) before making API calls.",
                                httpStatusCode = 0
                            )
                        }

                        if (accessToken.isBlank()) {
                            throw FyersApiException(
                                message = "Access token not set. Call fyers.login() or fyers.setAccessToken(token) before making API calls.",
                                httpStatusCode = 0
                            )
                        }

                        // Format: appId-100:accessToken (100 is the app type for web apps)
                        requestBuilder.addHeader("Authorization", "$appId-${FyersConstants.APP_TYPE_WEB}:$accessToken")
                    }
                }

                chain.proceed(requestBuilder.build())
            }

        // Add logging interceptor if enabled
        if (config.loggingEnabled) {
            val loggingInterceptor = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }
            builder.addInterceptor(loggingInterceptor)
        }

        return builder.build()
    }
}
