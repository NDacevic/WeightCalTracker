package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class MergeTest {
    private val day = LocalDate.parse("2026-11-30")

    private fun weighIn(time: String, grams: Int, id: Long = 0) =
        WeighIn(id, LocalDateTime.parse(time), grams)

    private fun calories(kcal: Int, id: Long = 0) = CalorieEntry(id, day, kcal, "$kcal")

    @Test
    fun theSameDataAddsNothing() {
        val data = LogData(
            listOf(weighIn("2026-11-30T07:00", 95_000, id = 4)),
            listOf(calories(300, id = 7), calories(300, id = 8)),
        )
        val copy = LogData(
            data.weighIns.map { it.copy(id = 0) },
            data.calorieEntries.map { it.copy(id = 0) },
        )

        assertTrue(missingEntries(data, copy).isEmpty)
    }

    @Test
    fun aWeighInCorrectedInTheAppIsNotAddedAgain() {
        val app = LogData(listOf(weighIn("2026-11-30T07:00", 95_000)))
        val file = LogData(listOf(weighIn("2026-11-30T07:00", 59_000)))

        assertTrue(missingEntries(app, file).isEmpty)
    }

    @Test
    fun weighInsAtTheSameTimeArePairedByWeightFirst() {
        val app = LogData(listOf(weighIn("2026-11-30T07:00", 95_000)))
        val file = LogData(
            listOf(weighIn("2026-11-30T07:00", 96_000), weighIn("2026-11-30T07:00", 95_000)),
        )

        assertEquals(listOf(96_000), missingEntries(app, file).weighIns.map { it.grams })
    }

    @Test
    fun repeatedCalorieEntriesAreCounted() {
        val app = LogData(calorieEntries = listOf(calories(300)))
        val file = LogData(calorieEntries = listOf(calories(300), calories(300), calories(500)))

        assertEquals(listOf(300, 500), missingEntries(app, file).calorieEntries.map { it.kcal })
    }

    @Test
    fun anEntryMarkedAsAGuessInTheAppIsNotAddedAgain() {
        val app = LogData(calorieEntries = listOf(calories(300).copy(guess = true)))
        val file = LogData(calorieEntries = listOf(calories(300)))

        assertEquals(emptyList<CalorieEntry>(), missingEntries(app, file).calorieEntries)
    }

    private fun goal(target: Int, end: String? = null, id: Long = 0) = Goal(
        id, GoalType.LOSE, day, end?.let(LocalDate::parse), target, 500,
    )

    @Test
    fun goalsAlreadyPresentAreNotAddedAgain() {
        val existing = listOf(goal(80_000, id = 7))
        assertTrue(missingGoals(existing, listOf(goal(80_000, id = 1))).isEmpty())
        assertEquals(listOf(goal(75_000, end = "2026-12-05")), missingGoals(existing, listOf(goal(75_000, end = "2026-12-05", id = 3))))
    }

    @Test
    fun anActiveBackupGoalIsSkippedWhenTheAppHasOne() {
        val existing = listOf(goal(80_000))
        assertTrue(missingGoals(existing, listOf(goal(70_000))).isEmpty())
        assertEquals(listOf(goal(70_000)), missingGoals(emptyList(), listOf(goal(70_000))))
    }

    @Test
    fun onlyOneActiveGoalIsAddedFromABackup() {
        assertEquals(listOf(goal(70_000)), missingGoals(emptyList(), listOf(goal(70_000), goal(60_000))))
    }
}
