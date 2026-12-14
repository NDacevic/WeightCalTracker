package dev.nebojsadacevic.weightcaltracker.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

enum class GoalType { LOSE, MAINTAIN, GAIN }

/**
 * A goal (PLAN 6.1). [weeklyRateGrams] is the planned change per week as a positive
 * number and only matters for lose and gain; [rangeGrams] is the allowed distance from the
 * target and only matters for maintain. The goal is active while [endDate] is null.
 */
data class Goal(
    val id: Long = 0,
    val type: GoalType,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val targetGrams: Int,
    val weeklyRateGrams: Int = 0,
    val rangeGrams: Int = DEFAULT_RANGE_GRAMS,
) {
    val active: Boolean get() = endDate == null

    companion object {
        const val DEFAULT_RANGE_GRAMS = 1_000
        const val DEFAULT_RATE_GRAMS = 500
    }
}

/** How the actual rate compares with the plan (PLAN 6.2). */
enum class RateStatus { ON_TRACK, FASTER, SLOWER, WRONG_DIRECTION }

/** The progress towards a lose or gain goal. All weights are grams. */
data class DirectionalProgress(
    val startGrams: Int,
    val trendGrams: Int,
    /** Where the plan says the weight should be today. Stops at the target. */
    val plannedGrams: Int,
    /** How far the trend has moved towards the target; negative if it moved away. */
    val doneGrams: Int,
    /** How far is left to the target; zero once reached. */
    val remainingGrams: Int,
    val reached: Boolean,
    /** Positive when the trend moves towards the target. Null with too few values. */
    val actualGramsPerWeek: Double?,
    val status: RateStatus?,
    /** When the target is reached at the current rate; null if it is not moving towards it. */
    val dateAtCurrentRate: LocalDate?,
    /** When the target is reached if the plan is followed. */
    val dateAsPlanned: LocalDate?,
)

/** The progress of a maintain goal. */
data class MaintainProgress(
    val trendGrams: Int,
    /** The trend minus the target; positive when above it. */
    val offTargetGrams: Int,
    val inRange: Boolean,
    /** In four weeks the weight will be further from the target and outside the range. */
    val headingOut: Boolean,
    /** The weekly rate of the trend weight, positive when going up. Null with too few values. */
    val gramsPerWeek: Double? = null,
)

sealed interface GoalProgress {
    val goal: Goal

    data class Directional(override val goal: Goal, val progress: DirectionalProgress) : GoalProgress
    data class Maintain(override val goal: Goal, val progress: MaintainProgress) : GoalProgress
}

/** Within this many grams per week of the plan counts as on track (PLAN 6.2). */
const val ON_TRACK_TOLERANCE_GRAMS = 100

/** A rate under this is treated as standing still when estimating a date. */
private const val MIN_ESTIMATE_RATE_GRAMS = 10.0

private const val HEADING_OUT_DAYS = 28

/**
 * Compares the weight with [goal]. Null if there is no weigh-in to start from.
 * The starting weight is the trend weight on the start date; with no weigh-in
 * that early, the oldest one is used.
 */
fun goalProgress(goal: Goal, days: List<DaySummary>, today: LocalDate, settings: TrendSettings): GoalProgress? {
    val values = weightValues(days, today)
    val trend = trendWeight(values, settings)?.roundToInt() ?: return null
    val rate = weeklyRate(values, settings)
    return when (goal.type) {
        GoalType.MAINTAIN -> GoalProgress.Maintain(goal, maintainProgress(goal, trend, rate))
        else -> {
            val upToStart = values.filter { it.date <= goal.startDate }
            val start = trendWeight(upToStart.ifEmpty { values.takeLast(1) }, settings)?.roundToInt() ?: return null
            GoalProgress.Directional(goal, directionalProgress(goal, start, trend, rate, today))
        }
    }
}

private fun maintainProgress(goal: Goal, trend: Int, rate: WeeklyRate?): MaintainProgress {
    val off = trend - goal.targetGrams
    val inRange = abs(off) <= goal.rangeGrams
    val later = rate?.let { it.projectedGrams(HEADING_OUT_DAYS) - goal.targetGrams }
    val headingOut = later != null && abs(later) > goal.rangeGrams && abs(later) > abs(off)
    return MaintainProgress(trend, off, inRange, headingOut, rate?.gramsPerWeek)
}

private fun directionalProgress(
    goal: Goal,
    start: Int,
    trend: Int,
    rate: WeeklyRate?,
    today: LocalDate,
): DirectionalProgress {
    val direction = if (goal.type == GoalType.LOSE) -1 else 1
    val planned = goal.weeklyRateGrams
    val weeksElapsed = ChronoUnit.DAYS.between(goal.startDate, today).coerceAtLeast(0) / 7.0
    val total = direction * (goal.targetGrams - start)
    val plannedMoved = (planned * weeksElapsed).coerceAtMost(total.coerceAtLeast(0).toDouble())
    val done = direction * (trend - start)
    val remaining = (direction * (goal.targetGrams - trend)).coerceAtLeast(0)
    val reached = remaining == 0
    val actual = rate?.let { direction * it.gramsPerWeek }
    val status = actual?.let {
        val difference = it - planned
        when {
            abs(difference) <= ON_TRACK_TOLERANCE_GRAMS -> RateStatus.ON_TRACK
            it < 0 -> RateStatus.WRONG_DIRECTION
            difference > 0 -> RateStatus.FASTER
            else -> RateStatus.SLOWER
        }
    }
    val atCurrent = if (!reached && actual != null && actual >= MIN_ESTIMATE_RATE_GRAMS) {
        today.plusDays((remaining / actual * 7).roundToInt().toLong())
    } else {
        null
    }
    val asPlanned = if (planned > 0 && total > 0) {
        goal.startDate.plusDays((total.toDouble() / planned * 7).roundToInt().toLong())
    } else {
        null
    }
    return DirectionalProgress(
        startGrams = start,
        trendGrams = trend,
        plannedGrams = (start + direction * plannedMoved).roundToInt(),
        doneGrams = done,
        remainingGrams = remaining,
        reached = reached,
        actualGramsPerWeek = actual,
        status = status,
        dateAtCurrentRate = atCurrent,
        dateAsPlanned = asPlanned,
    )
}
