package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.CalorieAverage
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
}
