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

data class CalorieDay(
    val date: LocalDate,
    val kcal: Int,
    val expression: String,
)

/** Everything logged on one day. */
data class DaySummary(
    val date: LocalDate,
    /** Oldest first. */
    val weighIns: List<WeighIn>,
    val calories: CalorieDay?,
) {
    /** The day's weight: the average of its weigh-ins. */
    val averageGrams: Int?
        get() = if (weighIns.isEmpty()) null else weighIns.map { it.grams }.average().roundToInt()
}

/** Groups entries into days, newest first. Only days with data are included. */
fun summariseDays(weighIns: List<WeighIn>, calories: List<CalorieDay>): List<DaySummary> {
    val weighInsByDate = weighIns.groupBy { it.measuredAt.toLocalDate() }
    val caloriesByDate = calories.associateBy { it.date }
    return (weighInsByDate.keys + caloriesByDate.keys)
        .sortedDescending()
        .map { date ->
            DaySummary(
                date = date,
                weighIns = weighInsByDate[date].orEmpty().sortedBy { it.measuredAt },
                calories = caloriesByDate[date],
            )
        }
}

/** The weigh-in just before [at], or the first one after it if there is none before. */
fun nearestWeighIn(weighIns: List<WeighIn>, at: LocalDateTime, excludeId: Long = 0): WeighIn? {
    val others = weighIns.filter { excludeId == 0L || it.id != excludeId }
    return others.filter { it.measuredAt <= at }.maxByOrNull { it.measuredAt }
        ?: others.minByOrNull { it.measuredAt }
}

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
