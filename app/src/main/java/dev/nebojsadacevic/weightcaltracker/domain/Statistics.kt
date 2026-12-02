package dev.nebojsadacevic.weightcaltracker.domain

import java.time.LocalDate
import kotlin.math.roundToInt

/** How many values the calorie average and the trend weight use until the settings exist (PLAN 5.2). */
const val DEFAULT_WINDOW = 7

/** The average of the calories logged on [days] logged days. */
data class CalorieAverage(val kcal: Int, val days: Int)

/**
 * The average daily calories over the last [window] days that have calories logged.
 *
 * [days] is newest first. Days without an entry are skipped, not counted as zero,
 * but a day logged as 0 kcal (a fasting day) counts. Today is left out because its
 * total may still grow. Null if there is no earlier day with calories.
 */
fun calorieAverage(days: List<DaySummary>, today: LocalDate, window: Int = DEFAULT_WINDOW): CalorieAverage? {
    val totals = days
        .filter { it.date < today }
        .mapNotNull { it.totalKcal }
        .take(window)
    if (totals.isEmpty()) return null
    return CalorieAverage(totals.average().roundToInt(), totals.size)
}

/**
 * How the trend weight moved: [grams] is positive when the weight is going up.
 * [values] is how many logged days the comparison reaches back over.
 */
data class TrendChange(val grams: Int, val values: Int) {
    /** A change under 0.05 kg shows as 0.0 or 0.1 kg, so it counts as steady. */
    val steady: Boolean get() = kotlin.math.abs(grams) < STEADY_GRAMS
}

private const val STEADY_GRAMS = 50

/**
 * The change in trend weight over the last [window] logged days: the trend now
 * minus the trend as it was [window] values earlier. With less data it compares
 * with the oldest value there is. Null with fewer than two weighed days.
 *
 * [days] is newest first. The trend uses the weighting towards recent values
 * (PLAN 5.3) when [recentWeight] is above 0.
 */
fun trendChange(days: List<DaySummary>, window: Int = DEFAULT_WINDOW, recentWeight: Int = 0): TrendChange? {
    val values = weightValues(days, LocalDate.MAX)
    val settings = StatSettings(smoothing = window.coerceIn(StatSettings.WINDOW_RANGE), recentWeight = recentWeight)
    return trendChangeOver(values, settings, back = settings.smoothing)
}
