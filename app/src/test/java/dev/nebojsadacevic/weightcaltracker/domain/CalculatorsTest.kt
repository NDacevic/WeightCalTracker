package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalculatorsTest {
    @Test
    fun targetAverageSplitsWhatIsLeftOverTheDaysLeft() {
        assertEquals(TargetAverage.PerDay(2100, 12600), targetAverage(2450, 8, 6, 2300))
        // The spreadsheet's example
        assertEquals(TargetAverage.PerDay(5402, 5402), targetAverage(1783, 6, 1, 2300))
        // Without logged days it is the target itself
        assertEquals(TargetAverage.PerDay(2300, 2300 * 7), targetAverage(0, 0, 7, 2300))
    }

    @Test
    fun targetAverageSaysWhenEvenNothingIsTooMuch() {
        assertEquals(TargetAverage.AlreadyOver(2229, 29), targetAverage(2600, 6, 1, 2200))
        assertNull(targetAverage(2600, 6, 0, 2200))
    }

    @Test
    fun whatIfAverageAddsTheDaysAhead() {
        assertEquals(2300, whatIfAverage(2450, 8, 6, 2100))
        assertEquals(2137, whatIfAverage(2000, 1, 7, 2157))
        assertNull(whatIfAverage(0, 0, 0, 2000))
    }

    @Test
    fun weekSplitGivesTheOtherPart() {
        assertEquals(2105, weekSplit(2361, 3000, FixedPart.WEEKENDS))
        assertEquals(3050, weekSplit(2300, 2000, FixedPart.WEEKDAYS))
        assertEquals(16100, weekTotal(2300))
        // Five weekdays at 4000 are more than the whole week
        assertNull(weekSplit(2300, 4000, FixedPart.WEEKDAYS))
    }

    @Test
    fun trainingSplitGivesRestAndTrainingDays() {
        assertEquals(TrainingSplit(2129, 2529), trainingSplit(2300, 3, 400))
        assertNull(trainingSplit(300, 6, 2000))
        assertNull(trainingSplit(2300, 7, 400))
    }

    @Test
    fun dietBreakCountsWeeksFromTheStart() {
        val start = LocalDate.of(2026, 10, 19)
        val now = dietBreak(start, 16, LocalDate.of(2026, 12, 16))
        assertEquals(9, now.week)
        assertEquals(7, now.weeksToBreak)
        assertEquals(LocalDate.of(2027, 2, 8), now.breakStart)
        assertEquals(DietPhase.DIETING, now.phase)

        assertEquals(DietPhase.NOT_STARTED, dietBreak(start, 16, start.minusDays(1)).phase)
        assertEquals(1, dietBreak(start, 16, start.plusDays(6)).week)
        assertEquals(DietPhase.BREAK_DUE, dietBreak(start, 16, LocalDate.of(2027, 2, 8)).phase)
        assertEquals(DietPhase.BREAK_DUE, dietBreak(start, 16, LocalDate.of(2027, 2, 14)).phase)
        assertEquals(DietPhase.BREAK_DUE, dietBreak(start, 16, LocalDate.of(2027, 2, 21)).phase)
        assertEquals(DietPhase.BREAK_PASSED, dietBreak(start, 16, LocalDate.of(2027, 2, 22)).phase)
    }

    @Test
    fun reverseDietStepsUpToTheTarget() {
        val plan = ReverseDietPlan(2000, 2300, 50, 2, LocalDate.of(2026, 12, 21))
        val schedule = plan.schedule() as ReverseSchedule.Steps
        assertEquals(7, schedule.steps.size)
        assertEquals(ReverseStep(LocalDate.of(2026, 12, 21), 2000), schedule.steps.first())
        assertEquals(ReverseStep(LocalDate.of(2027, 1, 18), 2100), schedule.steps[2])
        assertEquals(ReverseStep(LocalDate.of(2027, 3, 15), 2300), schedule.last)
    }

    @Test
    fun theLastReverseStepIsCappedAtTheTarget() {
        val schedule = ReverseDietPlan(2000, 2120, 50, 1, LocalDate.of(2026, 12, 21)).schedule() as ReverseSchedule.Steps
        assertEquals(listOf(2000, 2050, 2100, 2120), schedule.steps.map { it.kcal })
    }

    @Test
    fun aReverseDietNeedsSomethingToRaiseAndFewEnoughSteps() {
        val start = LocalDate.of(2026, 12, 21)
        assertEquals(ReverseSchedule.NothingToRaise, ReverseDietPlan(2300, 2300, 50, 2, start).schedule())
        assertEquals(ReverseSchedule.TooManySteps, ReverseDietPlan(1000, 20000, 10, 1, start).schedule())
        assertEquals(ReverseSchedule.TooManySteps, ReverseDietPlan(2000, 2300, 0, 2, start).schedule())
        // 25 a week over 800 kcal is 33 steps
        assertEquals(33, (ReverseDietPlan(1500, 2300, 25, 1, start).schedule() as ReverseSchedule.Steps).steps.size)
    }

    @Test
    fun aStartedReverseDietSetsTheTargetUntilItsLastStep() {
        val plan = ReverseDietPlan(2000, 2300, 50, 2, LocalDate.of(2026, 12, 21))
        assertEquals(2000, plan.targetOn(LocalDate.of(2026, 12, 16)))
        assertEquals(2000, plan.targetOn(LocalDate.of(2027, 1, 3)))
        assertEquals(2050, plan.targetOn(LocalDate.of(2027, 1, 4)))
        assertEquals(2250, plan.targetOn(LocalDate.of(2027, 3, 14)))
        // Over from its last step on
        assertNull(plan.targetOn(LocalDate.of(2027, 3, 15)))
        val schedule = plan.schedule() as ReverseSchedule.Steps
        assertTrue(schedule.finishedOn(LocalDate.of(2027, 3, 15)))
        assertFalse(schedule.finishedOn(LocalDate.of(2027, 3, 14)))
        assertNull(schedule.stepOn(LocalDate.of(2026, 12, 20)))
        assertEquals(2, schedule.stepOn(LocalDate.of(2027, 1, 31)))
    }

    @Test
    fun aRunningReverseDietOverridesTheOtherTargets() {
        assertEquals(2050, calorieTarget(2300, autoAdjust = false, burn = Burn.NeedsWeeks(1), goal = null, reverseDietKcal = 2050))
        val burn = Burn.Estimated(BurnEstimate(2500, 4, LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 29)))
        assertEquals(2050, calorieTarget(2300, autoAdjust = true, burn = burn, goal = null, reverseDietKcal = 2050))
    }

    @Test
    fun daysThroughSundayAndTheComingMonday() {
        val wednesday = LocalDate.of(2026, 12, 16)
        assertEquals(5, daysThroughSunday(wednesday))
        assertEquals(7, daysThroughSunday(LocalDate.of(2026, 12, 14)))
        assertEquals(1, daysThroughSunday(LocalDate.of(2026, 12, 20)))
        assertEquals(LocalDate.of(2026, 12, 21), comingMonday(wednesday))
        assertEquals(LocalDate.of(2026, 12, 21), comingMonday(LocalDate.of(2026, 12, 21)))
    }

    @Test
    fun theBreakLastsItsWeeksAndEndsOnItsLastDay() {
        val start = LocalDate.of(2026, 10, 19)
        val plan = dietBreak(start, 16, LocalDate.of(2027, 2, 21), breakWeeks = 3)
        assertEquals(LocalDate.of(2027, 2, 28), plan.breakEnd)
        assertEquals(DietPhase.BREAK_DUE, plan.phase)
        assertEquals(DietPhase.BREAK_PASSED, dietBreak(start, 16, LocalDate.of(2027, 3, 1), breakWeeks = 3).phase)
    }

    @Test
    fun aDietBreakSetsTheTargetOnlyDuringItsDatesAndWhenAskedTo() {
        val settings = DietBreakSettings(start = LocalDate.of(2026, 10, 19), weeks = 8, breakWeeks = 2, kcal = 2600, setsTarget = true)
        assertNull(settings.targetOn(LocalDate.of(2026, 12, 13), null, null))
        assertEquals(2600, settings.targetOn(LocalDate.of(2026, 12, 14), null, null))
        assertEquals(2600, settings.targetOn(LocalDate.of(2026, 12, 27), null, null))
        assertNull(settings.targetOn(LocalDate.of(2026, 12, 28), null, null))
        assertNull(settings.copy(setsTarget = false).targetOn(LocalDate.of(2026, 12, 14), null, null))

        // The estimated burn when chosen and known
        assertEquals(2550, settings.copy(useBurn = true).targetOn(LocalDate.of(2026, 12, 14), null, 2550))
        assertEquals(2600, settings.copy(useBurn = true).targetOn(LocalDate.of(2026, 12, 14), null, null))
        // Counted from the goal's start without a start of its own
        assertEquals(2600, settings.copy(start = null).targetOn(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 10, 19), null))
        assertNull(settings.copy(start = null).targetOn(LocalDate.of(2026, 12, 14), null, null))
    }

    @Test
    fun aDietBreakComesBeforeAReverseDietAndAutoAdjust() {
        assertEquals(2600, calorieTarget(2000, autoAdjust = false, burn = Burn.NeedsWeeks(1), goal = null, reverseDietKcal = 2050, dietBreakKcal = 2600))
    }
}
