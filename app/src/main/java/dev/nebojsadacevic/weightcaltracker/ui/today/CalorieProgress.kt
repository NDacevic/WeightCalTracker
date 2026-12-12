package dev.nebojsadacevic.weightcaltracker.ui.today

import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.CalorieSummary
import dev.nebojsadacevic.weightcaltracker.ui.UiText
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import kotlin.math.roundToInt

/** How far today's calories have come, as the ring on the Calories card shows it. */
data class CalorieProgress(
    /** How much of the ring is filled, 0 to 1. */
    val fraction: Float,
    /**
     * How much of the ring is filled again, in red, past the daily target: 0 up to the
     * target, 1 at twice the target and beyond. Always 0 without a target.
     */
    val overFraction: Float,
    /** How far today has come, in percent; it goes on above 100. */
    val percent: Int,
    /** What it is measured against: the daily target, or else the average. */
    val referenceKcal: Int,
    /** The whole of it in words, such as "21% of 2000", for screen readers. */
    val label: UiText,
)

/**
 * Only today counts. With a daily target the ring fills towards it, and past it fills again
 * in red while the percentage goes on above 100. Without a target it fills towards the
 * average of the days before today and stops when full, as the average is not a limit.
 * Null when there is nothing to measure against: no target and no earlier days.
 */
fun calorieProgress(eaten: Int, calories: CalorieSummary): CalorieProgress? {
    val target = calories.need?.targetKcal
    val average = calories.average
    return when {
        target != null && target > 0 -> {
            val ratio = eaten.toDouble() / target
            val percent = (ratio * 100).roundToInt()
            CalorieProgress(
                fraction = ratio.toFloat().coerceIn(0f, 1f),
                overFraction = (ratio - 1).toFloat().coerceIn(0f, 1f),
                percent = percent,
                referenceKcal = target,
                label = uiText(R.string.percent_of_kcal, percent, target),
            )
        }
        average != null && average.kcal > 0 -> {
            val ratio = eaten.toDouble() / average.kcal
            val percent = (ratio * 100).roundToInt()
            CalorieProgress(
                fraction = ratio.toFloat().coerceIn(0f, 1f),
                overFraction = 0f,
                percent = percent,
                referenceKcal = average.kcal,
                label = uiText(R.string.percent_of_average, percent),
            )
        }
        else -> null
    }
}
