package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.CalorieAverage
import dev.nebojsadacevic.weightcaltracker.domain.CalorieNeed
import dev.nebojsadacevic.weightcaltracker.domain.TrendChange
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatsTest {
    @Test
    fun signedWeightChange() {
        assertEquals("+0.4 kg", Formats.signedKg(400))
        assertEquals("\u22120.4 kg", Formats.signedKg(-400))
        assertEquals("+12.0 kg", Formats.signedKg(12_000))
    }

    @Test
    fun aChangeThatRoundsToZeroHasNoSign() {
        assertEquals("0.0 kg", Formats.signedKg(0))
        assertEquals("0.0 kg", Formats.signedKg(-40))
        assertEquals("0.0 kg", Formats.signedKg(40))
    }

    @Test
    fun calorieAverageIsShort() {
        assertEquals("Avg. 1850 kcal (7 days)", Formats.averageKcal(CalorieAverage(1850, 7)))
        assertEquals("Avg. 0 kcal (3 days)", Formats.averageKcal(CalorieAverage(0, 3)))
        assertEquals("Avg. 900 kcal (1 day)", Formats.averageKcal(CalorieAverage(900, 1)))
    }

    @Test
    fun averageWithTodayIsLabelled() {
        assertEquals("Avg. incl. today 1850 kcal (7 days)", Formats.averageKcalWithToday(CalorieAverage(1850, 7)))
        assertEquals("Avg. incl. today 900 kcal (1 day)", Formats.averageKcalWithToday(CalorieAverage(900, 1)))
    }

    @Test
    fun calorieNeedSaysWhatToEatAndWhatIsLeft() {
        assertEquals(
            "To average 2000: eat 2600 kcal today",
            Formats.calorieNeed(CalorieNeed(2000, 2600, 0, false)),
        )
        assertEquals(
            "To average 2000: eat 2600 kcal today (1400 left)",
            Formats.calorieNeed(CalorieNeed(2000, 2600, 1200, false)),
        )
        assertEquals(
            "To average 2000: 2600 kcal reached",
            Formats.calorieNeed(CalorieNeed(2000, 2600, 2700, false)),
        )
        assertEquals(
            "Over the 2000 kcal average even with nothing more today",
            Formats.calorieNeed(CalorieNeed(2000, 0, 0, true)),
        )
    }

    @Test
    fun trendShowsTheChangeAndItsWindow() {
        assertEquals("+0.4 kg (7 days)", Formats.trend(TrendChange(400, 7)))
        assertEquals("\u22120.4 kg (3 days)", Formats.trend(TrendChange(-400, 3)))
        assertEquals("+0.4 kg (1 day)", Formats.trend(TrendChange(400, 1)))
    }

    @Test
    fun aTinyTrendChangeIsSteady() {
        assertEquals("Steady (7 days)", Formats.trend(TrendChange(0, 7)))
        assertEquals("Steady (1 day)", Formats.trend(TrendChange(-49, 1)))
        assertEquals("+0.1 kg (1 day)", Formats.trend(TrendChange(50, 1)))
    }

    @Test
    fun dayNumberAndWeekdayAreSeparate() {
        val date = java.time.LocalDate.parse("2026-12-01")
        assertEquals("1", Formats.dayNumber(date))
        assertEquals("Tue", Formats.weekday(date))
        assertEquals("31", Formats.dayNumber(java.time.LocalDate.parse("2026-12-31")))
        assertEquals("Thu", Formats.weekday(java.time.LocalDate.parse("2026-12-31")))
    }

    @Test
    fun weeklyRateHasTwoDecimalsAndASign() {
        assertEquals("\u22120.35 kg/week", Formats.weeklyRate(-350.0))
        assertEquals("+0.70 kg/week", Formats.weeklyRate(700.0))
        assertEquals("0.00 kg/week", Formats.weeklyRate(0.0))
        assertEquals("0.00 kg/week", Formats.weeklyRate(-2.0))
        assertEquals("\u22120.01 kg/week", Formats.weeklyRate(-6.0))
    }

    @Test
    fun shortDateIsDayAndMonth() {
        assertEquals("1 Dec", Formats.shortDate(java.time.LocalDate.parse("2026-12-01")))
        assertEquals("28 Nov", Formats.shortDate(java.time.LocalDate.parse("2026-11-28")))
    }

    private val start = java.time.LocalDate.parse("2026-11-01")
    private val settings = dev.nebojsadacevic.weightcaltracker.domain.StatSettings(smoothing = 1, prediction = 14)

    private fun daily(startGrams: Int, gramsPerDay: Int, count: Int) = (0 until count).map { i ->
        val date = start.plusDays(i.toLong())
        dev.nebojsadacevic.weightcaltracker.domain.DaySummary(
            date,
            listOf(dev.nebojsadacevic.weightcaltracker.domain.WeighIn(i + 1L, date.atTime(7, 0), startGrams + gramsPerDay * i)),
            emptyList(),
        )
    }.reversed()

    private fun progress(
        type: dev.nebojsadacevic.weightcaltracker.domain.GoalType,
        target: Int,
        days: List<dev.nebojsadacevic.weightcaltracker.domain.DaySummary>,
        range: Int = 1_000,
    ) = dev.nebojsadacevic.weightcaltracker.domain.goalProgress(
        dev.nebojsadacevic.weightcaltracker.domain.Goal(
            type = type, startDate = start, targetGrams = target, weeklyRateGrams = 500, rangeGrams = range,
        ),
        days, start.plusDays(14), settings,
    )!!

    @Test
    fun goalCardForALoseGoal() {
        val p = progress(dev.nebojsadacevic.weightcaltracker.domain.GoalType.LOSE, 80_000, daily(90_000, -100, 15))
        assertEquals("Lose · by 9 Feb 2027", Formats.goalSummary(p))
        assertEquals("8.6 kg" to "to 80.0 kg", Formats.goalDistance(p))
        assertEquals("Faster than planned · \u22120.70 kg/week", Formats.goalStatus(p))
    }

    @Test
    fun goalCardWithoutAnEstimateOrWhenReached() {
        val wrong = progress(dev.nebojsadacevic.weightcaltracker.domain.GoalType.LOSE, 80_000, daily(90_000, 50, 15))
        assertEquals("Lose · no estimate", Formats.goalSummary(wrong))
        assertEquals("Wrong direction · +0.35 kg/week", Formats.goalStatus(wrong))
        val reached = progress(dev.nebojsadacevic.weightcaltracker.domain.GoalType.LOSE, 89_000, daily(90_000, -100, 15))
        assertEquals("Lose · reached", Formats.goalSummary(reached))
        assertEquals("0.0 kg" to "to 89.0 kg", Formats.goalDistance(reached))
        assertEquals("Target reached · \u22120.70 kg/week", Formats.goalStatus(reached))
    }

    @Test
    fun goalCardForAGainGoalShowsTheRateAsItMoves() {
        val p = progress(dev.nebojsadacevic.weightcaltracker.domain.GoalType.GAIN, 95_000, daily(90_000, 100, 15))
        assertEquals("3.6 kg" to "to 95.0 kg", Formats.goalDistance(p))
        assertEquals("Faster than planned · +0.70 kg/week", Formats.goalStatus(p))
    }

    @Test
    fun goalCardForMaintain() {
        val above = progress(dev.nebojsadacevic.weightcaltracker.domain.GoalType.MAINTAIN, 90_000, daily(90_500, 0, 15))
        assertEquals("Maintain", Formats.goalSummary(above))
        assertEquals("0.5 kg" to "above 90.0 kg", Formats.goalDistance(above))
        assertEquals("In range · 0.00 kg/week", Formats.goalStatus(above))
        val below = progress(dev.nebojsadacevic.weightcaltracker.domain.GoalType.MAINTAIN, 90_000, daily(88_000, 0, 15))
        assertEquals("2.0 kg" to "below 90.0 kg", Formats.goalDistance(below))
        assertEquals("Out of range · 0.00 kg/week", Formats.goalStatus(below))
        val exact = progress(dev.nebojsadacevic.weightcaltracker.domain.GoalType.MAINTAIN, 90_000, daily(90_000, 0, 15))
        assertEquals("0.0 kg" to "from 90.0 kg", Formats.goalDistance(exact))
    }
}
