package dev.nebojsadacevic.weightcaltracker.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** A point on a line of the weight chart. [grams] is not rounded, so lines stay smooth. */
data class ChartPoint(val date: LocalDate, val grams: Double)

/** The lowest and highest weight of a maintain goal's range. */
data class WeightBand(val lowGrams: Int, val highGrams: Int)

/**
 * The active goal as the weight chart draws it (PLAN 8.5).
 *
 * For lose and gain, [plannedPath] runs from the start weight on the start date to the
 * target on the day the plan reaches it. It is empty when there is no plan to draw: no
 * planned rate, or the start weight is already at or past the target. The target line
 * itself starts where the path ends, or on the start date without a path, and goes on
 * to the right edge.
 *
 * For maintain, [band] is the allowed range around the target, from the start date on.
 */
data class ChartGoal(
    val type: GoalType,
    val startDate: LocalDate,
    val targetGrams: Int,
    val plannedPath: List<ChartPoint>,
    val band: WeightBand?,
) {
    /** The first day the flat target line is drawn on. */
    val targetFrom: LocalDate get() = plannedPath.lastOrNull()?.date ?: startDate
}

/**
 * One bar of the calorie chart. [partial] marks today, whose total may still grow, and
 * [guess] a day whose calories are a guess.
 */
data class CalorieBar(val date: LocalDate, val kcal: Int, val partial: Boolean, val guess: Boolean = false)

/** The lowest and highest value inside a date window, for the chart's vertical axis. */
data class Extent(val min: Double, val max: Double)

/**
 * One weighed day on the weight chart (PLAN 8.5): a vertical bar from the trend line to
 * the day's weigh-ins, with a dot for each of them.
 */
data class ChartDay(
    val date: LocalDate,
    /** Every weigh-in of the day, in grams, oldest first. Never empty. */
    val weighIns: List<Int>,
    /** The trend weight on this day, as it was on that day (PLAN 5.3). */
    val trendGrams: Double,
) {
    /** The bottom of the bar: the lowest weigh-in, or the trend if it is lower. */
    val lowGrams: Double get() = minOf(weighIns.min().toDouble(), trendGrams)

    /** The top of the bar: the highest weigh-in, or the trend if it is higher. */
    val highGrams: Double get() = maxOf(weighIns.max().toDouble(), trendGrams)
}

/** Everything the weight and calorie charts draw (PLAN 8.5), on one time axis. */
data class ChartData(
    /** One entry per weighed day, oldest first. */
    val days: List<ChartDay>,
    /**
     * The straight-line projection (PLAN 5.5): from the latest trend weight to where the
     * current weekly rate leads at the longest horizon. Empty with fewer than two values.
     */
    val projection: List<ChartPoint>,
    /** The active goal, or null without one or without a weigh-in to start it from. */
    val goal: ChartGoal?,
    /** One bar per day with calories, today included. Oldest first. */
    val calories: List<CalorieBar>,
    /** The daily calorie target, drawn as a line on the calorie chart; null if not set. */
    val calorieTargetKcal: Int?,
    /** The first day of the calorie average; its bars are coloured. Null when not known. */
    val calorieAverageFrom: LocalDate? = null,
    /** The first day of the time axis: the oldest day with data. Null without any data. */
    val firstDate: LocalDate?,
    /** The last day of the time axis: today, or the end of the projection if later. */
    val lastDate: LocalDate,
) {
    /** The main line: the trend weight on each weighed day, oldest first. */
    val trend: List<ChartPoint> = days.map { ChartPoint(it.date, it.trendGrams) }

    /**
     * The lowest and highest weight drawn between [from] and [to], both included, so the
     * axis can fit what is on screen. Lines are cut at the window's edges, so a line that
     * crosses the window counts with the weight it has there. With [includeGoal], the goal
     * path, target line and band count too. Null if nothing is drawn in the window.
     */
    fun weightExtent(from: LocalDate, to: LocalDate, includeGoal: Boolean = true): Extent? {
        val values = mutableListOf<Double>()
        days.filter { it.date in from..to }.forEach { values += it.lowGrams; values += it.highGrams }
        values += lineWithin(trend, from, to)
        values += lineWithin(projection, from, to)
        if (includeGoal && goal != null) {
            values += lineWithin(goal.plannedPath, from, to)
            val shown = to >= goal.targetFrom
            if (shown) values += goal.targetGrams.toDouble()
            if (shown && goal.band != null) {
                values += goal.band.lowGrams.toDouble()
                values += goal.band.highGrams.toDouble()
            }
        }
        return if (values.isEmpty()) null else Extent(values.min(), values.max())
    }

    /**
     * The highest calorie bar between [from] and [to], or the target if it is higher.
     * Null if there is neither a bar in the window nor a target.
     */
    fun calorieMax(from: LocalDate, to: LocalDate): Int? =
        (calories.filter { it.date in from..to }.map { it.kcal } + listOfNotNull(calorieTargetKcal)).maxOrNull()
}

