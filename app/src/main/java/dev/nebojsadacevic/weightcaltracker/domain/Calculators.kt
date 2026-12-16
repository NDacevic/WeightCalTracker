package dev.nebojsadacevic.weightcaltracker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

// The calorie calculators of PLAN 8.4. Every answer is rounded to whole kcal.

/** What the target average calculator answers. */
sealed interface TargetAverage {
    /** Eat [kcal] on each day left, [totalKcal] over all of them. */
    data class PerDay(val kcal: Int, val totalKcal: Int) : TargetAverage

    /** Even eating nothing, the average ends at [endAverage], [overBy] above the target. */
    data class AlreadyOver(val endAverage: Int, val overBy: Int) : TargetAverage
}

/**
 * What can be eaten on each of [daysLeft] days so that the average over them and the
 * [daysSoFar] days averaging [averageSoFar] lands on [target]. Null without days left.
 */
fun targetAverage(averageSoFar: Int, daysSoFar: Int, daysLeft: Int, target: Int): TargetAverage? {
    if (daysLeft < 1 || daysSoFar < 0) return null
    val eaten = averageSoFar.toLong() * daysSoFar
    val total = target.toLong() * (daysSoFar + daysLeft) - eaten
    if (total < 0) {
        val endAverage = (eaten.toDouble() / (daysSoFar + daysLeft)).roundToInt()
        return TargetAverage.AlreadyOver(endAverage, endAverage - target)
    }
    return TargetAverage.PerDay((total.toDouble() / daysLeft).roundToInt(), total.toInt())
}

/**
 * The average over [daysSoFar] days averaging [averageSoFar] and [daysAhead] more days at
 * [kcalAhead] each. Null without any days.
 */
fun whatIfAverage(averageSoFar: Int, daysSoFar: Int, daysAhead: Int, kcalAhead: Int): Int? {
    val days = daysSoFar + daysAhead
    if (days < 1 || daysSoFar < 0 || daysAhead < 0) return null
    return ((averageSoFar.toLong() * daysSoFar + kcalAhead.toLong() * daysAhead).toDouble() / days).roundToInt()
}

/** Which part of the week has its calories set in the weekdays and weekends calculator. */
enum class FixedPart { WEEKDAYS, WEEKENDS }

/** A week's calories at [average] per day. */
fun weekTotal(average: Int): Int = average * 7

/**
 * The calories per day on the part of the week that is not [fixed], when the fixed part has
 * [fixedKcal] per day and the week averages [average]: per weekend day when the weekdays
 * (Monday to Friday) are fixed, per weekday when the weekend is. Null when the fixed part
 * alone is above the week's total.
 */
fun weekSplit(average: Int, fixedKcal: Int, fixed: FixedPart): Int? {
    val (fixedDays, otherDays) = if (fixed == FixedPart.WEEKDAYS) 5 to 2 else 2 to 5
    val left = weekTotal(average) - fixedKcal.toLong() * fixedDays
    if (left < 0) return null
    return (left.toDouble() / otherDays).roundToInt()
}

/** The calories on a rest day and on a training day. */
data class TrainingSplit(val restKcal: Int, val trainingKcal: Int)

/**
 * A week averaging [average] per day, with [trainingDays] training days that each get
 * [extraKcal] more than a rest day. Null when a rest day would get less than nothing.
 */
fun trainingSplit(average: Int, trainingDays: Int, extraKcal: Int): TrainingSplit? {
    if (trainingDays !in 1..6) return null
    val rest = (average - extraKcal.toDouble() * trainingDays / 7).roundToInt()
    if (rest < 0) return null
    return TrainingSplit(rest, rest + extraKcal)
}

/** Where a diet is in relation to its planned break. */
enum class DietPhase {
    /** The diet has not started yet. */
    NOT_STARTED,

    /** Dieting, with the break still to come. */
    DIETING,

    /** In the break's week. */
    BREAK_DUE,

    /** After the break's week. */
    BREAK_PASSED,
}

/** How many weeks a diet break lasts, unless typed otherwise. */
const val DEFAULT_BREAK_WEEKS = 2

/**
 * A diet that started on [start] with a break planned after [weeks] weeks.
 *
 * @param week the week of the diet it is now, from 1: the start date's first 7 days are week 1.
 * @param weeksToBreak the whole weeks after this one before the break.
 * @param breakStart the day the break starts: [start] plus [weeks] weeks.
 * @param breakEnd the break's last day.
 */
data class DietBreak(
    val week: Int,
    val weeks: Int,
    val weeksToBreak: Int,
    val breakStart: LocalDate,
    val phase: DietPhase,
    val breakEnd: LocalDate = breakStart.plusWeeks(DEFAULT_BREAK_WEEKS.toLong()).minusDays(1),
)

