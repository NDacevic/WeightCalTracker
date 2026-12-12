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
    fun withATargetItFillsTowardsTheTargetNotWhatIsLeftForThePeriod() {
        val need = CalorieNeed(targetKcal = 2000, neededKcal = 2600, eatenKcal = 500)
        val progress = calorieProgress(500, CalorieSummary(average, null, need))!!
        assertEquals(0.25f, progress.fraction, 0.001f)
        assertEquals(0f, progress.overFraction, 0f)
        assertEquals("25% of 2000", progress.label.en())
        assertEquals(25, progress.percent)
        assertEquals(2000, progress.referenceKcal)
    }

    @Test
    fun pastTheTargetItFillsAgainInRed() {
        val need = CalorieNeed(targetKcal = 2000, neededKcal = 2600, eatenKcal = 2600)
        val progress = calorieProgress(2600, CalorieSummary(average, null, need))!!
        assertEquals(1f, progress.fraction, 0f)
        assertEquals(0.3f, progress.overFraction, 0.001f)
        assertEquals("130% of 2000", progress.label.en())
        assertEquals(130, progress.percent)
    }

    @Test
    fun theRedStopsWhenFullButThePercentGoesOn() {
        val need = CalorieNeed(targetKcal = 2000, neededKcal = 0, eatenKcal = 5000, surplusKcal = 300)
        val progress = calorieProgress(5000, CalorieSummary(average, null, need))!!
        assertEquals(1f, progress.overFraction, 0f)
        assertEquals("250% of 2000", progress.label.en())
    }

    @Test
    fun earlierDaysOverTheTargetStillShowToday() {
        val need = CalorieNeed(targetKcal = 2000, neededKcal = 0, eatenKcal = 500, surplusKcal = 300)
        val progress = calorieProgress(500, CalorieSummary(average, null, need))!!
        assertEquals(0.25f, progress.fraction, 0.001f)
        assertEquals("25% of 2000", progress.label.en())
    }

    @Test
    fun withoutATargetItFillsTowardsTheAverage() {
        val progress = calorieProgress(500, CalorieSummary(average, null, null))!!
        assertEquals(500f / 2400, progress.fraction, 0.001f)
        assertEquals("21% of avg", progress.label.en())
        assertEquals(21, progress.percent)
        assertEquals(2400, progress.referenceKcal)
    }

    @Test
    fun withoutATargetTheBarStopsWhenFullWithoutRed() {
        val progress = calorieProgress(3600, CalorieSummary(average, null, null))!!
        assertEquals(1f, progress.fraction, 0f)
        assertEquals(0f, progress.overFraction, 0f)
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
    }
}
