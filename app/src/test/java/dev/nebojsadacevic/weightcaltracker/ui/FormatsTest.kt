package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.CalorieAverage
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
    fun weighedDaysAreCounted() {
        assertEquals("1 weighed day", Formats.weighedDays(1))
        assertEquals("7 weighed days", Formats.weighedDays(7))
    }
}
