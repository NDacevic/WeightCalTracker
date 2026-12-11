package dev.nebojsadacevic.weightcaltracker

import androidx.test.platform.app.InstrumentationRegistry
import dev.nebojsadacevic.weightcaltracker.data.AppDatabase
import dev.nebojsadacevic.weightcaltracker.data.RoomGoalRepository
import dev.nebojsadacevic.weightcaltracker.data.RoomLogRepository
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Import and restore against the real database. */
class BulkChangeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "bulk-test.db"
    private lateinit var database: AppDatabase

    @Before
    fun open() {
        context.deleteDatabase(name)
        database = AppDatabase.open(context, name)
    }

    @After
    fun delete() {
        database.close()
        context.deleteDatabase(name)
    }

    @Test
    fun addingAndReplacingManyEntriesCanBeUndone() = runBlocking<Unit> {
        val repository = RoomLogRepository(database)
        suspend fun everything() =
            LogData(repository.allWeighIns(), repository.allCalorieEntries())
        val start = LocalDateTime.parse("2016-09-01T07:00")
        // About as many weigh-ins as the Libra history has.
        val history = LogData(
            weighIns = List(2_000) {
                WeighIn(measuredAt = start.plusDays(it.toLong()), grams = 90_000 + it)
            },
        )
        repository.saveCalorieEntry(
            CalorieEntry(date = LocalDate.parse("2026-11-30"), kcal = 500, expression = "500")
        )
        val before = everything()

        val undoAdd = repository.add(history)
        assertEquals(2_000, repository.allWeighIns().size)
        undoAdd()
        assertEquals(before, everything())

        val undoWeighIns = repository.replaceWeighIns(history.weighIns)
        assertEquals(2_000, repository.allWeighIns().size)
        assertEquals(before.calorieEntries, repository.allCalorieEntries())
        undoWeighIns()
        assertEquals(before, everything())

        val undoReplace = repository.replaceAll(history)
        assertEquals(2_000, repository.allWeighIns().size)
        assertEquals(0, repository.allCalorieEntries().size)
        undoReplace()
        assertEquals(before, everything())
    }

    @Test
    fun goalsAreAddedAndReplacedInTheSameStepAsTheEntries() = runBlocking<Unit> {
        val repository = RoomLogRepository(database)
        val goals = RoomGoalRepository(database)
        val start = LocalDate.parse("2026-10-01")
        goals.setGoal(Goal(type = GoalType.GAIN, startDate = start, targetGrams = 99_000, weeklyRateGrams = 300), start)
        goals.endGoal(start.plusDays(20))
        repository.saveWeighIn(WeighIn(measuredAt = LocalDateTime.parse("2026-11-30T07:00"), grams = 95_000))
        val before = repository.snapshot()
        val backup = LogData(
            weighIns = listOf(WeighIn(measuredAt = LocalDateTime.parse("2026-12-01T07:00"), grams = 94_000)),
            goals = listOf(Goal(type = GoalType.LOSE, startDate = LocalDate.parse("2026-12-01"), targetGrams = 80_000, weeklyRateGrams = 500)),
        )

        val undoAdd = repository.add(backup)
        val added = repository.snapshot()
        assertEquals(listOf(99_000, 80_000), added.goals.map { it.targetGrams })
        // The goal that was there keeps its id.
        assertEquals(before.goals.single(), added.goals.first())
        assertEquals(2, added.weighIns.size)
        undoAdd()
        assertEquals(before, repository.snapshot())

        val undoReplace = repository.replaceAll(backup)
        val replaced = repository.snapshot()
        assertEquals(listOf(80_000), replaced.goals.map { it.targetGrams })
        assertEquals(listOf(94_000), replaced.weighIns.map { it.grams })
        undoReplace()
        assertEquals(before, repository.snapshot())
    }
}
