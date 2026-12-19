package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ChartDataTest {
    private val start = LocalDate.parse("2026-11-01")
    private val plain = TrendSettings(smoothing = 1, prediction = 14)

    private fun day(offset: Int, grams: List<Int> = emptyList(), kcal: List<Int> = emptyList()): DaySummary {
        val date = start.plusDays(offset.toLong())
        return DaySummary(
            date,
            grams.mapIndexed { i, g -> WeighIn(offset * 10L + i + 1, date.atTime(7 + i, 0), g) },
            kcal.mapIndexed { i, k -> CalorieEntry(offset * 10L + i + 1, date, k, k.toString()) },
        )
    }

    /** One weigh-in a day from [start]; [gramsPerDay] is added each day. Newest first. */
    private fun daily(startGrams: Int, gramsPerDay: Int, count: Int): List<DaySummary> =
        (0 until count).map { day(it, listOf(startGrams + gramsPerDay * it)) }.reversed()

    private fun date(offset: Int) = start.plusDays(offset.toLong())

    @Test
    fun noDataGivesEmptyCharts() {
        val data = chartData(emptyList(), start, plain)
        assertTrue(data.days.isEmpty())
        assertTrue(data.trend.isEmpty())
        assertTrue(data.projection.isEmpty())
        assertTrue(data.calories.isEmpty())
        assertNull(data.goal)
        assertNull(data.firstDate)
        assertEquals(start, data.lastDate)
        assertNull(data.weightExtent(start, start))
        assertNull(data.calorieMax(start, start))
    }

    @Test
    fun eachDayHasAllItsWeighInsOldestFirstUpToToday() {
        val days = listOf(day(3, listOf(70_000)), day(2, listOf(81_000, 80_000)), day(0, listOf(79_000)))
        val data = chartData(days, date(2), plain)
        assertEquals(listOf(date(0), date(2)), data.days.map { it.date })
        assertEquals(listOf(79_000), data.days[0].weighIns)
        assertEquals(listOf(81_000, 80_000), data.days[1].weighIns)
        // The trend counts the day's average, as on the Statistics screen.
        assertEquals(80_500.0, data.days[1].trendGrams, 0.01)
        assertEquals(date(0), data.firstDate)
    }

    @Test
    fun barReachesFromTheTrendToTheFurthestWeighIn() {
        // Smoothing 2: day 2's trend is the average of 80 and 82, so 81 kg.
        val settings = TrendSettings(smoothing = 2, prediction = 14)
        val above = chartData(listOf(day(2, listOf(82_000)), day(0, listOf(80_000))), date(2), settings).days[1]
        assertEquals(81_000.0, above.lowGrams, 0.01)
        assertEquals(82_000.0, above.highGrams, 0.01)
        val below = chartData(listOf(day(2, listOf(78_000)), day(0, listOf(80_000))), date(2), settings).days[1]
        assertEquals(78_000.0, below.lowGrams, 0.01)
        assertEquals(79_000.0, below.highGrams, 0.01)
        // Weigh-ins on both sides of the trend: the bar crosses the line. Day 2 averages 82.
        val across = chartData(listOf(day(2, listOf(80_500, 83_500)), day(0, listOf(80_000))), date(2), settings).days[1]
        assertEquals(81_000.0, across.trendGrams, 0.01)
        assertEquals(80_500.0, across.lowGrams, 0.01)
        assertEquals(83_500.0, across.highGrams, 0.01)
    }

    @Test
    fun extentCountsEveryWeighInNotOnlyTheAverage() {
        val data = chartData(listOf(day(0, listOf(79_000, 82_000))), date(0), plain)
        assertEquals(Extent(79_000.0, 82_000.0), data.weightExtent(date(0), date(0)))
    }

    @Test
    fun trendOnEachDayUsesTheValuesUpToIt() {
        val days = listOf(day(4, listOf(84_000)), day(2, listOf(82_000)), day(0, listOf(80_000)))
        val data = chartData(days, date(4), TrendSettings(smoothing = 2, prediction = 14))
        assertEquals(
            listOf(ChartPoint(date(0), 80_000.0), ChartPoint(date(2), 81_000.0), ChartPoint(date(4), 83_000.0)),
            data.trend,
        )
    }

    @Test
    fun projectionRunsFromTheLatestTrendToTheLongestHorizon() {
        // 100 g a day down: 700 g a week, so 12 weeks later 8.4 kg lower.
        val data = chartData(daily(90_000, -100, 15), date(14), plain)
        assertEquals(2, data.projection.size)
        assertEquals(ChartPoint(date(14), 88_600.0), data.projection[0])
        assertEquals(date(14 + 84), data.projection[1].date)
        assertEquals(80_200.0, data.projection[1].grams, 0.01)
        assertEquals(date(14 + 84), data.lastDate)
    }

    @Test
    fun noProjectionWithOneValue() {
        val data = chartData(listOf(day(0, listOf(80_000))), date(5), plain)
        assertTrue(data.projection.isEmpty())
        assertEquals(date(5), data.lastDate)
    }

    @Test
    fun caloriesAreDailyTotalsWithTodayMarked() {
        val days = listOf(
            day(3, kcal = listOf(500)),
            day(2, kcal = listOf(400, 600)),
            day(1, grams = listOf(80_000)),
            day(0, kcal = listOf(0)),
        )
        val data = chartData(days, date(2), plain, calorieTargetKcal = 2_000)
        assertEquals(
            listOf(CalorieBar(date(0), 0, partial = false), CalorieBar(date(2), 1_000, partial = true)),
            data.calories,
        )
        assertEquals(date(0), data.firstDate)
        assertEquals(2_000, data.calorieMax(date(0), date(2)))
        assertEquals(1_000, data.copy(calorieTargetKcal = null).calorieMax(date(0), date(2)))
        // A guessed day's bar says so
        val guessed = DaySummary(date(0), emptyList(), listOf(CalorieEntry(0, date(0), 3_000, "3000", guess = true)))
        assertEquals(
            CalorieBar(date(0), 3_000, partial = false, guess = true),
            chartData(days.dropLast(1) + guessed, date(2), plain).calories.first(),
        )
    }

    @Test
    fun loseGoalDrawsThePlannedPathToTheTarget() {
        // 90 kg to 86 kg at 500 g a week: 8 weeks.
        val goal = Goal(type = GoalType.LOSE, startDate = start, targetGrams = 86_000, weeklyRateGrams = 500)
        val chartGoal = chartData(daily(90_000, -100, 15), date(14), plain, goal).goal!!
        assertEquals(
            listOf(ChartPoint(start, 90_000.0), ChartPoint(date(56), 86_000.0)),
            chartGoal.plannedPath,
        )
        assertEquals(date(56), chartGoal.targetFrom)
        assertNull(chartGoal.band)
    }

    @Test
    fun goalWithoutAPlanOnlyHasTheTargetLine() {
        val goal = Goal(type = GoalType.GAIN, startDate = start, targetGrams = 95_000, weeklyRateGrams = 0)
        val chartGoal = chartData(daily(90_000, 100, 5), date(4), plain, goal).goal!!
        assertTrue(chartGoal.plannedPath.isEmpty())
        assertEquals(start, chartGoal.targetFrom)
    }

    @Test
    fun maintainGoalHasABand() {
        val goal = Goal(type = GoalType.MAINTAIN, startDate = start, targetGrams = 80_000, rangeGrams = 1_500)
        val chartGoal = chartData(daily(80_000, 0, 3), date(2), plain, goal).goal!!
        assertEquals(WeightBand(78_500, 81_500), chartGoal.band)
        assertTrue(chartGoal.plannedPath.isEmpty())
    }

    @Test
    fun endedGoalIsNotDrawn() {
        val goal = Goal(type = GoalType.MAINTAIN, startDate = start, endDate = date(1), targetGrams = 80_000)
        assertNull(chartData(daily(80_000, 0, 3), date(2), plain, goal).goal)
    }

    @Test
    fun extentCutsLinesAtTheWindowEdges() {
        // Dots at 0 and 10 days, the projection falling 100 g a day from day 10.
        val days = listOf(day(10, listOf(85_000)), day(0, listOf(86_000)))
        val data = chartData(days, date(10), plain)
        // Days 20 to 30 hold only the projection: 1 kg and 2 kg below the last value.
        val extent = data.weightExtent(date(20), date(30))!!
        assertEquals(83_000.0, extent.min, 0.01)
        assertEquals(84_000.0, extent.max, 0.01)
        // Days 2 to 5: no dots, the trend line between them.
        val between = data.weightExtent(date(2), date(5))!!
        assertEquals(85_500.0, between.min, 0.01)
        assertEquals(85_800.0, between.max, 0.01)
    }

    @Test
    fun extentCountsTheGoalOnlyWhenAsked() {
        val goal = Goal(type = GoalType.MAINTAIN, startDate = start, targetGrams = 80_000, rangeGrams = 1_000)
        val data = chartData(daily(85_000, 0, 3), date(2), plain, goal)
        assertEquals(Extent(79_000.0, 85_000.0), data.weightExtent(date(0), date(2)))
        assertEquals(Extent(85_000.0, 85_000.0), data.weightExtent(date(0), date(2), includeGoal = false))
    }
}
