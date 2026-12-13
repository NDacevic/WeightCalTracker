package dev.nebojsadacevic.weightcaltracker.ui.chart

import dev.nebojsadacevic.weightcaltracker.domain.ChartDay
import dev.nebojsadacevic.weightcaltracker.domain.Extent
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/** The fewest days the chart can zoom in to. */
const val MIN_SPAN_DAYS = 7.0

/**
 * The windows the range buttons jump to: [days] up to [daysAhead] after today, so part of
 * the projection shows, or with null [days] everything there is. The chart opens on [THREE_MONTHS].
 */
enum class ChartRange(val days: Double?, val daysAhead: Double) {
    ONE_MONTH(30.0, 7.0),
    THREE_MONTHS(90.0, 14.0),
    ONE_YEAR(365.0, 56.0),
    ALL(null, 0.0),
}

/**
 * The days shown, from [start] to [end], in epoch days. They are fractional, so that the
 * chart moves smoothly under the finger. A day's point is drawn at its epoch day.
 */
data class Viewport(val start: Double, val end: Double) {
    val span: Double get() = end - start

    /** Moved by [days], later when positive, and kept inside [bounds]. */
    fun pannedBy(days: Double, bounds: Viewport): Viewport = Viewport(start + days, end + days).within(bounds)

    /**
     * Zoomed in by [factor] (above 1 shows fewer days) around [focus], which stays at the same
     * place on screen. The span stays between [MIN_SPAN_DAYS] and all of [bounds].
     */
    fun zoomedBy(factor: Double, focus: Double, bounds: Viewport): Viewport {
        val span = (span / factor).coerceIn(MIN_SPAN_DAYS, max(bounds.span, MIN_SPAN_DAYS))
        val newStart = focus - (focus - start) / this.span * span
        return Viewport(newStart, newStart + span).within(bounds)
    }

    /** Shifted to lie inside [bounds], and cut to them if it is longer. */
    fun within(bounds: Viewport): Viewport {
        if (span >= bounds.span) return bounds
        val shift = when {
            start < bounds.start -> bounds.start - start
            end > bounds.end -> bounds.end - end
            else -> 0.0
        }
        return Viewport(start + shift, end + shift)
    }

    /** Part of the way, [fraction] from 0 to 1, from this window to [other]. */
    fun towards(other: Viewport, fraction: Float): Viewport =
        Viewport(start + (other.start - start) * fraction, end + (other.end - end) * fraction)

    /** The first and last whole days that are at least partly shown. */
    val firstDate: LocalDate get() = LocalDate.ofEpochDay(floor(start).toLong())
    val lastDate: LocalDate get() = LocalDate.ofEpochDay(ceil(end).toLong())

    /**
     * The first and last days that are wholly shown, to describe the window. A day takes up
     * half a day on each side of its point; the slack absorbs rounding while it animates.
     */
    val firstWholeDate: LocalDate get() = LocalDate.ofEpochDay(ceil(start + 0.5 - 1e-6).toLong())
    val lastWholeDate: LocalDate get() = LocalDate.ofEpochDay(floor(end - 0.5 + 1e-6).toLong())

    companion object {
        /**
         * How far the chart can be moved: half a day before [first] up to half a day after
         * [last], and at least [MIN_SPAN_DAYS] long.
         */
        fun bounds(first: LocalDate, last: LocalDate): Viewport {
            val start = first.toEpochDay() - 0.5
            return Viewport(start, max(last.toEpochDay() + 0.5, start + MIN_SPAN_DAYS))
        }

        /** The window for [range] around [today], kept inside [bounds]. */
        fun of(range: ChartRange, today: LocalDate, bounds: Viewport): Viewport {
            val days = range.days ?: return bounds
            val end = today.toEpochDay() + range.daysAhead + 0.5
            return Viewport(end - days, end).within(bounds)
        }
    }
}

/** The size of the steps between the labelled days on the time axis. */
enum class TimeUnit { DAY, WEEK, MONTH, YEAR }

data class TimeStep(val unit: TimeUnit, val count: Int) {
    /** About how many days one step is, to choose a step that fits. */
    val approxDays: Double get() = count * when (unit) {
        TimeUnit.DAY -> 1.0
        TimeUnit.WEEK -> 7.0
        TimeUnit.MONTH -> 30.44
        TimeUnit.YEAR -> 365.25
    }
}

/** The steps the time axis can use, finest first. */
val TIME_STEPS = listOf(
    TimeStep(TimeUnit.DAY, 1), TimeStep(TimeUnit.DAY, 2),
    TimeStep(TimeUnit.WEEK, 1), TimeStep(TimeUnit.WEEK, 2),
    TimeStep(TimeUnit.MONTH, 1), TimeStep(TimeUnit.MONTH, 2), TimeStep(TimeUnit.MONTH, 3), TimeStep(TimeUnit.MONTH, 6),
    TimeStep(TimeUnit.YEAR, 1), TimeStep(TimeUnit.YEAR, 2), TimeStep(TimeUnit.YEAR, 5), TimeStep(TimeUnit.YEAR, 10),
)

/** The finest step that puts at most [maxTicks] labels on [spanDays] days. */
fun timeStep(spanDays: Double, maxTicks: Int): TimeStep =
    TIME_STEPS.firstOrNull { spanDays / it.approxDays <= maxTicks } ?: TIME_STEPS.last()

