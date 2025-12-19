package io.github.sonicalgo.fyers.config

import com.fasterxml.jackson.core.type.TypeReference
import io.github.sonicalgo.core.client.HttpClient
import io.github.sonicalgo.core.exception.SdkException
import io.github.sonicalgo.fyers.exception.FyersApiException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * HTTP client for making API requests to Fyers.
 *
 * Extends [HttpClient] with Fyers-specific error handling.
 *
 * @property config The configuration for this SDK instance
 * @property clientProvider The HTTP client provider for this SDK instance
 */
internal class ApiClient(
    fyersConfig: FyersConfig,
    private val fyersClientProvider: FyersHttpClientProvider
) : HttpClient(
    baseUrl = FyersConstants.BASE_URL_V3,
    config = fyersConfig,
    clientProvider = fyersClientProvider
) {

    /**
     * Handles API error responses by throwing [FyersApiException].
     */
    override fun handleError(responseBody: String, statusCode: Int): Nothing {
        throw FyersApiException(responseBody, statusCode)
    }

    /**
     * Creates a network exception as [FyersApiException].
     */
    override fun createNetworkException(e: Exception): SdkException {
        return FyersApiException("Network error: ${e.message}", null, e)
    }

    /**
     * Makes a POST request that accepts 3xx redirect responses as success.
     * Used for token endpoint which returns 308 with the redirect URL containing auth_code.
     *
     * @param T Response type
     * @param endpoint API endpoint path
     * @param body Request body object
     * @param overrideBaseUrl Optional override for base URL
     * @param authOverride Optional authorization header value to use instead of config.accessToken.
     *                     This enables thread-safe requests without modifying shared config.
     * @return Parsed response of type T
     * @throws FyersApiException if the request fails (4xx/5xx)
     */
    inline fun <reified T> postAllowRedirect(
        endpoint: String,
        body: Any? = null,
        overrideBaseUrl: String? = null,
        authOverride: String? = null
    ): T {
        val url = overrideBaseUrl ?: FyersConstants.BASE_URL_V3
        val jsonBody = body?.let { objectMapper.writeValueAsString(it) } ?: ""
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val requestBody = jsonBody.toRequestBody(mediaType)

        val requestBuilder = Request.Builder()
            .url("$url$endpoint")
            .addHeader("Content-Type", "application/json")
            .post(requestBody)

        // Add auth override if provided (bypasses interceptor's auth logic)
        if (authOverride != null) {
            requestBuilder.addHeader("Authorization", authOverride)
        }

        return executeAllowRedirect(requestBuilder.build(), object : TypeReference<T>() {})
    }

    /**
     * Executes request treating 2xx and 3xx as success.
     */
    fun <T> executeAllowRedirect(request: Request, typeRef: TypeReference<T>): T {
        try {
            val response = fyersClientProvider.httpClient.newCall(request).execute()
            response.use {
                val responseBody = it.body.string()

                // Accept 2xx and 3xx as success
                if (it.code in 200..399) {
                    return objectMapper.readValue(responseBody, typeRef)
                }

                handleError(responseBody, it.code)
            }
        } catch (e: SdkException) {
            throw e
        } catch (e: Exception) {
            throw createNetworkException(e)
        }
    }

    /**
     * Makes a GET request to an arbitrary URL without authentication.
     * Used for public endpoints like symbol master files.
     *
     * @param T Response type
     * @param url Full URL to fetch
     * @return Parsed response of type T
     * @throws FyersApiException if the request fails
     */
    inline fun <reified T> getFromUrl(url: String): T {
        val request = Request.Builder()
            .url(url)
            .get()
            .build()

        try {
            val response = fyersClientProvider.httpClient.newCall(request).execute()
            response.use {
                val responseBody = it.body.string()

                if (it.isSuccessful) {
                    return objectMapper.readValue(responseBody, object : TypeReference<T>() {})
                }

                handleError(responseBody, it.code)
            }
        } catch (e: SdkException) {
            throw e
        } catch (e: Exception) {
            throw createNetworkException(e)
        }
    }
}
