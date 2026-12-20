package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.BackupFailure
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailureReason
import dev.nebojsadacevic.weightcaltracker.domain.CalorieAverage
import dev.nebojsadacevic.weightcaltracker.domain.CalorieNeed
import dev.nebojsadacevic.weightcaltracker.domain.FieldProblem
import dev.nebojsadacevic.weightcaltracker.domain.MonthAverage
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.domain.TrendChange
import org.junit.Assert.assertEquals
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Test

class FormatsTest {
    @Test
    fun signedWeightChange() {
        assertEquals("+0,4 kg", Formats.signedKg(400).en())
        assertEquals("\u22120,4 kg", Formats.signedKg(-400).en())
        assertEquals("+12,0 kg", Formats.signedKg(12_000).en())
    }

    @Test
    fun aChangeThatRoundsToZeroHasNoSign() {
        assertEquals("0,0 kg", Formats.signedKg(0).en())
        assertEquals("0,0 kg", Formats.signedKg(-40).en())
        assertEquals("0,0 kg", Formats.signedKg(40).en())
    }

    @Test
    fun calorieAveragesShowBeforeAndWithToday() {
        val earlier = CalorieAverage(1850, 7)
        val withToday = CalorieAverage(1900, 7)
        assertEquals("Avg 1850 \u2192 1900", Formats.averageKcal(earlier, withToday)?.en())
        assertEquals("Avg 1850", Formats.averageKcal(earlier, null)?.en())
        assertEquals("Avg 1900 incl. today", Formats.averageKcal(null, withToday)?.en())
        assertEquals(null, Formats.averageKcal(null, null)?.en())
    }

    @Test
    fun guessedCaloriesHaveATilde() {
        assertEquals("2500 kcal", Formats.kcal(2500).en())
        assertEquals("~2500 kcal", Formats.kcal(2500, guess = true).en())
    }

    @Test
    fun todayComparedWithTheAverage() {
        val average = CalorieAverage(2375, 4)
        assertEquals("1875 kcal below avg", Formats.kcalFromAverage(500, average).en())
        assertEquals("125 kcal above avg", Formats.kcalFromAverage(2500, average).en())
        assertEquals("At the avg", Formats.kcalFromAverage(2375, average).en())
    }

    @Test
    fun weeksUntilAGoalAreRoundedUp() {
        val today = LocalDate.parse("2026-12-11")
        assertEquals("~16 wks", Formats.weeksUntil(today.plusDays(110), today).en())
        assertEquals("~1 wk", Formats.weeksUntil(today.plusDays(3), today).en())
        assertEquals("~1 wk", Formats.weeksUntil(today, today).en())
    }

    @Test
    fun calorieNeedSaysWhatToEatAndWhatIsLeft() {
        assertEquals("Eat 2600", Formats.calorieNeed(CalorieNeed(2000, 2600, 0)).en())
        assertEquals("Eat 2600 \u00b7 1400 left", Formats.calorieNeed(CalorieNeed(2000, 2600, 1200)).en())
        assertEquals("2600 reached", Formats.calorieNeed(CalorieNeed(2000, 2600, 2600)).en())
        assertEquals("1000 over target", Formats.calorieNeed(CalorieNeed(2000, 0, 0, surplusKcal = 1000)).en())
        assertEquals("1450 over target", Formats.calorieNeed(CalorieNeed(2000, 0, 450, surplusKcal = 1000)).en())
        // Eating past what was left puts the period over the target as well.
        assertEquals("100 over target", Formats.calorieNeed(CalorieNeed(2000, 2600, 2700)).en())
    }

    @Test
    fun trendShowsTheChangeAndItsWindow() {
        assertEquals("+0,4 kg (7 days)", Formats.trend(TrendChange(400, 7)).en())
        assertEquals("\u22120,4 kg (3 days)", Formats.trend(TrendChange(-400, 3)).en())
        assertEquals("+0,4 kg (1 day)", Formats.trend(TrendChange(400, 1)).en())
    }