/**
 * The chart data for [days], every day with data, newest first. Only days up to [today]
 * count, as on the Statistics screen. [goal] is the active goal, if any.
 */
fun chartData(
    days: List<DaySummary>,
    today: LocalDate,
    settings: TrendSettings,
    goal: Goal? = null,
    calorieTargetKcal: Int? = null,
): ChartData {
    val values = weightValues(days, today)
    val byDate = days.associateBy { it.date }
    // The trend on a day is the one shown on that day: the values up to it.
    val chartDays = values.indices.map { skip ->
        val date = values[skip].date
        ChartDay(date, byDate.getValue(date).weighIns.map { it.grams }, trendWeight(values, settings, skip)!!)
    }.reversed()
    val projection = weeklyRate(values, settings)?.let { rate ->
        val horizon = PROJECTION_WEEKS.max() * 7
        listOf(
            ChartPoint(rate.to, rate.trendGrams),
            ChartPoint(rate.to.plusDays(horizon.toLong()), rate.projectedGrams(horizon)),
        )
    }.orEmpty()
    val calories = days.filter { it.date <= today }
        .mapNotNull { day -> day.totalKcal?.let { CalorieBar(day.date, it, partial = day.date == today, guess = day.guessed) } }
        .sortedBy { it.date }
    val firstDate = listOfNotNull(values.lastOrNull()?.date, calories.firstOrNull()?.date).minOrNull()
    return ChartData(
        days = chartDays,
        projection = projection,
        goal = goal?.takeIf { it.active }?.let { chartGoal(it, days, today, settings) },
        calories = calories,
        calorieTargetKcal = calorieTargetKcal,
        firstDate = firstDate,
        lastDate = maxOf(today, projection.lastOrNull()?.date ?: today),
    )
}

/** Uses the same start weight and planned date as the Goal screen (PLAN 6.2). */
private fun chartGoal(goal: Goal, days: List<DaySummary>, today: LocalDate, settings: TrendSettings): ChartGoal? =
    when (val progress = goalProgress(goal, days, today, settings) ?: return null) {
        is GoalProgress.Maintain -> ChartGoal(
            type = goal.type,
            startDate = goal.startDate,
            targetGrams = goal.targetGrams,
            plannedPath = emptyList(),
            band = WeightBand(goal.targetGrams - goal.rangeGrams, goal.targetGrams + goal.rangeGrams),
        )
        is GoalProgress.Directional -> {
            val reachedOn = progress.progress.dateAsPlanned
            ChartGoal(
                type = goal.type,
                startDate = goal.startDate,
                targetGrams = goal.targetGrams,
                plannedPath = if (reachedOn == null) {
                    emptyList()
                } else {
                    listOf(
                        ChartPoint(goal.startDate, progress.progress.startGrams.toDouble()),
                        ChartPoint(reachedOn, goal.targetGrams.toDouble()),
                    )
                },
                band = null,
            )
        }
    }

/**
 * The weights of [line] (oldest first) drawn between [from] and [to]: its points inside
 * the window, and where it crosses each edge.
 */
private fun lineWithin(line: List<ChartPoint>, from: LocalDate, to: LocalDate): List<Double> {
    val inside = line.filter { it.date in from..to }.map { it.grams }
    return inside + listOfNotNull(gramsAt(line, from), gramsAt(line, to))
}

/** The weight of [line] on [date], between its points; null outside the line. */
private fun gramsAt(line: List<ChartPoint>, date: LocalDate): Double? {
    val after = line.indexOfFirst { it.date >= date }
    if (after < 0) return null
    val b = line[after]
    if (b.date == date) return b.grams
    if (after == 0) return null
    val a = line[after - 1]
    val span = ChronoUnit.DAYS.between(a.date, b.date).toDouble()
    val into = ChronoUnit.DAYS.between(a.date, date).toDouble()
    return a.grams + (b.grams - a.grams) * into / span
}
