package dev.nebojsadacevic.weightcaltracker.domain

import java.time.LocalDate
import kotlin.math.roundToInt

/** The windows of the averages, in values (PLAN 5.4). */
val AVERAGE_WINDOWS = listOf(7, 14, 30)

/** The windows of the change in trend weight, in values (PLAN 5.4). */
val CHANGE_WINDOWS = listOf(7, 30)

/** The averages over one window. Null where there is nothing to average. */
data class AverageRow(val window: Int, val weight: WeightAverage?, val calories: CalorieAverage?)

/** The change in trend weight over one window; null with fewer than two values. */
data class ChangeRow(val window: Int, val change: TrendChange?)

/** Which weighed days the trend weight is made of. */
data class TrendBasis(val from: LocalDate, val to: LocalDate, val values: Int)

/** Everything the Statistics screen shows. */
data class StatsSummary(
    /** The trend weight in grams, or null before any weigh-in. */
    val trendGrams: Int?,
    val basis: TrendBasis?,
    /** One row per window in [AVERAGE_WINDOWS]. Calories leave out today (PLAN 5.1). */
    val averages: List<AverageRow>,
    /** One row per window in [CHANGE_WINDOWS]: the trend weight now against that many values ago. */
    val changes: List<ChangeRow>,
    val rate: WeeklyRate?,
    val projections: List<Projection>,
    /** How many days have a weigh-in. */
    val weighedDays: Int,
)

/** [days] is every day with data, newest first. */
fun statsSummary(days: List<DaySummary>, today: LocalDate, settings: TrendSettings): StatsSummary {
    val values = weightValues(days, today)
    val used = values.take(settings.smoothing)
    val rate = weeklyRate(values, settings)
    return StatsSummary(
        trendGrams = trendWeight(values, settings)?.roundToInt(),
        basis = used.takeIf { it.isNotEmpty() }?.let { TrendBasis(it.last().date, it.first().date, it.size) },
        averages = AVERAGE_WINDOWS.map {
            AverageRow(it, weightAverage(values, it), calorieAverage(days, today, it))
        },
        changes = CHANGE_WINDOWS.map { ChangeRow(it, trendChangeOver(values, settings, it)) },
        rate = rate,
        projections = rate?.projections().orEmpty(),
        weighedDays = values.size,
    )
}