/** [breakWeeks] is how long the break lasts; it is due from its start until then. */
fun dietBreak(start: LocalDate, weeks: Int, today: LocalDate, breakWeeks: Int = DEFAULT_BREAK_WEEKS): DietBreak {
    val days = ChronoUnit.DAYS.between(start, today)
    val week = Math.floorDiv(days, 7L).toInt() + 1
    val breakStart = start.plusWeeks(weeks.toLong())
    val phase = when {
        today < start -> DietPhase.NOT_STARTED
        today < breakStart -> DietPhase.DIETING
        today < breakStart.plusWeeks(breakWeeks.toLong()) -> DietPhase.BREAK_DUE
        else -> DietPhase.BREAK_PASSED
    }
    val breakEnd = breakStart.plusWeeks(breakWeeks.toLong()).minusDays(1)
    return DietBreak(week, weeks, (weeks - week).coerceAtLeast(0), breakStart, phase, breakEnd)
}

/** The most steps a reverse diet may have: two years of weekly steps. */
const val MAX_REVERSE_STEPS = 104

/**
 * A reverse diet: the daily target raised by [stepKcal] every [everyWeeks] weeks, from
 * [fromKcal] on [start] until it reaches [toKcal].
 */
data class ReverseDietPlan(
    val fromKcal: Int,
    val toKcal: Int,
    val stepKcal: Int,
    val everyWeeks: Int,
    val start: LocalDate,
)

/** One step of a reverse diet: the daily target from [date] on. */
data class ReverseStep(val date: LocalDate, val kcal: Int)

/** A reverse diet's schedule, or why it has none. */
sealed interface ReverseSchedule {
    /** From the first step, at the plan's start, to the last, at its target. */
    data class Steps(val steps: List<ReverseStep>) : ReverseSchedule {
        val last: ReverseStep get() = steps.last()

        /** The step in force on [date]; null before the first. */
        fun stepOn(date: LocalDate): Int? = steps.indexOfLast { it.date <= date }.takeIf { it >= 0 }

        /** The reverse diet is over once its last step has come. */
        fun finishedOn(date: LocalDate): Boolean = date >= last.date
    }

    /** The target is not above where it starts, so there is nothing to raise. */
    data object NothingToRaise : ReverseSchedule

    /** More than [MAX_REVERSE_STEPS] steps; a bigger step is needed. */
    data object TooManySteps : ReverseSchedule
}

fun ReverseDietPlan.schedule(): ReverseSchedule {
    if (toKcal <= fromKcal) return ReverseSchedule.NothingToRaise
    if (stepKcal < 1 || everyWeeks < 1) return ReverseSchedule.TooManySteps
    // Rounded up: a last, smaller step reaches the target exactly.
    val raises = (toKcal - fromKcal + stepKcal - 1) / stepKcal
    if (raises + 1 > MAX_REVERSE_STEPS) return ReverseSchedule.TooManySteps
    return ReverseSchedule.Steps(
        (0..raises).map { n ->
            ReverseStep(start.plusWeeks(n.toLong() * everyWeeks), minOf(fromKcal + n * stepKcal, toKcal))
        },
    )
}

/**
 * The daily target a started reverse diet sets on [date]: its first value until it starts,
 * then each step in turn. Null once it is over (its last step has come) or without a
 * schedule, when the target is set as usual again.
 */
fun ReverseDietPlan.targetOn(date: LocalDate): Int? {
    val schedule = schedule() as? ReverseSchedule.Steps ?: return null
    if (schedule.finishedOn(date)) return null
    return schedule.stepOn(date)?.let { schedule.steps[it].kcal } ?: fromKcal
}

/** The days from [today] through the coming Sunday: 7 on a Monday, 1 on a Sunday. */
fun daysThroughSunday(today: LocalDate): Int = DayOfWeek.SUNDAY.value - today.dayOfWeek.value + 1

/** The coming Monday, or [today] if it is one. */
fun comingMonday(today: LocalDate): LocalDate = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))

/**
 * The diet break planner's saved values (PLAN 8.4). Nulls are not typed yet.
 *
 * @param start the diet's start; null to count from the active goal's start.
 * @param weeks how many weeks the diet runs before its break.
 * @param breakWeeks how long the break lasts; [DEFAULT_BREAK_WEEKS] while not typed.
 * @param kcal the calories per day during the break, as typed.
 * @param useBurn the estimated burn is used for the break's calories when there is one.
 * @param setsTarget the break's calories become the daily target while it runs.
 */
data class DietBreakSettings(
    val start: LocalDate? = null,
    val weeks: Int? = null,
    val breakWeeks: Int? = null,
    val kcal: Int? = null,
    val useBurn: Boolean = false,
    val setsTarget: Boolean = false,
) {
    /** The break's calories: the estimated [burnKcal] when chosen and known, else the typed ones. */
    fun breakKcal(burnKcal: Int?): Int? = (if (useBurn) burnKcal else null) ?: kcal

    /**
     * The daily target the break sets on [date]: its calories while it runs, if it is to set
     * the target; null otherwise. Counted from [start], or [goalStart] without one.
     */
    fun targetOn(date: LocalDate, goalStart: LocalDate?, burnKcal: Int?): Int? {
        if (!setsTarget) return null
        val from = (start ?: goalStart)?.plusWeeks((weeks ?: return null).toLong()) ?: return null
        val until = from.plusWeeks((breakWeeks ?: DEFAULT_BREAK_WEEKS).toLong())
        if (date < from || date >= until) return null
        return breakKcal(burnKcal)
    }
}
