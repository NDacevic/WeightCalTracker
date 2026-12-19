package dev.nebojsadacevic.weightcaltracker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** The average of the calories logged on [days] logged days. */
data class CalorieAverage(val kcal: Int, val days: Int) {
    companion object {
        /** The average of [totals], one per logged day; null without any. */
        fun of(totals: List<Int>): CalorieAverage? =
            if (totals.isEmpty()) null else CalorieAverage(totals.average().roundToInt(), totals.size)
    }
}

/**
 * The average daily calories over the last [window] days that have calories logged.
 *
 * [days] is newest first. Days without an entry are skipped, not counted as zero,
 * but a day logged as 0 kcal (a fasting day) counts. Today is left out because its
 * total may still grow, and so is a day whose calories are a guess. Null if there is no
 * earlier day with counted calories.
 */
fun calorieAverage(days: List<DaySummary>, today: LocalDate, window: Int): CalorieAverage? =
    CalorieAverage.of(days.filter { it.date < today }.mapNotNull { it.accurateKcal }.take(window))

/** How many weeks before this one the calorie average starts, unless set otherwise. */
const val DEFAULT_CALORIE_WEEKS = 1

/** The weeks before this one that the calorie average can reach back over. */
val CALORIE_WEEKS_RANGE = 1..52

/**
 * The first day of the interval the Calories card averages over: the Monday [weeks] weeks
 * before this week's. With one week, today spans 8 days on a Monday up to 14 on a Sunday.
 */
fun recentStart(today: LocalDate, weeks: Int = DEFAULT_CALORIE_WEEKS): LocalDate =
    today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(weeks.toLong())

/**
 * What to eat today for the average of the interval, with today in it, to land on the
 * daily target.
 *
 * [neededKcal] is the target times the days in the average, less the earlier days.
 * It is not limited upwards. Below zero, even eating nothing leaves the average above
 * the target: [neededKcal] is then 0 and [surplusKcal] says by how much.
 */
data class CalorieNeed(
    val targetKcal: Int,
    val neededKcal: Int,
    /** Calories logged today so far. */
    val eatenKcal: Int,
    /** How far the earlier days alone are above what the target allows; 0 when they are not. */
    val surplusKcal: Int = 0,
) {
    /** Even eating nothing today leaves the average above the target. */
    val alreadyOver: Boolean get() = surplusKcal > 0

    /** What is left of [neededKcal] after what is logged; zero once it is reached. */
    val leftKcal: Int get() = (neededKcal - eatenKcal).coerceAtLeast(0)

    /**
     * How far the interval, with today as logged so far, is above what the target allows;
     * 0 while it is not. It grows with every entry today, whether the earlier days were
     * already over or today's entries went past [neededKcal].
     */
    val overKcal: Int get() = differenceKcal.coerceAtLeast(0)

    /**
     * The interval, with today as logged so far, against what the target allows: above
     * zero when over, below zero by what can still be eaten. [overKcal] is its positive part.
     */
    val differenceKcal: Int get() = surplusKcal + eatenKcal - neededKcal
}

/** What the calorie cards show for the interval from [recentStart] up to today. */
data class CalorieSummary(
    /** The days with calories from [recentStart] up to yesterday. Null if there are none. */
    val average: CalorieAverage?,
    /**
     * The same days with today added, or null while today has no calories. Today's total
     * counts as it stands, so the number moves with every entry.
     */
    val withToday: CalorieAverage?,
    /** What to eat today to reach the target; null while no target is set. */
    val need: CalorieNeed?,
)

/**
 * The calorie averages for the interval starting [weeks] Mondays back, and what to eat
 * today to land on [targetKcal]. Days without an entry are skipped.
 *
 * @param targetOn the target an earlier day had, when it was not [targetKcal], such as a
 *   day of a diet break or of an earlier reverse diet step; each logged day counts at its own.
 */
fun calorieSummary(
    days: List<DaySummary>,
    today: LocalDate,
    weeks: Int = DEFAULT_CALORIE_WEEKS,
    targetKcal: Int? = null,
    targetOn: (LocalDate) -> Int? = { targetKcal },
): CalorieSummary {
    val start = recentStart(today, weeks)
    val earlierDays = days.filter { it.date >= start && it.date < today && it.totalKcal != null }
    val earlier = earlierDays.mapNotNull { it.totalKcal }
    val todayKcal = days.on(today)?.totalKcal
    val need = targetKcal?.let { target ->
        val allowed = target + earlierDays.sumOf { targetOn(it.date) ?: target }
        val needed = allowed - earlier.sum()
        CalorieNeed(target, needed.coerceAtLeast(0), todayKcal ?: 0, surplusKcal = (-needed).coerceAtLeast(0))
    }
    return CalorieSummary(
        average = CalorieAverage.of(earlier),
        withToday = todayKcal?.let { CalorieAverage.of(listOf(it) + earlier) },
        need = need,
    )
}
