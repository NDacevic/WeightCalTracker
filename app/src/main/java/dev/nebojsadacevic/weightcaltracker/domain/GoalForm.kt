package dev.nebojsadacevic.weightcaltracker.domain

import java.math.BigDecimal
import java.time.LocalDate

/** The most a goal may plan to change per week, in grams (PLAN 6.1). */
const val MAX_WEEKLY_RATE_GRAMS = 2_000

/** The widest allowed range around a maintain target, in grams. */
const val MAX_RANGE_GRAMS = 10_000

sealed interface GoalFormResult {
    data class Valid(val goal: Goal) : GoalFormResult

    /** What is wrong with each field; null fields are fine. */
    data class Invalid(val targetError: FieldProblem?, val amountError: FieldProblem?) : GoalFormResult
}

/**
 * Checks what was typed in the goal form. [amountText] is the planned rate in kg per
 * week for lose and gain, and the allowed range in kg for maintain.
 */
fun buildGoal(type: GoalType, targetText: String, amountText: String, today: LocalDate): GoalFormResult {
    val target = NumberField.WEIGHT.parse(targetText)
    val limit = if (type == GoalType.MAINTAIN) MAX_RANGE_GRAMS else MAX_WEEKLY_RATE_GRAMS
    val amount = kgTenths(amountText, limit)
    if (target !is FieldValue.Valid || amount !is FieldValue.Valid) {
        return GoalFormResult.Invalid(fieldError(target), fieldError(amount))
    }
    val grams = tenthsToGrams(amount.steps)
    return GoalFormResult.Valid(
        Goal(
            type = type,
            startDate = today,
            targetGrams = tenthsToGrams(target.steps),
            weeklyRateGrams = if (type == GoalType.MAINTAIN) 0 else grams,
            rangeGrams = if (type == GoalType.MAINTAIN) grams else Goal.DEFAULT_RANGE_GRAMS,
        )
    )
}

private fun fieldError(value: FieldValue): FieldProblem? = when (value) {
    FieldValue.Empty -> FieldProblem.Required
    is FieldValue.Invalid -> value.problem
    is FieldValue.Valid -> null
}

/**
 * A number of kg with one decimal, from 0.1 up to [limitGrams], as tenths. A rate or range
 * is a small number, so it has its own limits rather than the weight field's.
 */
private fun kgTenths(text: String, limitGrams: Int): FieldValue = parseNumber(text, decimals = 1) { _, tenths ->
    when {
        tenths.signum() <= 0 -> FieldProblem.BelowOneTenthKg
        tenths > BigDecimal(limitGrams).movePointLeft(3) -> FieldProblem.AboveKg(limitGrams / 1000)
        else -> null
    }
}
