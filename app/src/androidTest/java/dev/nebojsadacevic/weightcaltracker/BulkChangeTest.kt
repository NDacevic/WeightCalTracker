package dev.nebojsadacevic.weightcaltracker

import androidx.test.platform.app.InstrumentationRegistry
import dev.nebojsadacevic.weightcaltracker.data.AppDatabase
import dev.nebojsadacevic.weightcaltracker.data.RoomLogRepository
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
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
}
