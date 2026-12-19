package dev.nebojsadacevic.weightcaltracker.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * A month's averages in History: [grams] over its weighed days, each day counted once at its
 * average, and [kcal] over its days with counted calories (not a guess). Null when it has none of them.
 */
data class MonthAverage(val grams: Int?, val kcal: Int?)

/** The averages of [days], all in the same month. */
fun monthAverage(days: List<DaySummary>): MonthAverage = MonthAverage(
    grams = days.mapNotNull { it.averageGrams }.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
    kcal = days.mapNotNull { it.accurateKcal }.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
)

/** The day's body fat: the latest weigh-in's that has one. */
val DaySummary.bodyFatTenths: Int? get() = weighIns.mapNotNull { it.bodyFatTenths }.lastOrNull()

/** The notes of the day's weigh-ins, oldest first. */
val DaySummary.notes: List<String> get() = weighIns.mapNotNull { it.note?.takeIf(String::isNotBlank) }

/**
 * Whether [month] starts open in History: this month and the one before are; older months
 * start as one row each, to keep the list short.
 */
fun openByDefault(month: YearMonth, today: LocalDate): Boolean = month >= YearMonth.from(today).minusMonths(1)
