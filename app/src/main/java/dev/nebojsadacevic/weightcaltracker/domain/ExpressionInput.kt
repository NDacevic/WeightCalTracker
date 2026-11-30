package dev.nebojsadacevic.weightcaltracker.domain

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * What is typed into one number field, edited with the in-app keypad.
 *
 * @param selected the whole text is selected, so typing a number replaces it.
 */
data class ExpressionInput(
    val text: String = "",
    val cursor: Int = text.length,
    val selected: Boolean = false,
) {
    fun type(key: Char): ExpressionInput {
        // An operator continues a selected value (95.3 → 95.3+), anything else replaces it.
        val base = when {
            !selected -> this
            key in OPERATORS -> ExpressionInput(text)
            else -> ExpressionInput()
        }
        var before = base.text.substring(0, base.cursor)
        val after = base.text.substring(base.cursor)
        if (key in OPERATORS) {
            // Nothing to operate on yet.
            if (before.isEmpty()) return base
            // A second operator replaces the first.
            if (before.last() in OPERATORS) before = before.dropLast(1)
            if (before.isEmpty()) return base
        }
        if (before.length + after.length >= Expression.MAX_LENGTH) return base
        return ExpressionInput(before + key + after, before.length + 1)
    }

    fun backspace(): ExpressionInput = when {
        selected -> ExpressionInput()
        cursor == 0 -> this
        else -> ExpressionInput(text.removeRange(cursor - 1, cursor), cursor - 1)
    }

    fun moveCursor(position: Int): ExpressionInput =
        ExpressionInput(text, position.coerceIn(0, text.length))

    /** Adds [delta] to the current value, keeping the result selected. */
    fun nudge(delta: BigDecimal): ExpressionInput {
        val value = Expression.preview(text) ?: return this
        val result = value.add(delta).setScale(1, RoundingMode.HALF_UP)
        if (result.signum() < 0) return this
        return ExpressionInput(result.toPlainString(), selected = true)
    }

    companion object {
        const val OPERATORS = "+−×÷"
    }
}
