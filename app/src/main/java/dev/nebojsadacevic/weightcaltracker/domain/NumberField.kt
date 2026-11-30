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

    fun parse(text: String): FieldValue {
        if (text.isBlank()) return FieldValue.Empty
        val result = Expression.evaluate(text)
            ?: return FieldValue.Invalid("Not a complete calculation")
        if (result.signum() < 0) return FieldValue.Invalid("Cannot be negative")
        val rounded = result.setScale(decimals, RoundingMode.HALF_UP)
        if (rounded < BigDecimal(min) || rounded > BigDecimal(max)) {
            return FieldValue.Invalid("Must be between $min and $max $unit")
        }
        return FieldValue.Valid(rounded.movePointRight(decimals).intValueExact())
    }
}
