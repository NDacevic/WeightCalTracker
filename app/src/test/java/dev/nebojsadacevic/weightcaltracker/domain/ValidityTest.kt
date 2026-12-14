package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ValidityTest {
    private val time = LocalDateTime.parse("2026-12-10T07:00")
    private val day = LocalDate.parse("2026-12-10")

    @Test
    fun aWeighInKeepsToTheWeightAndBodyFatFields() {
        assertTrue(WeighIn(measuredAt = time, grams = 95_450, expression = "95+0,45", bodyFatTenths = 215).isValid())
        assertTrue(WeighIn(measuredAt = time, grams = 1_000).isValid())
        assertTrue(WeighIn(measuredAt = time, grams = 500_000).isValid())

        assertFalse(WeighIn(measuredAt = time, grams = -1).isValid())
        assertFalse(WeighIn(measuredAt = time, grams = 999).isValid())
        assertFalse(WeighIn(measuredAt = time, grams = 500_001).isValid())
        assertFalse(WeighIn(measuredAt = time, grams = Int.MAX_VALUE).isValid())
        assertFalse(WeighIn(measuredAt = time, grams = 90_000, bodyFatTenths = 9).isValid())
        assertFalse(WeighIn(measuredAt = time, grams = 90_000, bodyFatTenths = 751).isValid())
        assertFalse(WeighIn(measuredAt = time, grams = 90_000, expression = "1+".repeat(51)).isValid())
        assertTrue(WeighIn(measuredAt = time, grams = 90_000, note = "x".repeat(MAX_NOTE_LENGTH)).isValid())
        assertFalse(WeighIn(measuredAt = time, grams = 90_000, note = "x".repeat(MAX_NOTE_LENGTH + 1)).isValid())
    }

    @Test
    fun aCalorieEntryKeepsToTheCalorieField() {
        assertTrue(CalorieEntry(date = day, kcal = 0, expression = "0").isValid())
        assertTrue(CalorieEntry(date = day, kcal = 50_000, expression = "50000").isValid())

        assertFalse(CalorieEntry(date = day, kcal = -5, expression = "-5").isValid())
        assertFalse(CalorieEntry(date = day, kcal = 50_001, expression = "50001").isValid())
        assertFalse(CalorieEntry(date = day, kcal = 10, expression = "5+".repeat(50) + "0").isValid())
        assertFalse(CalorieEntry(date = day, kcal = 10, expression = "10", note = "x".repeat(MAX_NOTE_LENGTH + 1)).isValid())
    }

    @Test
    fun aGoalCouldHaveComeFromTheGoalForm() {
        val lose = Goal(type = GoalType.LOSE, startDate = day, targetGrams = 85_000, weeklyRateGrams = 500)
        val maintain = Goal(type = GoalType.MAINTAIN, startDate = day, targetGrams = 85_000, rangeGrams = 1_500)
        assertTrue(lose.isValid())
        assertTrue(maintain.isValid())
        assertTrue(lose.copy(endDate = day).isValid())

        assertFalse(lose.copy(weeklyRateGrams = 0).isValid())
        assertFalse(lose.copy(weeklyRateGrams = -500).isValid())
        assertFalse(lose.copy(weeklyRateGrams = MAX_WEEKLY_RATE_GRAMS + 1).isValid())
        assertFalse(lose.copy(targetGrams = 0).isValid())
        assertFalse(lose.copy(endDate = day.minusDays(1)).isValid())
        assertFalse(maintain.copy(rangeGrams = 0).isValid())
        assertFalse(maintain.copy(rangeGrams = MAX_RANGE_GRAMS + 1).isValid())
    }
}
