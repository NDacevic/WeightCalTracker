package dev.nebojsadacevic.weightcaltracker.ui.today

import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.CalorieSummary
import dev.nebojsadacevic.weightcaltracker.ui.UiText
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import kotlin.math.roundToInt

/** How far today's calories have come, as the bar on the Calories card shows it. */
data class CalorieProgress(
    /** How much of the bar is filled, 0 to 1. */
    val fraction: Float,
    /** What the bar is measured against, such as "21% of 2600". */
    val label: UiText,
)

/**
 * The bar fills towards what to eat today when a daily target is set, and otherwise towards
 * the average of the days before today. Null when there is nothing to measure against: no
 * target and no earlier days, or a target the earlier days are already over.
 */
fun calorieProgress(eaten: Int, calories: CalorieSummary): CalorieProgress? {
    val need = calories.need
    val average = calories.average
    val reference: Int
    val label: (Int) -> UiText
    when {
        need != null -> {
            if (need.alreadyOver || need.neededKcal <= 0) return null
            reference = need.neededKcal
            label = { percent -> uiText(R.string.percent_of_kcal, percent, need.neededKcal) }
        }
        average != null && average.kcal > 0 -> {
            reference = average.kcal
            label = { percent -> uiText(R.string.percent_of_average, percent) }
        }
        else -> return null
    }
    val ratio = eaten.toDouble() / reference
    return CalorieProgress(ratio.toFloat().coerceIn(0f, 1f), label((ratio * 100).roundToInt()))
}
