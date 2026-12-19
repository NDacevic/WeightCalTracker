package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ModelsTest {
    private fun weighIn(id: Long, time: String, grams: Int) =
        WeighIn(id, LocalDateTime.parse(time), grams)

    @Test
    fun groupsEntriesByDayNewestFirst() {
        val weighIns = listOf(
            weighIn(1, "2026-12-31T20:00", 96_000),
            weighIn(2, "2026-12-31T07:00", 95_000),
            weighIn(3, "2027-01-01T07:00", 95_400),
        )
        val day = LocalDate.parse("2026-12-30")
        val calories = listOf(
            CalorieEntry(1, day, 2000, "2000"),
            CalorieEntry(2, day, 450, "450"),
        )

        val days = summariseDays(weighIns, calories)

        assertEquals(
            listOf("2027-01-01", "2026-12-31", "2026-12-30"),
            days.map { it.date.toString() },
        )
        assertEquals(listOf(2L, 1L), days[1].weighIns.map { it.id })
        assertEquals(95_500, days[1].averageGrams)
        assertNull(days[2].averageGrams)
        assertEquals(2450, days[2].totalKcal)
        assertEquals(listOf(2L, 1L), days[2].calories.map { it.id })
        assertNull(days[0].totalKcal)
    }

    @Test
    fun oneGuessedEntryMakesTheDayAGuessAndAllOfThemMarkIt() {
        val day = LocalDate.parse("2026-12-30")
        val counted = CalorieEntry(1, day, 2000, "2000")
        val guessed = CalorieEntry(2, day, 450, "450", guess = true)
        val partly = DaySummary(day, emptyList(), listOf(counted, guessed))
        assertTrue(partly.guessed)
        assertFalse(partly.allGuessed)
        assertEquals(2450, partly.totalKcal)
        assertNull(partly.accurateKcal)

        val whole = DaySummary(day, emptyList(), listOf(counted.copy(guess = true), guessed))
        assertTrue(whole.allGuessed)
        val none = DaySummary(day, emptyList(), listOf(counted))
        assertFalse(none.guessed)
        assertEquals(2000, none.accurateKcal)
        // A day without calories is not a guess.
        assertFalse(DaySummary(day, emptyList(), emptyList()).allGuessed)
    }

    @Test
    fun unusualChangeComparesWithTheEarlierNeighbour() {
        val entries = listOf(
            weighIn(1, "2026-01-01T07:00", 90_000),
            weighIn(2, "2026-06-01T07:00", 96_000),
        )
        val march = LocalDateTime.parse("2026-03-01T07:00")

        assertEquals(1L, unusualChangeFrom(entries, 95_000, march)?.id)
        assertNull(unusualChangeFrom(entries, 93_000, march))
        assertEquals(1L, unusualChangeFrom(entries, 86_900, march)?.id)
    }

    @Test
    fun unusualChangeUsesTheNextEntryWhenThereIsNoEarlierOne() {
        val entries = listOf(weighIn(1, "2026-06-01T07:00", 96_000))
        val before = LocalDateTime.parse("2026-01-01T07:00")

        assertEquals(1L, unusualChangeFrom(entries, 60_000, before)?.id)
        assertNull(unusualChangeFrom(emptyList(), 60_000, before))
    }

    @Test
    fun anEditedEntryIsNotComparedWithItself() {
        val entries = listOf(weighIn(1, "2026-06-01T07:00", 96_000))

        assertNull(unusualChangeFrom(entries, 60_000, entries[0].measuredAt, excludeId = 1))
    }
}
