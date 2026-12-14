package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class TodayAndLogStoreTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val repository = FakeRepository()

    @Test
    fun todayChangesOnlyWhenRefreshed() {
        var clock = LocalDate.parse("2026-12-10")
        val today = Today { clock.atStartOfDay() }

        clock = clock.plusDays(1)
        assertEquals(LocalDate.parse("2026-12-10"), today.date.value)

        // As after the app comes back to the foreground past midnight.
        today.refresh()
        assertEquals(LocalDate.parse("2026-12-11"), today.date.value)
    }

    @Test
    fun theTimeIsReadAfreshUnlikeTheDate() {
        var clock = LocalDateTime.parse("2026-12-10T23:59")
        val today = Today { clock }

        clock = LocalDateTime.parse("2026-12-11T00:01")

        assertEquals(LocalTime.parse("00:01"), today.time())
        assertEquals(LocalDate.parse("2026-12-10"), today.date.value)
    }

    @Test
    fun theStoreGroupsTheEntriesIntoDaysNewestFirst() = runTest {
        repository.saveWeighIn(WeighIn(measuredAt = LocalDateTime.parse("2026-12-09T07:00"), grams = 95_000))
        repository.saveCalorieEntry(CalorieEntry(date = LocalDate.parse("2026-12-10"), kcal = 500, expression = "500"))
        val store = LogStore(repository, CoroutineScope(dispatcher), dispatcher)

        val days = store.current()

        assertEquals(listOf("2026-12-10", "2026-12-09"), days.map { it.date.toString() })
        assertEquals(95_000, days[1].averageGrams)
        assertEquals(500, days[0].totalKcal)
    }

    @Test
    fun theStoreFollowsChangesWhileWatched() = runTest {
        val store = LogStore(repository, CoroutineScope(dispatcher), dispatcher)
        val watching = store.days.launchIn(CoroutineScope(dispatcher))
        assertEquals(emptyList<Any>(), store.days.value)

        repository.saveCalorieEntry(CalorieEntry(date = LocalDate.parse("2026-12-10"), kcal = 500, expression = "500"))

        assertEquals(500, store.days.value!!.single().totalKcal)
        watching.cancel()
    }

    @Test
    fun theStoreIsUnreadUntilSomeoneWatches() {
        val store = LogStore(repository, CoroutineScope(dispatcher), dispatcher)
        assertNull(store.days.value)
    }
}
