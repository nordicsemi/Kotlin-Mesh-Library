package no.nordicsemi.kotlin.mesh.core.messages

import kotlin.math.abs

/**
 * A fixed-point decimal number, `unscaled / 10^scale`, such as `Decimal(1234, 2)` for 12.34.
 *
 * Device Property values are raw integers multiplied by a power of ten resolution, so they can be
 * represented exactly without a platform specific decimal type. Two decimals are equal when they
 * represent the same number, that is `Decimal(1234, 2) == Decimal(12340, 3)`.
 *
 * @property unscaled The number without its decimal point.
 * @property scale    Number of digits after the decimal point.
 */
class Decimal(val unscaled: Long, val scale: Int = 0) : Comparable<Decimal> {

    init {
        require(scale in 0..MAX_SCALE) { "Scale must be between 0 and $MAX_SCALE, but was $scale" }
    }

    /** `true` when the number has no fraction. */
    val isWhole: Boolean get() = stripTrailingZeros().scale == 0

    /** Returns -1, 0 or 1 when the number is negative, zero or positive. */
    fun signum(): Int = unscaled.compareTo(0L)

    /** Returns the number without trailing zeros in its fraction, so 1.50 becomes 1.5. */
    fun stripTrailingZeros(): Decimal {
        var u = unscaled
        var s = scale
        while (s > 0 && u % 10 == 0L) {
            u /= 10
            s--
        }
        return Decimal(u, s)
    }

    /**
     * Returns the number with the given scale, rounding halves away from zero when digits are
     * dropped.
     */
    fun roundTo(scale: Int): Decimal {
        require(scale in 0..MAX_SCALE) { "Scale must be between 0 and $MAX_SCALE" }
        return when {
            scale >= this.scale -> Decimal(unscaled * pow10(scale - this.scale), scale)
            else -> {
                val divisor = pow10(this.scale - scale)
                var quotient = unscaled / divisor
                if (abs(unscaled % divisor) * 2 >= divisor) quotient += signum()
                Decimal(quotient, scale)
            }
        }
    }

    operator fun times(other: Decimal) = Decimal(unscaled * other.unscaled, scale + other.scale)

    /**
     * Returns how many times [divisor] fits into the number, dropping the fraction of the result.
     */
    fun quotient(divisor: Decimal): Long {
        require(divisor.unscaled != 0L) { "Division by zero" }
        return unscaled * pow10(divisor.scale) / (divisor.unscaled * pow10(scale))
    }

    /** The number without its fraction. */
    fun toLong(): Long = unscaled / pow10(scale)

    /** The number without its fraction. */
    fun toInt(): Int = toLong().toInt()

    fun toDouble(): Double = unscaled.toDouble() / pow10(scale).toDouble()

    override fun compareTo(other: Decimal): Int {
        val scale = maxOf(scale, other.scale)
        return (unscaled * pow10(scale - this.scale))
            .compareTo(other.unscaled * pow10(scale - other.scale))
    }

    override fun equals(other: Any?) = other is Decimal && compareTo(other) == 0

    override fun hashCode() = stripTrailingZeros().let { 31 * it.unscaled.hashCode() + it.scale }

    /** The number with all its digits and no exponent, such as `-0.005`. */
    fun toPlainString(): String {
        val digits = abs(unscaled).toString().padStart(scale + 1, '0')
        val sign = if (unscaled < 0) "-" else ""
        val whole = digits.substring(0, digits.length - scale)
        return if (scale == 0) "$sign$whole" else "$sign$whole.${digits.substring(whole.length)}"
    }

    override fun toString() = toPlainString()

    companion object {
        private const val MAX_SCALE = 9

        val ZERO = Decimal(0)
        val ONE = Decimal(1)

        /**
         * Parses a number such as `12`, `-0.5` or `+3.25`, or returns `null` when the text is not
         * a number with up to 18 digits.
         */
        fun parse(text: String): Decimal? {
            val sign = if (text.startsWith('-')) -1 else 1
            val unsigned = text.removePrefix("-").removePrefix("+")
            val whole = unsigned.substringBefore('.')
            val fraction = unsigned.substringAfter('.', missingDelimiterValue = "")
            val digits = whole + fraction
            if (digits.isEmpty() || digits.length > 18 || fraction.length > MAX_SCALE ||
                !digits.all { it in '0'..'9' } || unsigned.count { it == '.' } > 1
            ) return null
            return Decimal(sign * digits.toLong(), fraction.length)
        }

        private fun pow10(exponent: Int): Long {
            var result = 1L
            repeat(exponent) { result *= 10 }
            return result
        }
    }
}

/** Parses the text to a [Decimal], or returns `null` when it is not a number. */
fun String.toDecimalOrNull(): Decimal? = Decimal.parse(this)

/** Parses the text to a [Decimal], or throws an [IllegalArgumentException]. */
fun String.toDecimal(): Decimal =
    requireNotNull(Decimal.parse(this)) { "\"$this\" is not a number" }

/** The number as a [Decimal]. */
fun Int.toDecimal() = Decimal(toLong())

/** The number as a [Decimal]. */
fun Long.toDecimal() = Decimal(this)
