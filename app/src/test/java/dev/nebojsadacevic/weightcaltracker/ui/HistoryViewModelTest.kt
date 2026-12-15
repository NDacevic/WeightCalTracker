package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.MonthAverage
import dev.nebojsadacevic.weightcaltracker.ui.history.HistoryUiState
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

    private val today = LocalDate.parse("2026-12-15")

    private fun days(vararg dates: String) =
        dates.map { DaySummary(LocalDate.parse(it), emptyList(), emptyList()) }

    private fun HistoryUiState.names() = rows.map {
        when (it) {
            is HistoryRow.Month -> "month ${it.month}" + if (it.open) "" else " closed"
            is HistoryRow.Day -> "day ${it.day.date}"
        }
    }

    @Test
    fun eachMonthIsAHeaderFollowedByItsDays() {
        val state = historyState(days("2026-12-10", "2026-12-01", "2026-11-30"), today)

        assertEquals(
            listOf("month 2026-12", "day 2026-12-10", "day 2026-12-01", "month 2026-11", "day 2026-11-30"),
            state.names(),
        )
    }

    @Test
    fun olderMonthsAreOneRowUntilOpenedAndRecentOnesCanBeClosed() {
        val days = days("2026-12-10", "2026-11-30", "2026-10-05", "2026-10-01")

        assertEquals(
            listOf("month 2026-12", "day 2026-12-10", "month 2026-11", "day 2026-11-30", "month 2026-10 closed"),
            historyState(days, today).names(),
        )
        assertEquals(
            listOf("month 2026-12 closed", "month 2026-11", "day 2026-11-30", "month 2026-10", "day 2026-10-05", "day 2026-10-01"),
            historyState(days, today, toggled = setOf(YearMonth.parse("2026-12"), YearMonth.parse("2026-10"))).names(),
        )
        // A closed month's days can still be found, for the list of a day's weigh-ins
        assertEquals(LocalDate.parse("2026-10-05"), historyState(days, today).day(LocalDate.parse("2026-10-05"))?.date)
    }

    @Test
    fun eachDaySaysWhetherItIsToday() {
        val days = listOf(
            DaySummary(today, emptyList(), listOf(CalorieEntry(date = today, kcal = 2600, expression = "2600"))),
            DaySummary(today.minusDays(1), emptyList(), listOf(CalorieEntry(date = today, kcal = 2400, expression = "2400"))),
        )
        val rows = historyState(days, today).rows.filterIsInstance<HistoryRow.Day>()

        assertEquals(listOf(true, false), rows.map { it.isToday })
        val month = historyState(days, today).rows.first() as HistoryRow.Month
        assertEquals(MonthAverage(grams = null, kcal = 2500), month.average)
    }

    @Test
    fun aMonthIsFoundAtItsHeadersRow() {
        val state = historyState(days("2026-12-10", "2026-12-01", "2026-11-30"), today)

        assertEquals(0, state.indexOf(YearMonth.parse("2026-12")))
        assertEquals(3, state.indexOf(YearMonth.parse("2026-11")))
        assertEquals(-1, state.indexOf(YearMonth.parse("2026-10")))
    }

    @Test
    fun thePickerListsYearsNewestFirstAndTheirMonthsOldestFirst() {
        val state = historyState(days("2026-12-10", "2026-01-05", "2025-06-01"), today)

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
        val state = historyState(days("2026-12-10", "2026-12-01"), today)

        assertEquals(LocalDate.parse("2026-12-01"), state.day(LocalDate.parse("2026-12-01"))?.date)
        assertNull(state.day(LocalDate.parse("2026-12-02")))
    }

    private val repository = FakeRepository()

    private fun viewModel() = HistoryViewModel(
        LogStore(repository, CoroutineScope(dispatcher), dispatcher),
        Today { today.atTime(12, 0) },
        dispatcher,
    )

    @Test
    fun theViewModelFollowsTheEntries() = runTest {
        val viewModel = viewModel()
        watch(viewModel.state, dispatcher)
        assertTrue(viewModel.state.value!!.isEmpty)

        repository.givenCalories(LocalDate.parse("2026-12-10"), 2600)
        assertEquals(2, viewModel.state.value!!.rows.size)
    }

    @Test
    fun monthsOpenAndCloseByHandAndAJumpOpensThem() = runTest {
        val viewModel = viewModel()
        watch(viewModel.state, dispatcher)
        repository.givenCalories(LocalDate.parse("2026-12-10"), 2000)
        repository.givenCalories(LocalDate.parse("2026-09-10"), 2000)
        val september = YearMonth.parse("2026-09")
        val names = { viewModel.state.value!!.names() }
        assertEquals(listOf("month 2026-12", "day 2026-12-10", "month 2026-09 closed"), names())

        viewModel.toggle(september)
        assertEquals(listOf("month 2026-12", "day 2026-12-10", "month 2026-09", "day 2026-09-10"), names())
        // Jumping to an open month leaves it open
        viewModel.open(september)
        assertEquals(4, names().size)
        viewModel.toggle(september)
        viewModel.toggle(YearMonth.parse("2026-12"))
        assertEquals(listOf("month 2026-12 closed", "month 2026-09 closed"), names())

        viewModel.open(september)
        assertEquals(listOf("month 2026-12 closed", "month 2026-09", "day 2026-09-10"), names())
    }
}
