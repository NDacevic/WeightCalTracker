package dev.nebojsadacevic.weightcaltracker.domain

import java.math.BigDecimal
import java.math.RoundingMode

sealed interface FieldValue {
    data object Empty : FieldValue

    data class Invalid(val message: String) : FieldValue

    /** The result as a whole number of the field's smallest step, e.g. tenths of a kg. */
    data class Valid(val steps: Int) : FieldValue
}

/** The rules for each kind of number the app accepts. */
enum class NumberField(
    val decimals: Int,
    private val min: Int,
    private val max: Int,
    val unit: String,
) {
    WEIGHT(decimals = 1, min = 1, max = 500, unit = "kg"),
    BODY_FAT(decimals = 1, min = 1, max = 75, unit = "%"),
    CALORIES(decimals = 0, min = 0, max = 50_000, unit = "kcal");

    /** Whether [value] is within this field's limits. */
    operator fun contains(value: BigDecimal): Boolean = value >= BigDecimal(min) && value <= BigDecimal(max)

    fun parse(text: String): FieldValue = parseNumber(text, decimals) { value, rounded ->
        when {
            value.signum() < 0 -> "Cannot be negative"
            rounded !in this -> "Must be between $min and $max $unit"
            else -> null
        }
    }
}

/**
 * The steps every number field shares: blank text is [FieldValue.Empty], an unfinished
 * calculation is invalid, and anything else is rounded to [decimals] and handed to [check],
 * with its value before and after rounding. [check] returns why the value is not allowed,
 * or null. A valid value is returned as whole steps, e.g. tenths for one decimal.
 */
internal inline fun parseNumber(
    text: String,
    decimals: Int,
    check: (value: BigDecimal, rounded: BigDecimal) -> String?,
): FieldValue {
    if (text.isBlank()) return FieldValue.Empty
    val value = Expression.evaluate(text) ?: return FieldValue.Invalid("Not a complete calculation")
    val rounded = value.setScale(decimals, RoundingMode.HALF_UP)
    check(value, rounded)?.let { return FieldValue.Invalid(it) }
    return FieldValue.Valid(rounded.movePointRight(decimals).intValueExact())
}
