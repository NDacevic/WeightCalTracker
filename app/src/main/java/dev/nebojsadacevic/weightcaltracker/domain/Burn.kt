package dev.nebojsadacevic.weightcaltracker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** The energy in a kilogram of body weight: 3500 kcal per pound, as the TDEE spreadsheet uses (PLAN 5.6). */
const val KCAL_PER_KG = 7716.17

/** How many weeks the estimated burn averages, unless set otherwise. */
const val DEFAULT_BURN_WEEKS = 12

/** How many weeks it can be set to average. */
val BURN_WEEKS_RANGE = 2..52

/** A week counts with calories on at least this many days, */
const val BURN_MIN_CALORIE_DAYS = 4

/** and a weigh-in on at least this many. */
const val BURN_MIN_WEIGHED_DAYS = 2

/** The estimate is shown once this many weeks have a raw burn. */
const val BURN_MIN_WEEKS = 2

/**
 * What the body burns per day, estimated from the logged weight and calories (PLAN 5.6).
 *
 * @param kcal the average of [weeks] weekly estimates, rounded to 25 kcal.
 * @param from the Monday of the oldest week used; [to] the Sunday of the newest.
 */
data class BurnEstimate(val kcal: Int, val weeks: Int, val from: LocalDate, val to: LocalDate)

/** The estimate, or while there is too little data, how many more weeks it needs. */
sealed interface Burn {
    data class Estimated(val estimate: BurnEstimate) : Burn
    data class NeedsWeeks(val weeks: Int) : Burn
}

/**
 * The estimated burn from [days] (every day with data, in any order), PLAN 5.6.
 *
 * Only weeks that are over count, Monday to Sunday, so today's unfinished calories never
 * do. A week counts when it has calories on [BURN_MIN_CALORIE_DAYS] days and a weigh-in
 * on [BURN_MIN_WEIGHED_DAYS], and so does the week before it. Its raw burn is its average
 * calories less the change in average weight from the week before, at [KCAL_PER_KG],
 * spread over 7 days. The estimate is the plain average of the raw burns of the last
 * [weeks] weeks, so an odd week drops out once it is that old.
 */
fun estimatedBurn(days: List<DaySummary>, today: LocalDate, weeks: Int = DEFAULT_BURN_WEEKS): Burn {
    val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val firstMonday = thisMonday.minusWeeks(weeks.toLong())
    // One week more than the window, as the oldest week in it is compared with the one before.
    val byWeek = days
        .filter { it.date >= firstMonday.minusWeeks(1) && it.date < thisMonday }
        .groupBy { it.date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
        .mapValues { (_, week) -> WeekAverages.of(week) }
    val raw = (0 until weeks).mapNotNull { back ->
        val monday = thisMonday.minusWeeks((back + 1).toLong())
        val week = byWeek[monday]?.takeIf { it.counts } ?: return@mapNotNull null
        val before = byWeek[monday.minusWeeks(1)]?.takeIf { it.counts } ?: return@mapNotNull null
        monday to week.kcal - (week.grams - before.grams) / 1000.0 * KCAL_PER_KG / 7
    }
    if (raw.size < BURN_MIN_WEEKS) return Burn.NeedsWeeks(BURN_MIN_WEEKS - raw.size)
    val kcal = (raw.map { it.second }.average() / 25).roundToInt() * 25
    return Burn.Estimated(BurnEstimate(kcal, raw.size, raw.minOf { it.first }, raw.maxOf { it.first }.plusDays(6)))
}

/**
 * What to eat per day to follow [goal] when [burnKcal] is burned: less by the goal's
 * weekly rate to lose, more to gain, rounded to 5 kcal; the burn itself to maintain.
 */
fun goalIntake(burnKcal: Int, goal: Goal): Int {
    val daily = goal.weeklyRateGrams / 1000.0 * KCAL_PER_KG / 7
    val intake = when (goal.type) {
        GoalType.LOSE -> burnKcal - daily
        GoalType.GAIN -> burnKcal + daily
        GoalType.MAINTAIN -> burnKcal.toDouble()
    }
    return (intake / 5).roundToInt() * 5
}

/** The range a daily calorie target can have. */
val CALORIE_TARGET_RANGE = 1..20_000

/**
 * The daily calorie target in use. During a diet break that sets the target, it is the
 * break's calories, [dietBreakKcal]; while a reverse diet runs, that diet's step for the day,
 * [reverseDietKcal] (PLAN 8.4). Auto-adjust waits meanwhile. With [autoAdjust] on and an
 * estimated [burn], it follows the burn: the intake for [goal] (PLAN 5.6), or the burn itself
 * without a goal, brought into [CALORIE_TARGET_RANGE]. Otherwise, and until there is an
 * estimate, it is the target set by hand, [stored].
 */
fun calorieTarget(
    stored: Int?,
    autoAdjust: Boolean,
    burn: Burn,
    goal: Goal?,
    reverseDietKcal: Int? = null,
    dietBreakKcal: Int? = null,
): Int? {
    dietBreakKcal?.let { return it.coerceIn(CALORIE_TARGET_RANGE) }
    reverseDietKcal?.let { return it.coerceIn(CALORIE_TARGET_RANGE) }
    if (!autoAdjust || burn !is Burn.Estimated) return stored
    val kcal = burn.estimate.kcal
    return (goal?.let { goalIntake(kcal, it) } ?: kcal).coerceIn(CALORIE_TARGET_RANGE)
}

/** A week's average calories and weight, over the days that have them. */
private class WeekAverages(val kcal: Double, val calorieDays: Int, val grams: Double, val weighedDays: Int) {
    val counts: Boolean get() = calorieDays >= BURN_MIN_CALORIE_DAYS && weighedDays >= BURN_MIN_WEIGHED_DAYS

    companion object {
        fun of(week: List<DaySummary>): WeekAverages {
            // A day whose calories are a guess counts as one without calories.
            val kcal = week.mapNotNull { it.accurateKcal }
            val grams = week.mapNotNull { it.averageGrams }
            return WeekAverages(
                kcal = if (kcal.isEmpty()) 0.0 else kcal.average(),
                calorieDays = kcal.size,
                grams = if (grams.isEmpty()) 0.0 else grams.average(),
                weighedDays = grams.size,
            )
        }
    }
}
