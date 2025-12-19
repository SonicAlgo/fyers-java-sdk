package io.github.sonicalgo.fyers.validation

/**
 * Validation utilities for Fyers API request parameters.
 *
 * Contains validation for symbols, order IDs, quantities, and list sizes.
 * Note: Most parameters use type-safe enums (OrderType, ProductType, etc.)
 * which provide compile-time safety instead of runtime validation.
 */
internal object Validators {

    /**
     * Pattern for basic symbol validation.
     * Format: EXCHANGE:SYMBOL (e.g., NSE:SBIN-EQ, BSE:RELIANCE-EQ, MCX:GOLD24AUGFUT)
     */
    private val SYMBOL_PATTERN = Regex("^(NSE|BSE|MCX):[A-Z0-9&\\-]+$", RegexOption.IGNORE_CASE)

    /**
     * Pattern for order IDs (including GTT orders).
     * Alphanumeric format.
     */
    private val ORDER_ID_PATTERN = Regex("^[a-zA-Z0-9]+$")

    /**
     * Validates a Fyers symbol format.
     *
     * @param symbol The symbol to validate (e.g., "NSE:SBIN-EQ")
     * @param fieldName The field name for error messages
     * @throws IllegalArgumentException if the symbol format is invalid
     */
    fun validateSymbol(symbol: String, fieldName: String = "symbol") {
        require(symbol.isNotBlank()) { "$fieldName cannot be empty" }
        require(SYMBOL_PATTERN.matches(symbol)) {
            "Invalid $fieldName format. Expected: EXCHANGE:SYMBOL (e.g., NSE:SBIN-EQ)"
        }
    }

    /**
     * Validates an order ID format.
     *
     * @param orderId The order ID to validate
     * @param fieldName The field name for error messages
     * @throws IllegalArgumentException if the order ID format is invalid
     */
    fun validateOrderId(orderId: String, fieldName: String = "orderId") {
        require(orderId.isNotBlank()) { "$fieldName cannot be empty" }
        require(ORDER_ID_PATTERN.matches(orderId)) {
            "Invalid $fieldName format. Expected alphanumeric"
        }
    }

    /**
     * Validates a GTT order ID format.
     *
     * @param id The GTT order ID to validate
     * @param fieldName The field name for error messages
     * @throws IllegalArgumentException if the format is invalid
     */
    fun validateGttOrderId(id: String, fieldName: String = "gttOrderId") {
        require(id.isNotBlank()) { "$fieldName cannot be empty" }
        require(ORDER_ID_PATTERN.matches(id)) {
            "Invalid $fieldName format. Expected alphanumeric"
        }
    }

    /**
     * Validates that a quantity is positive.
     *
     * @param qty The quantity to validate
     * @param fieldName The field name for error messages
     * @throws IllegalArgumentException if quantity is not positive
     */
    fun validateQuantity(qty: Int, fieldName: String = "quantity") {
        require(qty > 0) { "$fieldName must be greater than 0" }
    }

    /**
     * Validates that a list size is within allowed bounds.
     *
     * @param list The list to validate
     * @param maxSize Maximum allowed size
     * @param operation Name of the operation for error messages
     * @throws IllegalArgumentException if list is empty or exceeds maxSize
     */
    fun validateListSize(list: List<*>, maxSize: Int, operation: String) {
        require(list.isNotEmpty()) { "$operation requires at least one item" }
        require(list.size <= maxSize) {
            "$operation supports maximum $maxSize items, got ${list.size}"
        }
    }
}
