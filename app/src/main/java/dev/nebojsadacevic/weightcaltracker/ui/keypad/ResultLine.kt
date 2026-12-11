package dev.nebojsadacevic.weightcaltracker.ui.keypad

import dev.nebojsadacevic.weightcaltracker.domain.Expression
import dev.nebojsadacevic.weightcaltracker.domain.FieldProblem
import dev.nebojsadacevic.weightcaltracker.domain.FieldValue
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import java.math.BigDecimal
import java.math.RoundingMode

/** What the line under a number field shows. */
sealed interface ResultLine {
    /** Nothing: the field is empty, or holds a plain number that is fine. */
    data object None : ResultLine

    /** Why the value cannot be saved. */
    data class Error(val problem: FieldProblem) : ResultLine

    /** A calculation still being typed, with the value of its finished part. Not an error yet. */
    data class Unfinished(val preview: BigDecimal) : ResultLine

    /** The value of a complete calculation. */
    data class Result(val value: BigDecimal) : ResultLine
}

/** What to show under [field] while it holds [text]. Values are rounded as the field rounds them. */
fun resultLine(field: NumberField, text: String): ResultLine {
    val value = field.parse(text)
    val invalid = value as? FieldValue.Invalid
    // A plain number only needs a line when something is wrong with it.
    if (!Expression.isCalculation(text)) return invalid?.let { ResultLine.Error(it.problem) } ?: ResultLine.None
    fun BigDecimal.rounded() = setScale(field.decimals, RoundingMode.HALF_UP)
    val complete = Expression.evaluate(text)
    return when {
        // Complete, but not allowed, such as out of range.
        complete != null && invalid != null -> ResultLine.Error(invalid.problem)
        complete != null -> ResultLine.Result(complete.rounded())
        else -> Expression.preview(text)?.let { ResultLine.Unfinished(it.rounded()) }
            ?: ResultLine.Error(invalid?.problem ?: FieldProblem.Incomplete)
    }
}