/**
 * The labelled days inside [viewport], for [step]: every day or every other day, Mondays,
 * the first day of the month, or the 1st of January. Steps of several months or years start
 * on January, and every other week counts from a fixed Monday, so the ticks stay put while
 * the chart moves.
 */
fun timeTicks(viewport: Viewport, step: TimeStep): List<LocalDate> {
    val first = LocalDate.ofEpochDay(ceil(viewport.start).toLong())
    val last = LocalDate.ofEpochDay(floor(viewport.end).toLong())
    if (last < first) return emptyList()
    val ticks = mutableListOf<LocalDate>()
    var date = when (step.unit) {
        TimeUnit.DAY -> first.plusDays(Math.floorMod(-first.toEpochDay(), step.count).toLong())
        TimeUnit.WEEK -> {
            val monday = first.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
            monday.plusWeeks(Math.floorMod(-weekIndex(monday), step.count.toLong()))
        }
        TimeUnit.MONTH -> {
            val month = first.withDayOfMonth(1).let { if (it < first) it.plusMonths(1) else it }
            month.plusMonths(Math.floorMod(-(month.monthValue - 1), step.count).toLong())
        }
        TimeUnit.YEAR -> {
            val year = first.withDayOfYear(1).let { if (it < first) it.plusYears(1) else it }
            year.plusYears(Math.floorMod(-year.year, step.count).toLong())
        }
    }
    while (date <= last) {
        ticks += date
        date = when (step.unit) {
            TimeUnit.DAY -> date.plusDays(step.count.toLong())
            TimeUnit.WEEK -> date.plusWeeks(step.count.toLong())
            TimeUnit.MONTH -> date.plusMonths(step.count.toLong())
            TimeUnit.YEAR -> date.plusYears(step.count.toLong())
        }
    }
    return ticks
}

/** Weeks since the Monday 5 January 1970, for every-other-week ticks. */
private fun weekIndex(monday: LocalDate): Long = ChronoUnit.WEEKS.between(LocalDate.of(1970, 1, 5), monday)

/** Below this width of a day on screen, in dp, the days' bars and dots are hidden. */
const val DAY_DETAIL_HIDDEN_DP = 4f

/** From this width of a day on screen, in dp, they are fully shown; in between they fade. */
const val DAY_DETAIL_SHOWN_DP = 7f

/**
 * How visible the bars and dots of the weighed days are when a day is [dayWidthDp] wide:
 * 0 when zoomed out so far that they would smear together, 1 when zoomed in.
 */
fun dayDetailAlpha(dayWidthDp: Float): Float =
    ((dayWidthDp - DAY_DETAIL_HIDDEN_DP) / (DAY_DETAIL_SHOWN_DP - DAY_DETAIL_HIDDEN_DP)).coerceIn(0f, 1f)

/** The steps between weight gridlines, in grams. */
private val WEIGHT_STEPS = listOf(100, 200, 500, 1_000, 2_000, 5_000, 10_000, 20_000, 50_000)

/** The smallest weight span the chart shows, so a steady weight is not blown up. */
const val MIN_WEIGHT_SPAN_GRAMS = 1_000.0

/** The weights the vertical axis spans: [extent] with some room above and below. */
fun weightRange(extent: Extent): Extent {
    val middle = (extent.min + extent.max) / 2
    val span = max(extent.max - extent.min, MIN_WEIGHT_SPAN_GRAMS)
    val half = span / 2 * 1.15
    return Extent(middle - half, middle + half)
}

/** The step between weight gridlines that gives at most [maxTicks] of them in [range]. */
fun weightStep(range: Extent, maxTicks: Int): Int =
    WEIGHT_STEPS.firstOrNull { (range.max - range.min) / it <= maxTicks } ?: WEIGHT_STEPS.last()

/** The steps between calorie gridlines, in kcal. */
private val CALORIE_STEPS = listOf(100, 200, 250, 500, 1_000, 2_000, 5_000)

/** The lowest top of the calorie axis, so a few small days are not blown up. */
const val MIN_CALORIE_TOP = 1_000

/** The top of the calorie axis, which starts at zero: [max] with a little room above. */
fun calorieTop(max: Int?): Double = max(max ?: 0, MIN_CALORIE_TOP) * 1.1

/** The step between calorie gridlines that gives at most [maxTicks] of them up to [top]. */
fun calorieStep(top: Double, maxTicks: Int): Int =
    CALORIE_STEPS.firstOrNull { top / it <= maxTicks } ?: CALORIE_STEPS.last()

/** The values of the gridlines inside [range], at multiples of [step]: weights or calories. */
fun gridTicks(range: Extent, step: Int): List<Int> {
    val first = ceil(range.min / step).toLong()
    val last = floor(range.max / step).toLong()
    return (first..last).map { (it * step).toInt() }
}

/** The day nearest to [epochDay] among [days] (oldest first), or null without any. */
fun nearestDay(days: List<ChartDay>, epochDay: Double): ChartDay? {
    if (days.isEmpty()) return null
    var low = 0
    var high = days.lastIndex
    while (low < high) {
        val mid = (low + high) / 2
        if (days[mid].date.toEpochDay() < epochDay) low = mid + 1 else high = mid
    }
    val after = days[low]
    val before = days.getOrNull(low - 1) ?: return after
    return if (abs(before.date.toEpochDay() - epochDay) <= abs(after.date.toEpochDay() - epochDay)) before else after
}
