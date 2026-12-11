package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.ui.history.HistoryRow
import dev.nebojsadacevic.weightcaltracker.ui.history.HistoryViewModel
import dev.nebojsadacevic.weightcaltracker.ui.history.PickerYear
import dev.nebojsadacevic.weightcaltracker.ui.history.historyState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun days(vararg dates: String) =
        dates.map { DaySummary(LocalDate.parse(it), emptyList(), emptyList()) }

    @Test
    fun eachMonthIsAHeaderFollowedByItsDays() {
        val state = historyState(days("2026-12-10", "2026-12-01", "2026-11-30"))

        assertEquals(
            listOf("month 2026-12", "day 2026-12-10", "day 2026-12-01", "month 2026-11", "day 2026-11-30"),
            state.rows.map {
                when (it) {
                    is HistoryRow.Month -> "month ${it.month}"
                    is HistoryRow.Day -> "day ${it.day.date}"
                }
            },
        )
    }

    @Test
    fun aMonthIsFoundAtItsHeadersRow() {
        val state = historyState(days("2026-12-10", "2026-12-01", "2026-11-30"))

        assertEquals(0, state.indexOf(YearMonth.parse("2026-12")))
        assertEquals(3, state.indexOf(YearMonth.parse("2026-11")))
        assertEquals(-1, state.indexOf(YearMonth.parse("2026-10")))
    }

    @Test
    fun thePickerListsYearsNewestFirstAndTheirMonthsOldestFirst() {
        val state = historyState(days("2026-12-10", "2026-01-05", "2025-06-01"))

        assertEquals(
            listOf(
                PickerYear(2026, listOf(YearMonth.parse("2026-01"), YearMonth.parse("2026-12"))),
                PickerYear(2025, listOf(YearMonth.parse("2025-06"))),
            ),
            state.years,
        )
    }

    @Test
    fun aDayIsFoundByItsDate() {
        val state = historyState(days("2026-12-10", "2026-12-01"))

        assertEquals(LocalDate.parse("2026-12-01"), state.day(LocalDate.parse("2026-12-01"))?.date)
        assertNull(state.day(LocalDate.parse("2026-12-02")))
    }

    @Test
    fun theViewModelFollowsTheEntries() = runTest {
        val repository = FakeRepository()
        val viewModel = HistoryViewModel(LogStore(repository, CoroutineScope(dispatcher), dispatcher), dispatcher)
        watch(viewModel.state, dispatcher)
        assertTrue(viewModel.state.value!!.isEmpty)

        repository.givenCalories(LocalDate.parse("2026-12-10"), 500)

        assertEquals(2, viewModel.state.value!!.rows.size)
    }
}
