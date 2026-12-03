package dev.nebojsadacevic.weightcaltracker.domain

import java.time.LocalDate
import kotlin.math.roundToInt

/** The windows of the averages and of the change in trend weight, in values (PLAN 5.4). */
val AVERAGE_WINDOWS = listOf(7, 14, 30)

/** Which weighed days the trend weight is made of. */
data class TrendBasis(val from: LocalDate, val to: LocalDate, val values: Int)

/** Everything the Statistics screen shows. */
data class StatsSummary(
    /** The trend weight in grams, or null before any weigh-in. */
    val trendGrams: Int?,
    val basis: TrendBasis?,
    /** One entry per window; null if there is no weigh-in at all. */
    val weightAverages: List<Pair<Int, WeightAverage?>>,
    /** One entry per window; calories exclude today (PLAN 5.1). Null if no earlier day has any. */
    val calorieAverages: List<Pair<Int, CalorieAverage?>>,
    /** The trend weight now against that many values ago; null with fewer than two values. */
    val changes: List<Pair<Int, TrendChange?>>,
    val rate: WeeklyRate?,
    val projections: List<Projection>,
    /** How many days have a weigh-in. */
    val weighedDays: Int,
)

/** [days] is every day with data, newest first. */
fun statsSummary(days: List<DaySummary>, today: LocalDate, settings: StatSettings): StatsSummary {
    val values = weightValues(days, today)
    val used = values.take(settings.smoothing)
    val rate = weeklyRate(values, settings)
    return StatsSummary(
        trendGrams = trendWeight(values, settings)?.roundToInt(),
        basis = used.takeIf { it.isNotEmpty() }?.let { TrendBasis(it.last().date, it.first().date, it.size) },
        weightAverages = AVERAGE_WINDOWS.map { it to weightAverage(values, it) },
        calorieAverages = AVERAGE_WINDOWS.map { it to calorieAverage(days, today, it) },
        changes = AVERAGE_WINDOWS.filter { it != 14 }.map { it to trendChangeOver(values, settings, it) },
        rate = rate,
        projections = rate?.projections().orEmpty(),
        weighedDays = values.size,
    )
}
