package io.github.sonicalgo.fyers.websocket.marketFeed.hsm

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.*

/**
 * HSM binary protocol implementation.
 *
 * Handles building and parsing binary messages for the HSM WebSocket protocol.
 * Based on Fyers Python SDK's data_ws.py implementation.
 */
internal object HsmProtocol {

    // Request types (ReqType in Python SDK)
    const val REQ_AUTH = 1
    const val REQ_ACK = 3
    const val REQ_SUBSCRIBE = 4
    const val REQ_UNSUBSCRIBE = 5
    const val REQ_SET_MODE = 12

    // Response types
    const val RESP_AUTH = 1
    const val RESP_SUBSCRIBE = 4
    const val RESP_UNSUBSCRIBE = 5
    const val RESP_DATA_FEED = 6
    const val RESP_CHANNEL_PAUSE = 7
    const val RESP_CHANNEL_RESUME = 8
    const val RESP_MODE = 12

    // Data feed types
    const val DATA_TYPE_SNAPSHOT = 83       // 'S' - Initial snapshot
    const val DATA_TYPE_UPDATE = 85         // 'U' - Update
    const val DATA_TYPE_LITE = 76           // 'L' - Lite mode update

    // Mode values
    const val MODE_LITE_VALUE = 76          // 'L' in ASCII
    const val MODE_FULL_VALUE = 70          // 'F' in ASCII

    // Token prefixes for subscription
    const val PREFIX_SCRIP_FEED = "sf"      // Scrip feed (quotes)
    const val PREFIX_DEPTH = "dp"           // Depth feed
    const val PREFIX_INDEX = "if"           // Index feed

    const val DEFAULT_CHANNEL = 11

    // SDK source identifier
    private const val SOURCE = "KotlinSDK-1.0.0"
    private const val MODE = "P"  // Production mode

    /**
     * Extracts hsm_key from JWT access token.
     *
     * The JWT payload contains "hsm_key" field used for HSM authentication.
     *
     * @param accessToken JWT access token from Fyers
     * @return HSM key string
     * @throws IllegalArgumentException if token format is invalid
     * @throws IllegalStateException if hsm_key not found in token
     */
    fun extractHsmKey(accessToken: String): String {
        // JWT format: header.payload.signature
        val parts = accessToken.split(".")
        require(parts.size >= 2) { "Invalid JWT format: expected 3 parts separated by '.'" }

        // Decode base64url payload
        val payload = try {
            val paddedPayload = parts[1].padEnd((parts[1].length + 3) / 4 * 4, '=')
            String(Base64.getUrlDecoder().decode(paddedPayload))
        } catch (e: Exception) {
            throw IllegalArgumentException("Failed to decode JWT payload: ${e.message}")
        }

        // Extract hsm_key from JSON payload
        val hsmKeyRegex = """"hsm_key"\s*:\s*"([^"]+)"""".toRegex()
        val match = hsmKeyRegex.find(payload)
            ?: throw IllegalStateException("hsm_key not found in JWT payload")

        return match.groupValues[1]
    }

    /**
     * Builds authentication message.
     *
     * Binary format:
     * - 2 bytes: total length (big-endian)
     * - 1 byte: request type (1)
     * - 1 byte: field count (4)
     * - Fields: id(1B) + length(2B) + data
     *   - Field 1: HSM token
     *   - Field 2: Mode ("P")
     *   - Field 3: Always 1
     *   - Field 4: Source identifier
     *
     * @param hsmKey HSM key extracted from JWT
     * @return Binary auth message
     */
    fun buildAuthMessage(hsmKey: String): ByteArray {
        val hsmKeyBytes = hsmKey.toByteArray(Charsets.UTF_8)
        val modeBytes = MODE.toByteArray(Charsets.UTF_8)
        val sourceBytes = SOURCE.toByteArray(Charsets.UTF_8)

        // Calculate total buffer size
        // 2B header + 1B reqType + 1B fieldCount
        // + Field1: 1B id + 2B len + hsmKey
        // + Field2: 1B id + 2B len + 1B mode
        // + Field3: 1B id + 2B len + 1B (value=1)
        // + Field4: 1B id + 2B len + source
        val bufferSize = 2 + 1 + 1 +
            (1 + 2 + hsmKeyBytes.size) +
            (1 + 2 + modeBytes.size) +
            (1 + 2 + 1) +
            (1 + 2 + sourceBytes.size)

        val buffer = ByteBuffer.allocate(bufferSize).order(ByteOrder.BIG_ENDIAN)

        // Header: length (excluding header itself)
        buffer.putShort((bufferSize - 2).toShort())

        // Request type and field count
        buffer.put(REQ_AUTH.toByte())
        buffer.put(4.toByte())

        // Field 1: HSM token
        buffer.put(1.toByte())
        buffer.putShort(hsmKeyBytes.size.toShort())
        buffer.put(hsmKeyBytes)

        // Field 2: Mode
        buffer.put(2.toByte())
        buffer.putShort(modeBytes.size.toShort())
        buffer.put(modeBytes)

        // Field 3: Always 1
        buffer.put(3.toByte())
        buffer.putShort(1.toShort())
        buffer.put(1.toByte())

        // Field 4: Source
        buffer.put(4.toByte())
        buffer.putShort(sourceBytes.size.toShort())
        buffer.put(sourceBytes)

        return buffer.array()
    }

