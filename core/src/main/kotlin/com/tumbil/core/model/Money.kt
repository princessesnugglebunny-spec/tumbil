package com.tumbil.core.model

import java.math.RoundingMode
import java.util.Locale
import kotlinx.serialization.Serializable

/**
 * An AUD amount stored as integer cents so arithmetic never drifts.
 *
 * All money in Tumbil is [Money]; formatting is always en-AU (`A$1,234.56`).
 */
@Serializable
@JvmInline
value class Money(val cents: Long) : Comparable<Money> {

    /** Returns this amount plus [other]. */
    operator fun plus(other: Money): Money = Money(cents + other.cents)

    /** Returns this amount minus [other]. */
    operator fun minus(other: Money): Money = Money(cents - other.cents)

    /** Returns this amount scaled by [quantity]. */
    operator fun times(quantity: Int): Money = Money(cents * quantity)

    /** Returns this amount scaled by [rate], rounded half-up to the cent. */
    fun scaledBy(rate: Double): Money = Money(Math.round(cents * rate))

    /** Returns this amount negated. */
    fun negate(): Money = Money(-cents)

    /** Returns true when this amount is zero. */
    fun isZero(): Boolean = cents == 0L

    /** Returns the larger of this amount and [other]. */
    fun atLeast(other: Money): Money = if (this >= other) this else other

    override fun compareTo(other: Money): Int = cents.compareTo(other.cents)

    /** Formats the amount as `A$1,234.56` (negative amounts keep the sign). */
    fun aud(): String {
        val negative = cents < 0
        val absolute = Math.abs(cents)
        val dollars = absolute / 100
        val remainder = (absolute % 100).toInt()
        val grouped = String.format(Locale.US, "%,d", dollars)
        val sign = if (negative) "-" else ""
        return "${sign}A$$grouped.${remainder.toString().padStart(2, '0')}"
    }

    /** Formats without symbol or grouping, e.g. `450` or `1234.50`. */
    fun plain(): String {
        val negative = cents < 0
        val absolute = Math.abs(cents)
        val dollars = absolute / 100
        val remainder = absolute % 100
        val text = if (remainder == 0L) {
            dollars.toString()
        } else {
            "$dollars.${remainder.toString().padStart(2, '0')}"
        }
        return if (negative) "-$text" else text
    }

    companion object {
        /** The zero amount. */
        val ZERO: Money = Money(0)

        /** Builds an amount from whole [dollars] and [cents]. */
        fun of(dollars: Long, cents: Int = 0): Money = Money(dollars * 100 + cents)

        /**
         * Parses text such as `A$1,234.56`, `$1234.56`, `1234.56` or `1234`.
         *
         * Returns null when the text holds no number.
         */
        fun parse(text: String): Money? {
            val cleaned = text
                .replace("A$", "", ignoreCase = true)
                .replace("$", "")
                .replace("AUD", "", ignoreCase = true)
                .replace(",", "")
                .trim()
            if (cleaned.isEmpty()) return null
            val value = cleaned.toBigDecimalOrNull() ?: return null
            return Money(value.movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong())
        }
    }
}
