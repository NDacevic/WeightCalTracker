package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.ChartDay
import dev.nebojsadacevic.weightcaltracker.domain.Extent
import dev.nebojsadacevic.weightcaltracker.ui.chart.ChartRange
import dev.nebojsadacevic.weightcaltracker.ui.chart.MIN_CALORIE_TOP
import dev.nebojsadacevic.weightcaltracker.ui.chart.MIN_SPAN_DAYS
import dev.nebojsadacevic.weightcaltracker.ui.chart.calorieStep
import dev.nebojsadacevic.weightcaltracker.ui.chart.calorieTop
import dev.nebojsadacevic.weightcaltracker.ui.chart.dayDetailAlpha
import dev.nebojsadacevic.weightcaltracker.ui.chart.TimeStep
import dev.nebojsadacevic.weightcaltracker.ui.chart.TimeUnit
import dev.nebojsadacevic.weightcaltracker.ui.chart.Viewport
import dev.nebojsadacevic.weightcaltracker.ui.chart.nearestDay
import dev.nebojsadacevic.weightcaltracker.ui.chart.timeStep
import dev.nebojsadacevic.weightcaltracker.ui.chart.timeTicks
import dev.nebojsadacevic.weightcaltracker.ui.chart.weightRange
import dev.nebojsadacevic.weightcaltracker.ui.chart.weightStep
import dev.nebojsadacevic.weightcaltracker.ui.chart.gridTicks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class ChartScaleTest {
    private val day0 = LocalDate.parse("2026-01-01")
    private fun epoch(offset: Int) = day0.toEpochDay() + offset.toDouble()
    private val bounds = Viewport.bounds(day0, day0.plusDays(364))

    @Test
    fun boundsReachHalfADayPastTheDataAndAtLeastAWeek() {
        assertEquals(Viewport(epoch(0) - 0.5, epoch(364) + 0.5), bounds)
        val oneDay = Viewport.bounds(day0, day0)
        assertEquals(MIN_SPAN_DAYS, oneDay.span, 1e-9)
    }

    @Test
    fun panningStopsAtTheEdges() {
        val window = Viewport(epoch(100), epoch(130))
        assertEquals(Viewport(epoch(110), epoch(140)), window.pannedBy(10.0, bounds))
        val atStart = window.pannedBy(-1_000.0, bounds)
        assertEquals(bounds.start, atStart.start, 1e-9)
        assertEquals(30.0, atStart.span, 1e-9)
        assertEquals(bounds.end, window.pannedBy(1_000.0, bounds).end, 1e-9)
    }

    @Test
    fun zoomingKeepsTheFocusInPlaceAndStaysWithinLimits() {
        val window = Viewport(epoch(100), epoch(140))
        // Twice as close around day 110, a quarter of the way in: it stays a quarter in.
        val closer = window.zoomedBy(2.0, epoch(110), bounds)
        assertEquals(Viewport(epoch(105), epoch(125)), closer)
        assertEquals(MIN_SPAN_DAYS, window.zoomedBy(100.0, epoch(120), bounds).span, 1e-9)
        assertEquals(bounds, window.zoomedBy(0.001, epoch(120), bounds))
    }

    @Test
    fun opensOnTheLastThreeMonthsAndTwoWeeksAhead() {
        val today = day0.plusDays(200)
        val opening = Viewport.of(ChartRange.THREE_MONTHS, today, bounds)
        assertEquals(today.toEpochDay() + 14.5, opening.end, 1e-9)
        assertEquals(90.0, opening.span, 1e-9)
        // With little data it shows all of it.
        val small = Viewport.bounds(day0, day0.plusDays(20))
        assertEquals(small, Viewport.of(ChartRange.THREE_MONTHS, day0.plusDays(20), small))
    }

    @Test
    fun eachRangeEndsALittleAfterTodayAndAllShowsEverything() {
        val today = day0.plusDays(300)
        val month = Viewport.of(ChartRange.ONE_MONTH, today, bounds)
        assertEquals(today.toEpochDay() + 7.5, month.end, 1e-9)
        assertEquals(30.0, month.span, 1e-9)
        val year = Viewport.of(ChartRange.ONE_YEAR, day0.plusDays(364), Viewport.bounds(day0, day0.plusDays(800)))
        assertEquals(day0.plusDays(364).toEpochDay() + 56.5, year.end, 1e-9)
        assertEquals(365.0, year.span, 1e-9)
        assertEquals(bounds, Viewport.of(ChartRange.ALL, today, bounds))
        // A year near the end of the data is pushed back so it stays inside it.
        val late = Viewport.of(ChartRange.ONE_YEAR, day0.plusDays(364), bounds)
        assertEquals(bounds, late)
    }

    @Test
    fun movingTowardsAnotherWindowAndTheWholeDaysShown() {
        val a = Viewport(epoch(0) - 0.5, epoch(10) + 0.5)
        val b = Viewport(epoch(20) - 0.5, epoch(40) + 0.5)
        assertEquals(a, a.towards(b, 0f))
        assertEquals(b, a.towards(b, 1f))
        assertEquals(Viewport(epoch(10) - 0.5, epoch(25) + 0.5), a.towards(b, 0.5f))
        assertEquals(day0, a.firstWholeDate)
        assertEquals(day0.plusDays(10), a.lastWholeDate)
        // A day cut in half at either edge is not wholly shown.
        val cut = Viewport(epoch(0), epoch(10))
        assertEquals(day0.plusDays(1), cut.firstWholeDate)
        assertEquals(day0.plusDays(9), cut.lastWholeDate)
    }

    @Test
    fun theTimeStepGrowsWithTheSpan() {
        assertEquals(TimeStep(TimeUnit.DAY, 1), timeStep(7.0, 7))
        assertEquals(TimeStep(TimeUnit.DAY, 2), timeStep(10.0, 5))
        assertEquals(TimeStep(TimeUnit.WEEK, 1), timeStep(30.0, 5))
        assertEquals(TimeStep(TimeUnit.MONTH, 1), timeStep(90.0, 5))
        assertEquals(TimeStep(TimeUnit.MONTH, 3), timeStep(365.0, 5))
        assertEquals(TimeStep(TimeUnit.YEAR, 1), timeStep(4 * 365.0, 5))
    }

    @Test
    fun weekTicksFallOnMondays() {
        val ticks = timeTicks(Viewport(epoch(0), epoch(30)), TimeStep(TimeUnit.WEEK, 1))
        assertTrue(ticks.all { it.dayOfWeek == DayOfWeek.MONDAY })
        // 1 January 2026 is a Thursday, so the first Monday is the 5th.
        assertEquals(LocalDate.parse("2026-01-05"), ticks.first())
        assertEquals(4, ticks.size)
    }

    @Test
    fun ticksStayPutWhileTheChartMoves() {
        val step = TimeStep(TimeUnit.WEEK, 2)
        val a = timeTicks(Viewport(epoch(0), epoch(60)), step).toSet()
        val b = timeTicks(Viewport(epoch(7), epoch(67)), step).toSet()
        assertTrue((a intersect b).isNotEmpty())
        assertEquals(a.filter { it >= day0.plusDays(7) }, b.filter { it <= day0.plusDays(60) }.sorted())
    }

    @Test
    fun monthAndYearTicksAreFirstDays() {
        val quarters = timeTicks(Viewport(epoch(-40), epoch(400)), TimeStep(TimeUnit.MONTH, 3))
        assertEquals(
            listOf("2026-01-01", "2026-04-01", "2026-07-01", "2026-10-01", "2027-01-01").map(LocalDate::parse),
            quarters,
        )
        val years = timeTicks(Viewport(LocalDate.parse("2019-06-01").toEpochDay().toDouble(), epoch(0)), TimeStep(TimeUnit.YEAR, 5))
        assertEquals(listOf(LocalDate.parse("2020-01-01"), LocalDate.parse("2025-01-01")), years)
    }

    @Test
    fun weightRangeHasRoomAndAMinimumSpan() {
        val steady = weightRange(Extent(80_000.0, 80_000.0))
        assertEquals(80_000.0, (steady.min + steady.max) / 2, 1e-9)
        assertTrue(steady.max - steady.min >= 1_000.0)
        val wide = weightRange(Extent(78_000.0, 82_000.0))
        assertTrue(wide.min < 78_000.0 && wide.max > 82_000.0)
    }

    @Test
    fun gridTicksAreRoundSteps() {
        val range = Extent(79_300.0, 82_700.0)
        assertEquals(1_000, weightStep(range, 5))
        assertEquals(listOf(80_000, 81_000, 82_000), gridTicks(range, 1_000))
        assertEquals(500, weightStep(Extent(80_000.0, 82_000.0), 5))
    }

    @Test
    fun calorieAxisStartsAtZeroWithRoomAboveTheHighestBar() {
        assertEquals(2_750.0, calorieTop(2_500), 1e-9)
        assertEquals(MIN_CALORIE_TOP * 1.1, calorieTop(300), 1e-9)
        assertEquals(MIN_CALORIE_TOP * 1.1, calorieTop(null), 1e-9)
        assertEquals(1_000, calorieStep(2_750.0, 3))
        assertEquals(500, calorieStep(2_750.0, 6))
        assertEquals(listOf(0, 1_000, 2_000), gridTicks(Extent(0.0, 2_750.0), 1_000))
    }

    @Test
    fun aTapPicksTheNearestWeighedDay() {
        val days = listOf(0, 5, 6).map { ChartDay(day0.plusDays(it.toLong()), listOf(80_000), 80_000.0) }
        assertNull(nearestDay(emptyList(), epoch(1)))
        assertEquals(day0, nearestDay(days, epoch(-10))!!.date)
        assertEquals(day0, nearestDay(days, epoch(2))!!.date)
        assertEquals(day0.plusDays(5), nearestDay(days, epoch(4))!!.date)
        assertEquals(day0.plusDays(6), nearestDay(days, epoch(6) + 0.4)!!.date)
        assertEquals(day0.plusDays(6), nearestDay(days, epoch(50))!!.date)
    }

    @Test
    fun barsAndDotsFadeInAsADayGetsWider() {
        // 360 dp phone: about 308 dp of plot, so 90 days is 3,4 dp a day and 30 days 10 dp.
        assertEquals(0f, dayDetailAlpha(308f / 90), 1e-6f)
        assertEquals(0f, dayDetailAlpha(4f), 1e-6f)
        assertEquals(0.5f, dayDetailAlpha(5.5f), 1e-6f)
        assertEquals(1f, dayDetailAlpha(7f), 1e-6f)
        assertEquals(1f, dayDetailAlpha(308f / 30), 1e-6f)
    }
}
