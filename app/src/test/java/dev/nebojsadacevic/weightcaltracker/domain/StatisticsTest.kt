package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class StatisticsTest {
    private val today = LocalDate.parse("2026-12-10")

    /** The change in trend weight over [window] weighed days, as Today shows it. */
    private fun trendChange(days: List<DaySummary>, window: Int = DEFAULT_WINDOW, recentWeight: Int = 0): TrendChange? {
        val settings = StatSettings(smoothing = window, recentWeight = recentWeight)
        return trendChangeOver(weightValues(days, LocalDate.MAX), settings, back = settings.smoothing)
    }

    private fun kcalDay(date: String, vararg kcal: Int) = DaySummary(
        LocalDate.parse(date),
        emptyList(),
        kcal.mapIndexed { i, k -> CalorieEntry(i + 1L, LocalDate.parse(date), k, "$k") },
    )

    private fun weightDay(date: String, grams: Int) = DaySummary(
        LocalDate.parse(date),
        listOf(WeighIn(1, LocalDate.parse(date).atTime(7, 0), grams)),
        emptyList(),
    )

    @Test
    fun averagesDayTotalsAndSkipsDaysWithoutEntries() {
        val days = listOf(
            kcalDay("2026-12-09", 1000, 500),
            weightDay("2026-12-08", 90_000), // no calories: not counted
            kcalDay("2026-12-07", 2000),
        )
        assertEquals(CalorieAverage(1750, 2), calorieAverage(days, today))
    }

    @Test
    fun aFastingDayLoggedAsZeroCounts() {
        val days = listOf(kcalDay("2026-12-09", 0), kcalDay("2026-12-08", 2000))
        assertEquals(CalorieAverage(1000, 2), calorieAverage(days, today))
    }

    @Test
    fun averageWithTodayCountsTodayAsTheNewestDay() {
        val days = listOf(kcalDay("2026-12-10", 1000), kcalDay("2026-12-09", 2000), kcalDay("2026-12-08", 3000))
        assertEquals(CalorieAverage(2000, 3), calorieAverageWithToday(days, today))
    }

    @Test
    fun averageWithTodayKeepsTheWindowAtSevenDays() {
        val earlier = (1..8).map { kcalDay("2026-12-%02d".format(10 - it), 2000) }
        val days = listOf(kcalDay("2026-12-10", 700)) + earlier
        // Today plus the six days before it.
        assertEquals(CalorieAverage(1814, 7), calorieAverageWithToday(days, today))
    }

    @Test
    fun averageWithTodayNeedsCaloriesToday() {
        assertNull(calorieAverageWithToday(listOf(kcalDay("2026-12-09", 2000)), today))
    }

    @Test
    fun needIsTheTargetTotalLessTheEarlierDays() {
        val days = listOf(kcalDay("2026-12-09", 1800), kcalDay("2026-12-08", 2000))
        // Three days at 2000 is 6000, and 3800 is already eaten.
        assertEquals(CalorieNeed(2000, 2200, 0, alreadyOver = false), calorieNeed(days, today, 2000))
    }

    @Test
    fun needUsesAtMostSixEarlierDays() {
        val earlier = (1..8).map { kcalDay("2026-12-%02d".format(10 - it), 1000) }
        // Seven days at 2000 is 14000, less six days at 1000.
        assertEquals(8000, calorieNeed(earlier, today, 2000).neededKcal)
    }

    @Test
    fun needWithoutEarlierDaysIsTheTarget() {
        assertEquals(2000, calorieNeed(emptyList(), today, 2000).neededKcal)
    }

    @Test
    fun needLeftShrinksAsTodayIsLogged() {
        val days = listOf(kcalDay("2026-12-10", 500, 400), kcalDay("2026-12-09", 1800))
        val need = calorieNeed(days, today, 2000)
        assertEquals(2200, need.neededKcal)
        assertEquals(900, need.eatenKcal)
        assertEquals(1300, need.leftKcal)
    }

    @Test
    fun needLeftIsZeroOnceReached() {
        val days = listOf(kcalDay("2026-12-10", 2500), kcalDay("2026-12-09", 1800))
        assertEquals(0, calorieNeed(days, today, 2000).leftKcal)
    }

    @Test
    fun needIsZeroAndFlaggedWhenEarlierDaysAreAlreadyOverTheTarget() {
        val days = listOf(kcalDay("2026-12-09", 5000))
        assertEquals(CalorieNeed(2000, 0, 0, alreadyOver = true), calorieNeed(days, today, 2000))
    }

    @Test
    fun needAllowsExtremeAmounts() {
        val days = (1..6).map { kcalDay("2026-12-%02d".format(10 - it), 500) }
        assertEquals(11000, calorieNeed(days, today, 2000).neededKcal)
    }

    @Test
    fun todayIsLeftOut() {
        val days = listOf(kcalDay("2026-12-10", 300), kcalDay("2026-12-09", 2000))
        assertEquals(CalorieAverage(2000, 1), calorieAverage(days, today))
        assertNull(calorieAverage(listOf(kcalDay("2026-12-10", 300)), today))
    }

    @Test
    fun usesOnlyTheLastSevenLoggedDays() {
        val days = (1..9).map { kcalDay("2026-12-0$it", it * 100) }
            .sortedByDescending { it.date }
        // 900, 800, ... 300 are the newest seven
        assertEquals(CalorieAverage(600, 7), calorieAverage(days, today))
    }

    @Test
    fun noDataGivesNoAverage() {
        assertNull(calorieAverage(emptyList(), today))
    }

    @Test
    fun trendChangeComparesWithAWindowEarlier() {
        // Newest first: 5 values going up by 1 kg a day, window 2.
        val days = listOf(
            weightDay("2026-12-05", 95_000),
            weightDay("2026-12-04", 94_000),
            weightDay("2026-12-03", 93_000),
            weightDay("2026-12-02", 92_000),
            weightDay("2026-12-01", 91_000),
        )
        // trend now = 94.5, trend 2 values earlier = 92.5
        assertEquals(TrendChange(2_000, 2), trendChange(days, window = 2))
    }

    @Test
    fun trendChangeWithLittleDataUsesTheOldestValue() {
        val days = listOf(weightDay("2026-12-02", 90_000), weightDay("2026-12-01", 91_000))
        // trend now = (90 + 91) / 2 = 90.5, against the oldest value, 91.0
        assertEquals(TrendChange(-500, 1), trendChange(days))
    }

    @Test
    fun trendChangeNeedsTwoWeighedDays() {
        assertNull(trendChange(listOf(weightDay("2026-12-01", 90_000))))
        assertNull(trendChange(listOf(kcalDay("2026-12-01", 100), weightDay("2026-12-02", 90_000))))
    }

    @Test
    fun daysAfterTodayAreNotAveraged() {
        val days = listOf(kcalDay("2026-12-11", 5000), kcalDay("2026-12-09", 1000))
        assertEquals(CalorieAverage(1000, 1), calorieAverage(days, today))
    }

    @Test
    fun aGapBetweenLoggedDaysDoesNotShrinkTheWindow() {
        // Two logged days a month apart still make a two-day average.
        val days = listOf(kcalDay("2026-12-09", 1000), kcalDay("2026-11-01", 2000))
        assertEquals(CalorieAverage(1500, 2), calorieAverage(days, today))
    }

    @Test
    fun anOnlyZeroDayAveragesZeroNotNothing() {
        assertEquals(CalorieAverage(0, 1), calorieAverage(listOf(kcalDay("2026-12-09", 0)), today))
    }

    @Test
    fun flatWeightGivesNoChange() {
        val days = listOf(weightDay("2026-12-02", 90_000), weightDay("2026-12-01", 90_000))
        assertEquals(TrendChange(0, 1), trendChange(days))
    }

    @Test
    fun trendChangeUsesTheLastSevenWeighedDaysEvenAfterAGap() {
        // Fifteen days, one a week apart: the window counts values, not dates.
        val days = (0 until 15).map {
            weightDay(LocalDate.parse("2026-12-01").minusWeeks(it.toLong()).toString(), 90_000 + it * 100)
        }
        // newest first, each step back is 100 g heavier: now = avg of 0..6, earlier = avg of 7..13
        assertEquals(TrendChange(-700, 7), trendChange(days))
    }
}
