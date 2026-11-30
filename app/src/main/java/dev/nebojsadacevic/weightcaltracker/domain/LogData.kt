package dev.nebojsadacevic.weightcaltracker.domain

import java.time.LocalDate

/** A set of logged entries: everything in the app, or what a file holds. */
data class LogData(
    val weighIns: List<WeighIn> = emptyList(),
    val calorieEntries: List<CalorieEntry> = emptyList(),
) {
    val isEmpty: Boolean get() = weighIns.isEmpty() && calorieEntries.isEmpty()

    private val dates: List<LocalDate>
        get() = weighIns.map { it.measuredAt.toLocalDate() } + calorieEntries.map { it.date }

    val firstDate: LocalDate? get() = dates.minOrNull()

    val lastDate: LocalDate? get() = dates.maxOrNull()
}

/**
 * The entries of [incoming] that [existing] does not have yet, ready to be added.
 *
 * A weigh-in counts as present if there is one at the same date and time, so that
 * one corrected in the app is not added again. A calorie entry has no time, so
 * it has to be identical.
 */
fun missingEntries(existing: LogData, incoming: LogData): LogData {
    // Identical weigh-ins are paired off first, so that two at the same time stay apart.
    val identical = unmatched(existing.weighIns, incoming.weighIns) { it.measuredAt to it.grams }
    val weighIns = unmatched(identical.remainingExisting, identical.remainingIncoming) {
        it.measuredAt
    }.remainingIncoming
    val calories = unmatched(existing.calorieEntries, incoming.calorieEntries) {
        it.copy(id = 0)
    }.remainingIncoming
    return LogData(weighIns.map { it.copy(id = 0) }, calories.map { it.copy(id = 0) })
}

private class Unmatched<T>(val remainingExisting: List<T>, val remainingIncoming: List<T>)

/** Pairs entries with equal keys one to one and returns those left over on each side. */
private fun <T, K> unmatched(existing: List<T>, incoming: List<T>, key: (T) -> K): Unmatched<T> {
    val available = existing.groupByTo(HashMap(), key) { it }
    val remaining = incoming.filter { available[key(it)]?.removeLastOrNull() == null }
    return Unmatched(available.values.flatten(), remaining)
}
