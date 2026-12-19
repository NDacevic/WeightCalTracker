package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatisticsTest {
    private val today = LocalDate.parse("2026-12-10")

    /** The window Today used before the settings existed, and the default smoothing. */
    private val window = 7

    // The calorie card's figures, each taken from the one summary the screens use.
    private fun recentAverage(days: List<DaySummary>, today: LocalDate, weeks: Int = DEFAULT_CALORIE_WEEKS) =
        calorieSummary(days, today, weeks).average

    private fun recentAverageWithToday(days: List<DaySummary>, today: LocalDate, weeks: Int = DEFAULT_CALORIE_WEEKS) =
        calorieSummary(days, today, weeks).withToday

    private fun calorieNeed(days: List<DaySummary>, today: LocalDate, target: Int, weeks: Int = DEFAULT_CALORIE_WEEKS) =
        calorieSummary(days, today, weeks, target).need!!

    /** The change in trend weight over [window] weighed days, as Today shows it. */
    private fun trendChange(days: List<DaySummary>, window: Int = this.window, weighting: Int = 0): TrendChange? {
        val settings = TrendSettings(smoothing = window, weighting = weighting)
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
        assertEquals(CalorieAverage(1750, 2), calorieAverage(days, today, window))
    }

    @Test
    fun aGuessedDayIsLeftOutOfTheAverageButCountsTowardTheNeed() {
        val guessed = DaySummary(
            LocalDate.parse("2026-12-09"),
            emptyList(),
            listOf(CalorieEntry(1, LocalDate.parse("2026-12-09"), 1000, "1000"), CalorieEntry(2, LocalDate.parse("2026-12-09"), 2500, "2500", guess = true)),
        )
        val days = listOf(guessed, kcalDay("2026-11-30", 2000))
        // Only 30 Nov is counted in the average; a day cannot be half left out.
        assertEquals(CalorieAverage(2000, 1), calorieAverage(days, today, window))
        // The week still has the guessed 3500 eaten: 6000 less 5500.
        assertEquals(CalorieNeed(2000, 500, 0), calorieNeed(days, today, 2000))
    }

    @Test
    fun aFastingDayLoggedAsZeroCounts() {
        val days = listOf(kcalDay("2026-12-09", 0), kcalDay("2026-12-08", 2000))
        assertEquals(CalorieAverage(1000, 2), calorieAverage(days, today, window))
    }

    @Test
    fun theIntervalStartsOnTheMondayOfLastWeek() {
        val monday = LocalDate.parse("2026-11-30")
        assertEquals(monday, recentStart(LocalDate.parse("2026-12-07"))) // a Monday
        assertEquals(monday, recentStart(LocalDate.parse("2026-12-10"))) // a Thursday
        assertEquals(monday, recentStart(LocalDate.parse("2026-12-13"))) // a Sunday
        assertEquals(LocalDate.parse("2026-12-07"), recentStart(LocalDate.parse("2026-12-14")))
    }

    @Test
    fun recentAverageCoversLastMondayUpToYesterday() {
        val days = listOf(
            kcalDay("2026-12-10", 100), // today: left out
            kcalDay("2026-12-09", 3000),
            weightDay("2026-12-08", 90_000), // no calories: skipped
            kcalDay("2026-11-30", 2000),
            kcalDay("2026-11-29", 9000), // the Sunday before the interval: left out
        )
        assertEquals(CalorieAverage(2500, 2), recentAverage(days, today))
    }

    @Test
    fun recentAverageWithTodayAddsTodayToTheSameDays() {
        val days = listOf(
            kcalDay("2026-12-10", 1000),
            kcalDay("2026-12-09", 3000),
            kcalDay("2026-11-30", 2000),
            kcalDay("2026-11-29", 9000),
        )
        assertEquals(CalorieAverage(2000, 3), recentAverageWithToday(days, today))
    }

    @Test
    fun todayAlwaysMovesTheAverageWithIt() {
        // 2800 on every day of the interval, then 2000 today.
        val earlier = (0..9).map { kcalDay(LocalDate.parse("2026-11-30").plusDays(it.toLong()).toString(), 2800) }
        val days = listOf(kcalDay("2026-12-10", 2000)) + earlier.reversed()
        assertEquals(CalorieAverage(2800, 10), recentAverage(days, today))
        assertEquals(CalorieAverage(2727, 11), recentAverageWithToday(days, today))
    }

    @Test
    fun theIntervalIsFourteenDaysOnASundayAndEightOnAMonday() {
        fun logged(from: String, count: Int) =
            (0 until count).map { kcalDay(LocalDate.parse(from).plusDays(it.toLong()).toString(), 2000) }.reversed()
        val sunday = LocalDate.parse("2026-12-13")
        assertEquals(14, recentAverageWithToday(listOf(kcalDay("2026-12-13", 2000)) + logged("2026-11-30", 13), sunday)?.days)
        val monday = LocalDate.parse("2026-12-07")
        // On a Monday the interval is last week's seven days and today.
        assertEquals(8, recentAverageWithToday(listOf(kcalDay("2026-12-07", 2000)) + logged("2026-11-30", 7), monday)?.days)
    }

    @Test
    fun moreWeeksStartThatManyMondaysBack() {
        val thursday = LocalDate.parse("2026-12-10")
        assertEquals(LocalDate.parse("2026-11-30"), recentStart(thursday, 1))
        assertEquals(LocalDate.parse("2026-11-23"), recentStart(thursday, 2))
        assertEquals(LocalDate.parse("2025-12-08"), recentStart(thursday, 52))
    }

    @Test
    fun theAveragesReachBackAsManyWeeksAsAsked() {
        val days = listOf(
            kcalDay("2026-12-10", 2000),
            kcalDay("2026-12-09", 3000),
            kcalDay("2026-11-24", 1000), // two weeks back: only in the longer interval
            kcalDay("2026-11-22", 9000), // the Sunday before that Monday: left out
        )
        assertEquals(CalorieAverage(3000, 1), recentAverage(days, today, 1))
        assertEquals(CalorieAverage(2000, 2), recentAverage(days, today, 2))
        assertEquals(CalorieAverage(2000, 3), recentAverageWithToday(days, today, 2))
        // Three days at 2000 is 6000, and 4000 is already eaten.
        assertEquals(2000, calorieNeed(days, today, 2000, 2).neededKcal)
    }

    @Test
    fun recentAverageWithTodayNeedsCaloriesToday() {
        assertNull(recentAverageWithToday(listOf(kcalDay("2026-12-09", 2000)), today))
    }

    @Test
    fun needIsTheTargetTotalLessTheEarlierDays() {
        val days = listOf(kcalDay("2026-12-09", 1800), kcalDay("2026-11-30", 2000))
        // Three days at 2000 is 6000, and 3800 is already eaten.
        assertEquals(CalorieNeed(2000, 2200, 0), calorieNeed(days, today, 2000))
    }

    @Test
    fun needIgnoresDaysBeforeTheInterval() {
        val days = listOf(kcalDay("2026-12-09", 1000), kcalDay("2026-11-29", 9000))
        assertEquals(3000, calorieNeed(days, today, 2000).neededKcal)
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
        val need = calorieNeed(days, today, 2000)
        assertEquals(0, need.leftKcal)
        // 2200 was needed, so eating 2500 puts the period 300 over.
        assertEquals(300, need.overKcal)
        assertFalse(need.alreadyOver)
    }

    @Test
    fun notOverWhenExactlyOnTheTarget() {
        val days = listOf(kcalDay("2026-12-10", 2200), kcalDay("2026-12-09", 1800))
        assertEquals(0, calorieNeed(days, today, 2000).overKcal)
    }

    @Test
    fun needIsZeroAndFlaggedWhenEarlierDaysAreAlreadyOverTheTarget() {
        val days = listOf(kcalDay("2026-12-09", 5000))
        // Two days at 2000 allow 4000, so 1000 over even eating nothing today.
        val need = calorieNeed(days, today, 2000)
        assertEquals(CalorieNeed(2000, 0, 0, surplusKcal = 1000), need)
        assertTrue(need.alreadyOver)
        assertEquals(1000, need.overKcal)
    }

    @Test
    fun overGrowsWithWhatIsEatenToday() {
        val days = listOf(kcalDay("2026-12-10", 300, 200), kcalDay("2026-12-09", 5000))
        val need = calorieNeed(days, today, 2000)
        assertEquals(1000, need.surplusKcal)
        assertEquals(1500, need.overKcal)
    }

    @Test
    fun notOverWhileTheTargetCanStillBeReached() {
        val need = calorieNeed(listOf(kcalDay("2026-12-09", 1800)), today, 2000)
        assertEquals(0, need.surplusKcal)
        assertEquals(0, need.overKcal)
        assertFalse(need.alreadyOver)
    }

    @Test
    fun theDifferenceIsOverOrUnderTheTargetForTheWholeInterval() {
        // Two days at 2000 allow 4000: 1800 yesterday and 1500 today leave 700 under.
        val under = calorieNeed(listOf(kcalDay("2026-12-10", 1500), kcalDay("2026-12-09", 1800)), today, 2000)
        assertEquals(-700, under.differenceKcal)
        // 5000 yesterday and 500 today are 1500 over.
        val over = calorieNeed(listOf(kcalDay("2026-12-10", 500), kcalDay("2026-12-09", 5000)), today, 2000)
        assertEquals(1500, over.differenceKcal)
        assertEquals(over.overKcal, over.differenceKcal)
        // With nothing logged today, today's allowance counts as still to eat.
        assertEquals(-2200, calorieNeed(listOf(kcalDay("2026-12-09", 1800)), today, 2000).differenceKcal)
    }

    @Test
    fun needAllowsExtremeAmounts() {
        val days = (1..7).map { kcalDay("2026-12-%02d".format(10 - it), 500) }
        assertEquals(12500, calorieNeed(days, today, 2000).neededKcal)
    }

    @Test
    fun todayIsLeftOut() {
        val days = listOf(kcalDay("2026-12-10", 300), kcalDay("2026-12-09", 2000))
        assertEquals(CalorieAverage(2000, 1), calorieAverage(days, today, window))
        assertNull(calorieAverage(listOf(kcalDay("2026-12-10", 300)), today, window))
    }

    @Test
    fun usesOnlyTheLastSevenLoggedDays() {
        val days = (1..9).map { kcalDay("2026-12-0$it", it * 100) }
            .sortedByDescending { it.date }
        // 900, 800, ... 300 are the newest seven
        assertEquals(CalorieAverage(600, 7), calorieAverage(days, today, window))
    }

    @Test
    fun noDataGivesNoAverage() {
        assertNull(calorieAverage(emptyList(), today, window))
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
        assertEquals(CalorieAverage(1000, 1), calorieAverage(days, today, window))
    }

    @Test
    fun aGapBetweenLoggedDaysDoesNotShrinkTheWindow() {
        // Two logged days a month apart still make a two-day average.
        val days = listOf(kcalDay("2026-12-09", 1000), kcalDay("2026-11-01", 2000))
        assertEquals(CalorieAverage(1500, 2), calorieAverage(days, today, window))
    }

    @Test
    fun anOnlyZeroDayAveragesZeroNotNothing() {
        assertEquals(CalorieAverage(0, 1), calorieAverage(listOf(kcalDay("2026-12-09", 0)), today, window))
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

    @Test
    fun eachLoggedDayCountsAtTheTargetItHad() {
        val wednesday = LocalDate.parse("2026-12-16")
        val days = listOf(
            DaySummary(wednesday.minusDays(2), emptyList(), listOf(CalorieEntry(date = wednesday.minusDays(2), kcal = 2000, expression = "2000"))),
            DaySummary(wednesday.minusDays(1), emptyList(), listOf(CalorieEntry(date = wednesday.minusDays(1), kcal = 2600, expression = "2600"))),
        )
        // Monday at the diet's 2000, Tuesday and today at the break's 2600
        val need = calorieSummary(days, wednesday, weeks = 1, targetKcal = 2600) { if (it < wednesday.minusDays(1)) 2000 else 2600 }.need!!
        assertEquals(2600, need.neededKcal)
        // At today's target for every day, Monday would wrongly leave 600 more
        assertEquals(3200, calorieSummary(days, wednesday, weeks = 1, targetKcal = 2600).need!!.neededKcal)
    }
}
