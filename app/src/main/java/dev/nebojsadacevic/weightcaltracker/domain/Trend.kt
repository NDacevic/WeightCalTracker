package dev.nebojsadacevic.weightcaltracker.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/** The statistics settings (PLAN 5.2). */
data class StatSettings(
    /** How many values are averaged into the trend weight, 1 to 60. */
    val smoothing: Int = DEFAULT_SMOOTHING,
    /** How many values back the rate of change is measured, 1 to 60. */
    val prediction: Int = DEFAULT_PREDICTION,
    /** How much more recent values count in the trend weight, 0 to 100 %. */
    val recentWeight: Int = DEFAULT_RECENT_WEIGHT,
) {
    init {
        require(smoothing in WINDOW_RANGE) { "Smoothing must be 1 to 60, was $smoothing" }
        require(prediction in WINDOW_RANGE) { "Prediction must be 1 to 60, was $prediction" }
        require(recentWeight in WEIGHTING_RANGE) { "Weighting must be 0 to 100, was $recentWeight" }
    }

    companion object {
        val WINDOW_RANGE = 1..60
        val WEIGHTING_RANGE = 0..100
        const val DEFAULT_SMOOTHING = 7
        const val DEFAULT_PREDICTION = 14
        const val DEFAULT_RECENT_WEIGHT = 0

        /** Settings from stored or typed numbers, with anything out of range brought into it. */
        fun clamped(smoothing: Int, prediction: Int, recentWeight: Int) = StatSettings(
            smoothing.coerceIn(WINDOW_RANGE),
            prediction.coerceIn(WINDOW_RANGE),
            recentWeight.coerceIn(WEIGHTING_RANGE),
        )
    }
}

/** One day's weight: the average of its weigh-ins. */
data class WeightValue(val date: LocalDate, val grams: Int)

/**
 * The weighed days up to [today], newest first. Every window counts these values,
 * not calendar days (PLAN 5.1), and days without a weigh-in are not in the list.
 */
fun weightValues(days: List<DaySummary>, today: LocalDate): List<WeightValue> =
    days.filter { it.date <= today }
        .mapNotNull { day -> day.averageGrams?.let { WeightValue(day.date, it) } }
        .sortedByDescending { it.date }

/**
 * The trend weight in grams, or null without values. [values] is newest first and
 * [skip] drops that many of the newest, which gives the trend as it was then.
 *
 * It is a weighted average of up to `smoothing` values (PLAN 5.3): a value of age k
 * counts `(1 - k / n) ^ p`, where n is how many values are used and p = recentWeight / 25.
 * At 0 % that is a plain average. With fewer values than the setting asks for, the
 * ones there are get used.
 */
fun trendWeight(values: List<WeightValue>, settings: StatSettings, skip: Int = 0): Double? {
    val used = values.drop(skip).take(settings.smoothing)
    if (used.isEmpty()) return null
    val p = settings.recentWeight / 25.0
    var weighted = 0.0
    var total = 0.0
    used.forEachIndexed { k, value ->
        val weight = (1.0 - k.toDouble() / used.size).pow(p)
        weighted += weight * value.grams
        total += weight
    }
    return weighted / total
}

/** A plain average of the last [count] weighed days. */
data class WeightAverage(val grams: Int, val values: Int)

/** The average of the last [count] weighed days. The weighting setting does not affect it. */
fun weightAverage(values: List<WeightValue>, count: Int): WeightAverage? {
    val used = values.take(count)
    if (used.isEmpty()) return null
    return WeightAverage(used.map { it.grams }.average().roundToInt(), used.size)
}

/**
 * How the trend weight moved: [grams] is positive when the weight is going up.
 * [values] is how many logged days the comparison reaches back over.
 */
data class TrendChange(val grams: Int, val values: Int) {
    /** A change under 0.05 kg shows as 0.0 or 0.1 kg, so it counts as steady. */
    val steady: Boolean get() = abs(grams) < STEADY_GRAMS
}

private const val STEADY_GRAMS = 50

/** The trend weight now, and how much it moved since [steps] values ago. */
private class TrendDelta(val now: Double, val change: Double, val steps: Int)

/**
 * The trend weight now against [back] values ago. With fewer values it goes back as far
 * as it can. Null with fewer than two values.
 */
private fun trendDelta(values: List<WeightValue>, settings: StatSettings, back: Int): TrendDelta? {
    if (values.size < 2) return null
    val steps = minOf(back, values.size - 1)
    val now = trendWeight(values, settings) ?: return null
    val earlier = trendWeight(values, settings, skip = steps) ?: return null
    return TrendDelta(now, now - earlier, steps)
}

/**
 * How much the trend weight changed compared with [back] values ago. With fewer values
 * it goes back as far as it can. Null with fewer than two values.
 */
fun trendChangeOver(values: List<WeightValue>, settings: StatSettings, back: Int): TrendChange? =
    trendDelta(values, settings, back)?.let { TrendChange(it.change.roundToInt(), it.steps) }

/**
 * The rate of change (PLAN 5.5): the trend weight now against the trend `prediction`
 * values ago, turned into a change per week by the days between those two values.
 */
data class WeeklyRate(
    /** Positive when the weight is going up. */
    val gramsPerWeek: Double,
    /** The trend weight at the latest value. */
    val trendGrams: Double,
    /** How many values back the comparison reaches. */
    val values: Int,
    val from: LocalDate,
    val to: LocalDate,
) {
    /** The trend weight [days] days after the latest value, if the rate stays the same. */
    fun projectedGrams(days: Int): Double = trendGrams + gramsPerWeek * days / 7.0
}

/** Where the weight is heading in [weeks] weeks, as a straight line from the latest value. */
data class Projection(val weeks: Int, val date: LocalDate, val grams: Int)

/** The projections at 2, 4 and 12 weeks (PLAN 5.5). */
fun WeeklyRate.projections(): List<Projection> = PROJECTION_WEEKS.map { weeks ->
    Projection(weeks, to.plusWeeks(weeks.toLong()), projectedGrams(weeks * 7).roundToInt())
}

/** Null with fewer than two values. */
fun weeklyRate(values: List<WeightValue>, settings: StatSettings): WeeklyRate? {
    val delta = trendDelta(values, settings, settings.prediction) ?: return null
    val to = values.first().date
    val from = values[delta.steps].date
    // Distinct days, so at least one. The dates only turn the change into a weekly rate.
    val days = ChronoUnit.DAYS.between(from, to).coerceAtLeast(1)
    return WeeklyRate(delta.change / days * 7.0, delta.now, delta.steps, from, to)
}

/** The projection horizons shown, in weeks (PLAN 5.5). */
val PROJECTION_WEEKS = listOf(2, 4, 12)
