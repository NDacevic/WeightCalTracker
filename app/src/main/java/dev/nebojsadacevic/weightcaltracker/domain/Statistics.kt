package dev.nebojsadacevic.weightcaltracker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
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
 * The first day of the interval the Calories card averages over: the Monday of last
 * week. With today it spans 8 days on a Monday up to 14 on a Sunday.
 */
fun recentStart(today: LocalDate): LocalDate =
    today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)

/**
 * The average of the days with calories from [recentStart] up to yesterday, which is
 * 7 to 13 days. Days without an entry are skipped. Null if there are none.
 */
fun recentAverage(days: List<DaySummary>, today: LocalDate): CalorieAverage? {
    val totals = recentTotals(days, today)
    if (totals.isEmpty()) return null
    return CalorieAverage(totals.average().roundToInt(), totals.size)
}

/**
 * The same interval with today added, which is 8 to 14 days, or null while today has no
 * calories. Today's total counts as it stands, so the number moves with every entry.
 */
fun recentAverageWithToday(days: List<DaySummary>, today: LocalDate): CalorieAverage? {
    val todayKcal = days.firstOrNull { it.date == today }?.totalKcal ?: return null
    val totals = listOf(todayKcal) + recentTotals(days, today)
    return CalorieAverage(totals.average().roundToInt(), totals.size)
}

/**
 * What to eat today for the average of the interval, with today in it, to land on the
 * daily target.
 *
 * [neededKcal] is the target times the days in the average, less the earlier days.
 * It is not limited upwards. Below zero it is [alreadyOver]: even eating nothing
 * leaves the average above the target, and [neededKcal] is then 0.
 */
data class CalorieNeed(
    val targetKcal: Int,
    val neededKcal: Int,
    /** Calories logged today so far. */
    val eatenKcal: Int,
    val alreadyOver: Boolean,
) {
    /** What is left of [neededKcal] after what is logged; zero once it is reached. */
    val leftKcal: Int get() = (neededKcal - eatenKcal).coerceAtLeast(0)
}

fun calorieNeed(days: List<DaySummary>, today: LocalDate, targetKcal: Int): CalorieNeed {
    val earlier = recentTotals(days, today)
    val needed = targetKcal * (earlier.size + 1) - earlier.sum()
    val eaten = days.firstOrNull { it.date == today }?.totalKcal ?: 0
    return CalorieNeed(targetKcal, needed.coerceAtLeast(0), eaten, alreadyOver = needed < 0)
}

/** The totals of the days with calories from [recentStart] up to, not including, [today]. */
private fun recentTotals(days: List<DaySummary>, today: LocalDate): List<Int> {
    val start = recentStart(today)
    return days.filter { it.date >= start && it.date < today }.mapNotNull { it.totalKcal }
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