    @Test
    fun aTinyTrendChangeIsSteady() {
        assertEquals("Steady (7 days)", Formats.trend(TrendChange(0, 7)).en())
        assertEquals("Steady (1 day)", Formats.trend(TrendChange(-49, 1)).en())
        assertEquals("+0,1 kg (1 day)", Formats.trend(TrendChange(50, 1)).en())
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
        assertEquals("\u22120,35 kg/week", Formats.weeklyRate(-350.0).en())
        assertEquals("+0,70 kg/week", Formats.weeklyRate(700.0).en())
        assertEquals("0,00 kg/week", Formats.weeklyRate(0.0).en())
        assertEquals("0,00 kg/week", Formats.weeklyRate(-2.0).en())
        assertEquals("\u22120,01 kg/week", Formats.weeklyRate(-6.0).en())
    }

    @Test
    fun shortDateIsDayAndMonth() {
        assertEquals("1 Dec", Formats.shortDate(java.time.LocalDate.parse("2026-12-01")))
        assertEquals("28 Nov", Formats.shortDate(java.time.LocalDate.parse("2026-11-28")))
    }

    private val start = java.time.LocalDate.parse("2026-11-01")
    private val settings = dev.nebojsadacevic.weightcaltracker.domain.TrendSettings(smoothing = 1, prediction = 14)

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
        assertEquals("Lose · by 9 Feb 2027", Formats.goalSummary(p).en())
        assertEquals("8,6 kg", Formats.goalDistance(p).en())
        assertEquals("Faster than planned", Formats.goalStatusText(p).en())
        assertEquals("\u22120,70 kg/week", Formats.weeklyRate(Formats.displayedRate(p)!!).en())
    }

    @Test
    fun goalCardWithoutAnEstimateOrWhenReached() {
        val wrong = progress(dev.nebojsadacevic.weightcaltracker.domain.GoalType.LOSE, 80_000, daily(90_000, 50, 15))
        assertEquals("Lose · no estimate", Formats.goalSummary(wrong).en())
        assertEquals("Wrong direction", Formats.goalStatusText(wrong).en())
        assertEquals("+0,35 kg/week", Formats.weeklyRate(Formats.displayedRate(wrong)!!).en())
        val reached = progress(dev.nebojsadacevic.weightcaltracker.domain.GoalType.LOSE, 89_000, daily(90_000, -100, 15))
        assertEquals("Lose · reached", Formats.goalSummary(reached).en())
        assertEquals("0,0 kg", Formats.goalDistance(reached).en())
        assertEquals("Target reached", Formats.goalStatusText(reached).en())
        assertEquals("\u22120,70 kg/week", Formats.weeklyRate(Formats.displayedRate(reached)!!).en())
    }

    @Test
    fun goalCardForAGainGoalShowsTheRateAsItMoves() {
        val p = progress(dev.nebojsadacevic.weightcaltracker.domain.GoalType.GAIN, 95_000, daily(90_000, 100, 15))
        assertEquals("3,6 kg", Formats.goalDistance(p).en())
        assertEquals("Faster than planned", Formats.goalStatusText(p).en())
        assertEquals("+0,70 kg/week", Formats.weeklyRate(Formats.displayedRate(p)!!).en())
    }

    @Test
    fun goalCardForMaintain() {
        val above = progress(dev.nebojsadacevic.weightcaltracker.domain.GoalType.MAINTAIN, 90_000, daily(90_500, 0, 15))
        assertEquals("Maintain", Formats.goalSummary(above).en())
        assertEquals("+0,5 kg", Formats.goalDistance(above).en())
        assertEquals("In range", Formats.goalStatusText(above).en())
        assertEquals("0,00 kg/week", Formats.weeklyRate(Formats.displayedRate(above)!!).en())
        val below = progress(dev.nebojsadacevic.weightcaltracker.domain.GoalType.MAINTAIN, 90_000, daily(88_000, 0, 15))
        assertEquals("\u22122,0 kg", Formats.goalDistance(below).en())
        assertEquals("Out of range", Formats.goalStatusText(below).en())
        assertEquals("0,00 kg/week", Formats.weeklyRate(Formats.displayedRate(below)!!).en())
        val exact = progress(dev.nebojsadacevic.weightcaltracker.domain.GoalType.MAINTAIN, 90_000, daily(90_000, 0, 15))
        assertEquals("0,0 kg", Formats.goalDistance(exact).en())
    }

    @Test
    fun problemsWithTypedValuesInWords() {
        assertEquals("Required", Formats.problem(FieldProblem.Required).en())
        assertEquals("Not a complete calculation", Formats.problem(FieldProblem.Incomplete).en())
        assertEquals("Cannot be negative", Formats.problem(FieldProblem.Negative).en())
        assertEquals("Must be between 1 and 500 kg", Formats.problem(FieldProblem.OutOfRange(NumberField.WEIGHT, 1, 500)).en())
        assertEquals("Must be between 1 and 75 %", Formats.problem(FieldProblem.OutOfRange(NumberField.BODY_FAT, 1, 75)).en())
        assertEquals("Must be at least 0,1 kg", Formats.problem(FieldProblem.BelowOneTenthKg).en())
        assertEquals("At most 2 kg", Formats.problem(FieldProblem.AboveKg(2)).en())
    }

    @Test
    fun goalsAndDatesInWords() {
        val today = java.time.LocalDate.parse("2026-12-10")
        assertEquals("Today", Formats.relativeDate(today, today).en())
        assertEquals("Yesterday", Formats.relativeDate(today.minusDays(1), today).en())
        assertEquals("Last: 95,4 kg, Today", Formats.lastWeight(95_400, today, today).en())
        assertEquals(
            "Maintain · 90,0 kg",
            Formats.goal(dev.nebojsadacevic.weightcaltracker.domain.Goal(
                type = dev.nebojsadacevic.weightcaltracker.domain.GoalType.MAINTAIN, startDate = today, targetGrams = 90_000,
            )).en(),
        )
        assertEquals(
            "Lose · 80,0 kg",
            Formats.goal(dev.nebojsadacevic.weightcaltracker.domain.Goal(
                type = dev.nebojsadacevic.weightcaltracker.domain.GoalType.LOSE, startDate = today, targetGrams = 80_000,
            )).en(),
        )
    }

    @Test
    fun caloriesWithASignAndProjectionsOnOneLine() {
        assertEquals("+2710", Formats.signedKcal(2710))
        assertEquals("\u2212700", Formats.signedKcal(-700))
        assertEquals("0", Formats.signedKcal(0))
        assertEquals("25 May 2027", Formats.dateWithoutWeekday(java.time.LocalDate.parse("2027-05-25")))
        val today = java.time.LocalDate.parse("2026-12-10")
        assertEquals(
            "2w: 96,2 · 4w: 96,3 · 12w: 96,5 kg",
            Formats.projections(
                listOf(
                    dev.nebojsadacevic.weightcaltracker.domain.Projection(2, today, 96_200),
                    dev.nebojsadacevic.weightcaltracker.domain.Projection(4, today, 96_300),
                    dev.nebojsadacevic.weightcaltracker.domain.Projection(12, today, 96_450),
                ),
            ).en(),
        )
    }

    @Test
    fun aMonthsAveragesWithOrWithoutAvg() {
        val both = MonthAverage(grams = 96_440, kcal = 2812)
        assertEquals("96,4 kg · 2812 kcal avg", Formats.monthAverage(both, avg = true)!!.en())
        assertEquals("96,4 kg · 2812 kcal", Formats.monthAverage(both, avg = false)!!.en())
        val kcalOnly = MonthAverage(grams = null, kcal = 2000)
        assertEquals("2000 kcal avg", Formats.monthAverage(kcalOnly, avg = true)!!.en())
        assertEquals(null, Formats.monthAverage(MonthAverage(null, null), avg = true))
    }

    @Test
    fun theDailyBackupSaysWhenItLastWorkedAndWhyItFailed() {
        val today = LocalDate.parse("2026-12-19")
        assertEquals("No backup yet", Formats.lastBackup(null, today).en())
        assertEquals("Last backup: Today at 04:00", Formats.lastBackup(LocalDateTime.parse("2026-12-19T04:00:07"), today).en())
        assertEquals(
            "Failed: Yesterday at 04:01. The file could not be saved. The phone may be full.",
            Formats.backupFailed(BackupFailure(LocalDateTime.parse("2026-12-18T04:01"), BackupFailureReason.NOT_SAVED), today).en(),
        )
    }
}
