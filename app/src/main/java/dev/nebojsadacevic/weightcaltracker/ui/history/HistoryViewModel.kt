package dev.nebojsadacevic.weightcaltracker.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.ui.LogStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

/** One row of the History list: a month's header, or one day under it. */
sealed interface HistoryRow {
    data class Month(val month: YearMonth) : HistoryRow

    data class Day(val day: DaySummary) : HistoryRow
}

/** The months of one year in the "jump to month" picker, oldest first. */
data class PickerYear(val year: Int, val months: List<YearMonth>)

data class HistoryUiState(
    /** The rows exactly as the list shows them, one list item each, newest first. */
    val rows: List<HistoryRow>,
    /** The years with data, newest first, for the "jump to month" picker. */
    val years: List<PickerYear>,
) {
    val isEmpty: Boolean get() = rows.isEmpty()

    /** The list position of [month]'s header; -1 if it has no data. */
    fun indexOf(month: YearMonth): Int =
        rows.indexOfFirst { it is HistoryRow.Month && it.month == month }

    /** The logged day with [date], or null. */
    fun day(date: LocalDate): DaySummary? =
        rows.firstNotNullOfOrNull { (it as? HistoryRow.Day)?.day?.takeIf { day -> day.date == date } }
}

/** Builds History's rows from the days, each month headed by its name. */
internal fun historyState(days: List<DaySummary>): HistoryUiState {
    val months = days.groupBy { YearMonth.from(it.date) }
    val rows = months.flatMap { (month, inMonth) ->
        listOf(HistoryRow.Month(month)) + inMonth.map { HistoryRow.Day(it) }
    }
    val years = months.keys.groupBy { it.year }.map { (year, inYear) -> PickerYear(year, inYear.sorted()) }
    return HistoryUiState(rows, years)
}

class HistoryViewModel(
    logStore: LogStore,
    computation: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    /** Null until the entries have been read. */
    val state: StateFlow<HistoryUiState?> = logStore.days.filterNotNull()
        .map(::historyState)
        .flowOn(computation)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
