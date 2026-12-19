package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HistoryTest {
    private val date = LocalDate.parse("2026-12-10")

    private fun weighIn(grams: Int, bodyFat: Int? = null, note: String? = null, hour: Int = 7) =
        WeighIn(measuredAt = date.atTime(hour, 0), grams = grams, bodyFatTenths = bodyFat, note = note)

    private fun day(day: LocalDate = date, weighIns: List<WeighIn> = emptyList(), kcal: Int? = null) =
        DaySummary(day, weighIns, listOfNotNull(kcal?.let { CalorieEntry(date = day, kcal = it, expression = "$it") }))

    @Test
    fun aMonthAveragesItsWeighedDaysAndItsDaysWithCalories() {
        val days = listOf(
            // Counted once, at its average of 91 kg
            day(weighIns = listOf(weighIn(90_000), weighIn(92_000, hour = 8)), kcal = 2000),
            day(weighIns = listOf(weighIn(93_000))),
            day(kcal = 2501),
        )
        assertEquals(MonthAverage(grams = 92_000, kcal = 2251), monthAverage(days))
        assertEquals(MonthAverage(grams = null, kcal = 2501), monthAverage(listOf(day(kcal = 2501))))
        // A guessed day is left out of the month's calorie average.
        val guessed = DaySummary(date, emptyList(), listOf(CalorieEntry(date = date, kcal = 4000, expression = "4000", guess = true)))
        assertEquals(MonthAverage(grams = null, kcal = 2501), monthAverage(listOf(day(kcal = 2501), guessed)))
    }

    @Test
    fun theDayTakesTheLatestBodyFatAndEveryNote() {
        val day = day(
            weighIns = listOf(
                weighIn(90_000, bodyFat = 180, note = "Morning"),
                weighIn(90_500, bodyFat = 182, note = " ", hour = 12),
                weighIn(91_000, note = "Evening", hour = 20),
            ),
        )
        assertEquals(182, day.bodyFatTenths)
        assertEquals(listOf("Morning", "Evening"), day.notes)
        assertNull(day().bodyFatTenths)
    }

    @Test
    fun thisMonthAndTheOneBeforeStartOpen() {
        assertTrue(openByDefault(YearMonth.parse("2026-12"), date))
        assertTrue(openByDefault(YearMonth.parse("2026-11"), date))
        assertFalse(openByDefault(YearMonth.parse("2026-10"), date))
        // Across the new year
        assertTrue(openByDefault(YearMonth.parse("2025-12"), LocalDate.parse("2026-01-05")))
        assertFalse(openByDefault(YearMonth.parse("2025-11"), LocalDate.parse("2026-01-05")))
    }
}
