package dev.nebojsadacevic.weightcaltracker.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** The most a goal may plan to change per week, in grams (PLAN 6.1). */
const val MAX_WEEKLY_RATE_GRAMS = 2_000

/** The widest allowed range around a maintain target, in grams. */
const val MAX_RANGE_GRAMS = 10_000

sealed interface GoalFormResult {
    data class Valid(val goal: Goal) : GoalFormResult

    /** Each message belongs to the field named; null fields are fine. */
    data class Invalid(val targetError: String?, val amountError: String?) : GoalFormResult
}

/**
 * Checks what was typed in the goal form. [amountText] is the planned rate in kg per
 * week for lose and gain, and the allowed range in kg for maintain.
 */
fun buildGoal(type: GoalType, targetText: String, amountText: String, today: LocalDate): GoalFormResult {
    val target = NumberField.WEIGHT.parse(targetText)
    // A rate or range is a small number, so it has its own lower limit (0.1 kg).
    val amount = kgTenths(amountText)
    val targetError = fieldError(target)
    var amountError = fieldError(amount)
    val limit = if (type == GoalType.MAINTAIN) MAX_RANGE_GRAMS else MAX_WEEKLY_RATE_GRAMS
    if (amount is FieldValue.Valid && amount.steps * 100 > limit) {
        amountError = "At most ${limit / 1000} kg"
    }
    if (targetError != null || amountError != null || target !is FieldValue.Valid || amount !is FieldValue.Valid) {
        return GoalFormResult.Invalid(targetError, amountError)
    }
    val grams = amount.steps * 100
    return GoalFormResult.Valid(
        Goal(
            type = type,
            startDate = today,
            targetGrams = target.steps * 100,
            weeklyRateGrams = if (type == GoalType.MAINTAIN) 0 else grams,
            rangeGrams = if (type == GoalType.MAINTAIN) grams else Goal.DEFAULT_RANGE_GRAMS,
        )
    )
}

private fun fieldError(value: FieldValue): String? = when (value) {
    FieldValue.Empty -> "Required"
    is FieldValue.Invalid -> value.message
    is FieldValue.Valid -> null
}

/** A number of kg with one decimal, 0.1 or more, as tenths. */
private fun kgTenths(text: String): FieldValue {
    if (text.isBlank()) return FieldValue.Empty
    val result = Expression.evaluate(text) ?: return FieldValue.Invalid("Not a complete calculation")
    val tenths = result.setScale(1, RoundingMode.HALF_UP)
    if (tenths.signum() <= 0) return FieldValue.Invalid("Must be at least 0.1 kg")
    if (tenths > BigDecimal(MAX_RANGE_GRAMS / 1000)) return FieldValue.Invalid("At most ${MAX_RANGE_GRAMS / 1000} kg")
    return FieldValue.Valid(tenths.movePointRight(1).intValueExact())
}
