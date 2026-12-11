package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.CalorieAverage
import dev.nebojsadacevic.weightcaltracker.domain.CalorieNeed
import dev.nebojsadacevic.weightcaltracker.domain.CalorieSummary
import dev.nebojsadacevic.weightcaltracker.ui.today.calorieProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The bar on the Calories card. */
class CalorieProgressTest {
    private val average = CalorieAverage(2400, 7)

    @Test
    fun withATargetItFillsTowardsWhatToEatToday() {
        val need = CalorieNeed(targetKcal = 2000, neededKcal = 2600, eatenKcal = 520, alreadyOver = false)
        val progress = calorieProgress(520, CalorieSummary(average, null, need))!!
        assertEquals(0.2f, progress.fraction, 0.001f)
        assertEquals("20% of 2600", progress.label.en())
    }

    @Test
    fun withoutATargetItFillsTowardsTheAverage() {
        val progress = calorieProgress(500, CalorieSummary(average, null, null))!!
        assertEquals(500f / 2400, progress.fraction, 0.001f)
        assertEquals("21% of avg", progress.label.en())
    }

    @Test
    fun theBarStopsWhenFullButThePercentGoesOn() {
        val progress = calorieProgress(3600, CalorieSummary(average, null, null))!!
        assertEquals(1f, progress.fraction, 0f)
        assertEquals("150% of avg", progress.label.en())
    }

    @Test
    fun nothingEatenIsAnEmptyBar() {
        val progress = calorieProgress(0, CalorieSummary(average, null, null))!!
        assertEquals(0f, progress.fraction, 0f)
        assertEquals("0% of avg", progress.label.en())
    }

    @Test
    fun noBarWithoutAnythingToMeasureAgainst() {
        assertNull(calorieProgress(500, CalorieSummary(null, null, null)))
        val over = CalorieNeed(targetKcal = 2000, neededKcal = 0, eatenKcal = 500, alreadyOver = true)
        assertNull(calorieProgress(500, CalorieSummary(average, null, over)))
    }
}