    /**
     * Builds mode setting message (lite vs full).
     *
     * @param liteMode true for LTP only, false for full OHLC+depth
     * @param channel Channel number (default 11)
     * @return Binary mode message
     */
    fun buildModeMessage(liteMode: Boolean, channel: Int = DEFAULT_CHANNEL): ByteArray {
        require(channel in 0..63) { "Channel must be between 0 and 63, got: $channel" }

        // Buffer size: 2B header + 1B reqType + 1B fieldCount + (1+2+8) field1 + (1+2+1) field2 = 19 bytes
        val buffer = ByteBuffer.allocate(19).order(ByteOrder.BIG_ENDIAN)

        // Header placeholder (will be set at end)
        buffer.putShort(0)

        // Request type
        buffer.put(REQ_SET_MODE.toByte())

        // Field count
        buffer.put(2.toByte())

        // Field 1: Channel bits (8 bytes)
        buffer.put(1.toByte())
        buffer.putShort(8.toShort())
        val channelBits = 1L shl channel
        buffer.putLong(channelBits)

        // Field 2: Mode value (1 byte)
        buffer.put(2.toByte())
        buffer.putShort(1.toShort())
        buffer.put(if (liteMode) MODE_LITE_VALUE.toByte() else MODE_FULL_VALUE.toByte())

        // Set actual length in header
        val array = buffer.array()
        val actualSize = buffer.position()
        val trimmed = array.copyOf(actualSize)

        // Note: Length in header is not used for mode message in Python SDK
        return trimmed
    }

    /**
     * Builds subscription message.
     *
     * @param hsmTokens List of HSM tokens (e.g., "sf|nse_cm|1594")
     * @param channel Channel number for subscription
     * @return Binary subscription message
     */
    fun buildSubscriptionMessage(hsmTokens: List<String>, channel: Int = DEFAULT_CHANNEL): ByteArray {
        return buildSubUnsubMessage(hsmTokens, channel, subscribe = true)
    }

    /**
     * Builds unsubscription message.
     *
     * @param hsmTokens List of HSM tokens to unsubscribe
     * @param channel Channel number
     * @return Binary unsubscription message
     */
    fun buildUnsubscriptionMessage(hsmTokens: List<String>, channel: Int = DEFAULT_CHANNEL): ByteArray {
        return buildSubUnsubMessage(hsmTokens, channel, subscribe = false)
    }

    /**
     * Builds subscription or unsubscription message.
     */
    private fun buildSubUnsubMessage(
        hsmTokens: List<String>,
        channel: Int,
        subscribe: Boolean
    ): ByteArray {
        // Build scrips data: 2B count + (1B len + token bytes) for each
        val scripsBuffer = ByteBuffer.allocate(2 + hsmTokens.sumOf { 1 + it.length })
            .order(ByteOrder.BIG_ENDIAN)

        // Number of scrips (2 bytes big-endian)
        scripsBuffer.putShort(hsmTokens.size.toShort())

        // Each scrip: 1 byte length + token bytes
        hsmTokens.forEach { token ->
            val tokenBytes = token.toByteArray(Charsets.US_ASCII)
            scripsBuffer.put(tokenBytes.size.toByte())
            scripsBuffer.put(tokenBytes)
        }

        val scripsData = scripsBuffer.array()

        // Build full message
        // 2B length + 1B reqType + 1B fieldCount
        // + Field1: 1B id + 2B len + scripsData
        // + Field2: 1B id + 2B len + 1B channel
        val bufferSize = 2 + 1 + 1 + (1 + 2 + scripsData.size) + (1 + 2 + 1)
        val buffer = ByteBuffer.allocate(bufferSize).order(ByteOrder.BIG_ENDIAN)

        // Header
        buffer.putShort((bufferSize - 2 + 18).toShort())  // Python SDK adds 18 for access_token + source

        // Request type
        buffer.put((if (subscribe) REQ_SUBSCRIBE else REQ_UNSUBSCRIBE).toByte())

        // Field count
        buffer.put(2.toByte())

        // Field 1: Scrips data
        buffer.put(1.toByte())
        buffer.putShort(scripsData.size.toShort())
        buffer.put(scripsData)

        // Field 2: Channel
        buffer.put(2.toByte())
        buffer.putShort(1.toShort())
        buffer.put(channel.toByte())

        return buffer.array()
    }

    /**
     * Builds acknowledgement message.
     *
     * @param messageNumber Message number to acknowledge
     * @return Binary ack message
     */
    fun buildAckMessage(messageNumber: Int): ByteArray {
        val buffer = ByteBuffer.allocate(11).order(ByteOrder.BIG_ENDIAN)

        // Header: length (9 bytes after header)
        buffer.putShort(9.toShort())

        // Request type
        buffer.put(REQ_ACK.toByte())

        // Field count
        buffer.put(1.toByte())

        // Field 1: Message number
        buffer.put(1.toByte())
        buffer.putShort(4.toShort())
        buffer.putInt(messageNumber)

        return buffer.array()
    }

    /**
     * Gets response type from binary message.
     *
     * @param data Binary message
     * @return Response type code
     */
    fun getResponseType(data: ByteArray): Int {
        if (data.size < 3) return -1
        return data[2].toInt() and 0xFF
    }
}
