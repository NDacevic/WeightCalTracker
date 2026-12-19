package dev.nebojsadacevic.weightcaltracker.domain

import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.roundToInt

data class WeighIn(
    val id: Long = 0,
    /** Local wall-clock time of the weigh-in. */
    val measuredAt: LocalDateTime,
    val grams: Int,
    /** The typed calculation, if the weight was entered as one. */
    val expression: String? = null,
    val bodyFatTenths: Int? = null,
    val note: String? = null,
)

/** One thing eaten, usually a meal. A day can have several. */
data class CalorieEntry(
    val id: Long = 0,
    val date: LocalDate,
    val kcal: Int,
    /** What was typed, shown again when editing. */
    val expression: String,
    /** Which meal it was. */
    val note: String? = null,
    /**
     * The calories are a guess, not counted: the day still counts toward the week's budget,
     * but is left out of the averages and the estimated burn (PLAN 3.3).
     */
    val guess: Boolean = false,
)

/** Everything logged on one day. */
data class DaySummary(
    val date: LocalDate,
    /** Oldest first. */
    val weighIns: List<WeighIn>,
    /** Newest first. */
    val calories: List<CalorieEntry>,
) {
    // Worked out once here, as they are read many times per screen. Being outside the
    // constructor, they stay out of equals and copy.

    /** The day's weight: the average of its weigh-ins. */
    val averageGrams: Int? =
        if (weighIns.isEmpty()) null else weighIns.map { it.grams }.average().roundToInt()

    /** The day's calories, or null if none are logged. */
    val totalKcal: Int? = if (calories.isEmpty()) null else calories.sumOf { it.kcal }

    /** Some of the day's calories are a guess, so the day is one; a day cannot be half left out. */
    val guessed: Boolean = calories.any { it.guess }

    /** Every calorie entry of the day is a guess: the day as a whole is marked. */
    val allGuessed: Boolean = calories.isNotEmpty() && calories.all { it.guess }

    /** [totalKcal] when it was counted, null on a [guessed] day: what averages and the burn use. */
    val accurateKcal: Int? = totalKcal.takeUnless { guessed }
}

/** The day with [date] among [this] days, or null if nothing is logged on it. */
fun List<DaySummary>.on(date: LocalDate): DaySummary? = firstOrNull { it.date == date }

/** Groups entries into days, newest first. Only days with data are included. */
fun summariseDays(weighIns: List<WeighIn>, calories: List<CalorieEntry>): List<DaySummary> {
    val weighInsByDate = weighIns.groupBy { it.measuredAt.toLocalDate() }
    val caloriesByDate = calories.groupBy { it.date }
    return (weighInsByDate.keys + caloriesByDate.keys)
        .sortedDescending()
        .map { date ->
            DaySummary(
                date = date,
                weighIns = weighInsByDate[date].orEmpty().sortedBy { it.measuredAt },
                calories = caloriesByDate[date].orEmpty().sortedByDescending { it.id },
            )
        }
}

/** Every weigh-in of [this] days. */
fun List<DaySummary>.allWeighIns(): List<WeighIn> = flatMap { it.weighIns }

/** The latest weigh-in at or before [at], leaving out the one with [excludeId]; null if there is none. */
fun latestUpTo(weighIns: List<WeighIn>, at: LocalDateTime, excludeId: Long = 0): WeighIn? =
    weighIns.filter { (excludeId == 0L || it.id != excludeId) && it.measuredAt <= at }
        .maxByOrNull { it.measuredAt }

/** The weigh-in just before [at], or the first one after it if there is none before. */
fun nearestWeighIn(weighIns: List<WeighIn>, at: LocalDateTime, excludeId: Long = 0): WeighIn? =
    latestUpTo(weighIns, at, excludeId)
        ?: weighIns.filter { excludeId == 0L || it.id != excludeId }.minByOrNull { it.measuredAt }

/** A difference larger than this from the neighbouring weigh-in is probably a typo. */
const val UNUSUAL_CHANGE_GRAMS = 3_000

/** Returns the weigh-in that [grams] differs suspiciously from, or null if it looks plausible. */
fun unusualChangeFrom(
    weighIns: List<WeighIn>,
    grams: Int,
    at: LocalDateTime,
    excludeId: Long = 0,
): WeighIn? = nearestWeighIn(weighIns, at, excludeId)
    ?.takeIf { abs(it.grams - grams) > UNUSUAL_CHANGE_GRAMS }
