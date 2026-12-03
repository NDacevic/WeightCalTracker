package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatsSummaryTest {
    private val today = LocalDate.parse("2026-12-10")

    /** Days newest first, one per day before [today], with these weights newest first and calories. */
    private fun days(weights: List<Int>, kcal: Map<Int, Int> = emptyMap()): List<DaySummary> {
        val count = maxOf(weights.size, (kcal.keys.maxOrNull() ?: 0))
        return (1..count).map { ago ->
            val date = today.minusDays(ago.toLong())
            DaySummary(
                date,
                weights.getOrNull(ago - 1)?.let { listOf(WeighIn(ago.toLong(), date.atTime(7, 0), it)) }.orEmpty(),
                kcal[ago]?.let { listOf(CalorieEntry(ago.toLong(), date, it, "$it")) }.orEmpty(),
            )
        }
    }

    @Test
    fun nothingLoggedGivesAnEmptySummary() {
        val summary = statsSummary(emptyList(), today, StatSettings())
        assertNull(summary.trendGrams)
        assertNull(summary.basis)
        assertNull(summary.rate)
        assertTrue(summary.projections.isEmpty())
        assertEquals(0, summary.weighedDays)
        assertTrue(summary.weightAverages.all { it.second == null })
        assertTrue(summary.calorieAverages.all { it.second == null })
        assertTrue(summary.changes.all { it.second == null })
    }

    @Test
    fun trendAndItsBasisFollowTheSmoothingSetting() {
        // 10 days, 100 g heavier for each day further back
        val weights = List(10) { 90_000 + it * 100 }
        val seven = statsSummary(days(weights), today, StatSettings(smoothing = 7))
        assertEquals(90_300, seven.trendGrams)
        assertEquals(TrendBasis(today.minusDays(7), today.minusDays(1), 7), seven.basis)
        val three = statsSummary(days(weights), today, StatSettings(smoothing = 3))
        assertEquals(90_100, three.trendGrams)
        assertEquals(3, three.basis!!.values)
    }

    @Test
    fun averagesAreOverTheThreeWindows() {
        val weights = List(40) { 90_000 + it * 10 }
        val summary = statsSummary(days(weights), today, StatSettings())
        assertEquals(listOf(7, 14, 30), summary.weightAverages.map { it.first })
        assertEquals(90_030, summary.weightAverages[0].second!!.grams)
        assertEquals(14, summary.weightAverages[1].second!!.values)
        assertEquals(30, summary.weightAverages[2].second!!.values)
    }

    @Test
    fun weightAveragesAreNotAffectedByTheWeighting() {
        val weights = List(20) { 90_000 + it * 50 }
        val plain = statsSummary(days(weights), today, StatSettings(recentWeight = 0))
        val weighted = statsSummary(days(weights), today, StatSettings(recentWeight = 100))
        assertEquals(plain.weightAverages, weighted.weightAverages)
        assertTrue(plain.trendGrams != weighted.trendGrams)
    }

    @Test
    fun calorieAveragesSkipDaysWithoutAnEntryAndCountZero() {
        val summary = statsSummary(days(emptyList(), mapOf(1 to 2000, 2 to 0, 4 to 1000)), today, StatSettings())
        assertEquals(CalorieAverage(1000, 3), summary.calorieAverages[0].second)
    }

    @Test
    fun changeIsShownForSevenAndThirtyValues() {
        val summary = statsSummary(days(List(40) { 95_000 - it * 100 }), today, StatSettings())
        assertEquals(listOf(7, 30), summary.changes.map { it.first })
        assertEquals(7, summary.changes[0].second!!.values)
        assertEquals(30, summary.changes[1].second!!.values)
    }

    @Test
    fun rateAndProjectionsUseThePredictionSetting() {
        // 100 g lighter each day: the trend with smoothing 1 falls 100 g a day
        val weights = List(20) { 90_000 + it * 100 }
        val summary = statsSummary(days(weights), today, StatSettings(smoothing = 1, prediction = 5))
        val rate = summary.rate!!
        assertEquals(-700.0, rate.gramsPerWeek, 0.001)
        assertEquals(5, rate.values)
        assertEquals(listOf(2, 4, 12), summary.projections.map { it.weeks })
        // From 90.0 kg on the latest day, falling 0.7 kg a week
        assertEquals(88_600, summary.projections[0].grams)
        assertEquals(today.minusDays(1).plusWeeks(2), summary.projections[0].date)
        assertEquals(81_600, summary.projections[2].grams)
    }

    @Test
    fun aSingleWeighedDayGivesATrendButNoRate() {
        val summary = statsSummary(days(listOf(90_000)), today, StatSettings())
        assertEquals(90_000, summary.trendGrams)
        assertNull(summary.rate)
        assertTrue(summary.projections.isEmpty())
        assertEquals(1, summary.weighedDays)
    }

    @Test
    fun daysAfterTodayAreIgnored() {
        val future = DaySummary(
            today.plusDays(2),
            listOf(WeighIn(99, today.plusDays(2).atTime(7, 0), 120_000)),
            emptyList(),
        )
        val summary = statsSummary(listOf(future) + days(listOf(90_000, 90_000)), today, StatSettings())
        assertEquals(90_000, summary.trendGrams)
    }
}
