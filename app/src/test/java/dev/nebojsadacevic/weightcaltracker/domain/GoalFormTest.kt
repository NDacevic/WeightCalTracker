package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalFormTest {
    private val today = LocalDate.parse("2026-12-03")

    @Test
    fun aLoseGoalTakesTargetAndRate() {
        val result = buildGoal(GoalType.LOSE, "80", "0.5", today) as GoalFormResult.Valid
        assertEquals(Goal(type = GoalType.LOSE, startDate = today, targetGrams = 80_000, weeklyRateGrams = 500), result.goal)
    }

    @Test
    fun aMaintainGoalTakesTargetAndRange() {
        val goal = (buildGoal(GoalType.MAINTAIN, "90.5", "1.5", today) as GoalFormResult.Valid).goal
        assertEquals(90_500, goal.targetGrams)
        assertEquals(1_500, goal.rangeGrams)
        assertEquals(0, goal.weeklyRateGrams)
        assertTrue(goal.active)
    }

    @Test
    fun calculationsAreAccepted() {
        val goal = (buildGoal(GoalType.GAIN, "80+5", "0,5".replace(',', '.'), today) as GoalFormResult.Valid).goal
        assertEquals(85_000, goal.targetGrams)
    }

    @Test
    fun emptyFieldsAreRequired() {
        assertEquals(GoalFormResult.Invalid(FieldProblem.Required, FieldProblem.Required), buildGoal(GoalType.LOSE, "", " ", today))
    }

    @Test
    fun invalidTextIsReportedPerField() {
        val result = buildGoal(GoalType.LOSE, "abc", "0.5", today) as GoalFormResult.Invalid
        assertEquals(FieldProblem.Incomplete, result.targetError)
        assertNull(result.amountError)
    }

    @Test
    fun aRateOverTwoKgAWeekIsRefused() {
        val result = buildGoal(GoalType.LOSE, "80", "2.1", today) as GoalFormResult.Invalid
        assertEquals(FieldProblem.AboveKg(2), result.amountError)
        assertTrue(buildGoal(GoalType.LOSE, "80", "2", today) is GoalFormResult.Valid)
    }

    @Test
    fun aZeroRateIsRefused() {
        assertTrue(buildGoal(GoalType.LOSE, "80", "0", today) is GoalFormResult.Invalid)
    }

    @Test
    fun aRangeOverTenKgIsRefused() {
        val result = buildGoal(GoalType.MAINTAIN, "80", "10.1", today) as GoalFormResult.Invalid
        assertEquals(FieldProblem.AboveKg(10), result.amountError)
        assertTrue(buildGoal(GoalType.MAINTAIN, "80", "10", today) is GoalFormResult.Valid)
    }

    @Test
    fun aRateOrRangeIsAtLeastOneTenth() {
        listOf("0", "-1", "0.04").forEach {
            val result = buildGoal(GoalType.MAINTAIN, "80", it, today) as GoalFormResult.Invalid
            assertEquals(it, FieldProblem.BelowOneTenthKg, result.amountError)
        }
        // Rounded to one decimal before the limits are checked.
        assertEquals(2_000, (buildGoal(GoalType.LOSE, "80", "2.04", today) as GoalFormResult.Valid).goal.weeklyRateGrams)
    }
}
