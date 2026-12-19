package dev.nebojsadacevic.weightcaltracker.domain

import java.time.LocalDate

/** A set of logged entries, goals and saved foods: everything in the app, or what a file holds. */
data class LogData(
    val weighIns: List<WeighIn> = emptyList(),
    val calorieEntries: List<CalorieEntry> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val foods: List<Food> = emptyList(),
) {
    val isEmpty: Boolean get() = weighIns.isEmpty() && calorieEntries.isEmpty() && goals.isEmpty() && foods.isEmpty()

    // Built once, on first use, rather than once for each of the two dates below.
    private val dates: List<LocalDate> by lazy {
        weighIns.map { it.measuredAt.toLocalDate() } + calorieEntries.map { it.date }
    }

    val firstDate: LocalDate? get() = dates.minOrNull()

    val lastDate: LocalDate? get() = dates.maxOrNull()
}

/**
 * The entries of [incoming] that [existing] does not have yet, ready to be added, with its
 * goals and foods likewise (see [missingGoals] and [missingFoods]).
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
    // Whether it is a guess does not tell entries apart: the app's own mark is kept.
    val calories = unmatched(existing.calorieEntries, incoming.calorieEntries) {
        it.copy(id = 0, guess = false)
    }.remainingIncoming
    return LogData(
        weighIns.map { it.copy(id = 0) },
        calories.map { it.copy(id = 0) },
        missingGoals(existing.goals, incoming.goals),
        missingFoods(existing.foods, incoming.foods),
    )
}

/**
 * The goals of [incoming] that [existing] does not have, ready to be added. A goal
 * counts as present if all its values are the same. An active goal is only added
 * when the app has no active goal, since there can be only one.
 */
fun missingGoals(existing: List<Goal>, incoming: List<Goal>): List<Goal> {
    val present = existing.map { it.copy(id = 0) }.toMutableList()
    var hasActive = existing.any { it.active }
    val added = mutableListOf<Goal>()
    for (goal in incoming) {
        if (present.remove(goal.copy(id = 0))) continue
        if (goal.active) {
            if (hasActive) continue
            hasActive = true
        }
        added += goal.copy(id = 0)
    }
    return added
}

private class Unmatched<T>(val remainingExisting: List<T>, val remainingIncoming: List<T>)

/** Pairs entries with equal keys one to one and returns those left over on each side. */
private fun <T, K> unmatched(existing: List<T>, incoming: List<T>, key: (T) -> K): Unmatched<T> {
    val available = existing.groupByTo(HashMap(), key) { it }
    val remaining = incoming.filter { available[key(it)]?.removeLastOrNull() == null }
    return Unmatched(available.values.flatten(), remaining)
}
