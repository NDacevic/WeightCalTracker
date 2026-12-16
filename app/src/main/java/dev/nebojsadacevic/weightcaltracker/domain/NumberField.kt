package dev.nebojsadacevic.weightcaltracker.domain

import java.math.BigDecimal
import java.math.RoundingMode

sealed interface FieldValue {
    data object Empty : FieldValue

    data class Invalid(val problem: FieldProblem) : FieldValue

    /** The result as a whole number of the field's smallest step, e.g. tenths of a kg. */
    data class Valid(val steps: Int) : FieldValue
}

/** Why a typed value cannot be used. The screens put it into words. */
sealed interface FieldProblem {
    /** Nothing was typed where something is needed. */
    data object Required : FieldProblem

    /** Not a calculation, or one still being typed. */
    data object Incomplete : FieldProblem

    data object Negative : FieldProblem

    /** Outside [min] to [max] of [field]'s unit. */
    data class OutOfRange(val field: NumberField, val min: Int, val max: Int) : FieldProblem

    /** A rate or range under 0.1 kg. */
    data object BelowOneTenthKg : FieldProblem

    /** A rate or range over [kg] kilograms. */
    data class AboveKg(val kg: Int) : FieldProblem
}

/** The rules for each kind of number the app accepts. */
enum class NumberField(
    val decimals: Int,
    private val min: Int,
    private val max: Int,
) {
    WEIGHT(decimals = 1, min = 1, max = 500),
    BODY_FAT(decimals = 1, min = 1, max = 75),
    CALORIES(decimals = 0, min = 0, max = 50_000),

    /** Days already counted, such as the logged days of an average. */
    DAYS(decimals = 0, min = 0, max = 366),

    /** Days still to come; at least one. */
    DAYS_AHEAD(decimals = 0, min = 1, max = 366),

    /** Training days in a week. */
    TRAINING_DAYS(decimals = 0, min = 1, max = 6),

    /** A number of weeks, such as how long a diet runs before its break. */
    WEEKS(decimals = 0, min = 1, max = 104),

    /** A saved food's calories per 100 g, cl or item. */
    FOOD_KCAL(decimals = 0, min = 0, max = MAX_FOOD_KCAL),

    /** How much of a saved food: grams, cl or items, such as 0,5 of a pizza dough. */
    FOOD_AMOUNT(decimals = 2, min = 0, max = 100_000);

    /** Whether [value] is within this field's limits. */
    operator fun contains(value: BigDecimal): Boolean = value >= BigDecimal(min) && value <= BigDecimal(max)

    fun parse(text: String): FieldValue = parseNumber(text, decimals) { value, rounded ->
        when {
            value.signum() < 0 -> FieldProblem.Negative
            rounded !in this -> FieldProblem.OutOfRange(this, min, max)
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
    check: (value: BigDecimal, rounded: BigDecimal) -> FieldProblem?,
): FieldValue {
    if (text.isBlank()) return FieldValue.Empty
    val value = Expression.evaluate(text) ?: return FieldValue.Invalid(FieldProblem.Incomplete)
    val rounded = value.setScale(decimals, RoundingMode.HALF_UP)
    check(value, rounded)?.let { return FieldValue.Invalid(it) }
    return FieldValue.Valid(rounded.movePointRight(decimals).intValueExact())
}
