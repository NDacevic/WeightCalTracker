package dev.nebojsadacevic.weightcaltracker.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.MonthAverage
import dev.nebojsadacevic.weightcaltracker.domain.bodyFatTenths
import dev.nebojsadacevic.weightcaltracker.domain.monthAverage
import dev.nebojsadacevic.weightcaltracker.domain.notes
import dev.nebojsadacevic.weightcaltracker.domain.openByDefault
import dev.nebojsadacevic.weightcaltracker.ui.LogStore
import dev.nebojsadacevic.weightcaltracker.ui.Today
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.YearMonth

/** One row of the History list: a month's header, or one day under it. */
sealed interface HistoryRow {
    /** A month and its averages; when not [open], its days are hidden and it is one row. */
    data class Month(val month: YearMonth, val average: MonthAverage, val open: Boolean) : HistoryRow

    /** A logged day, with its body fat and its weigh-ins' notes. */
    data class Day(
        val day: DaySummary,
        val isToday: Boolean,
        val bodyFatTenths: Int?,
        val notes: List<String>,
    ) : HistoryRow
}

/** The months of one year in the "jump to month" picker, oldest first. */
data class PickerYear(val year: Int, val months: List<YearMonth>)

data class HistoryUiState(
    /** The rows exactly as the list shows them, one list item each, newest first. */
    val rows: List<HistoryRow>,
    /** The years with data, newest first, for the "jump to month" picker. */
    val years: List<PickerYear>,
    /** Every logged day, newest first, in open months or not. */
    val days: List<DaySummary>,
) {
    val isEmpty: Boolean get() = days.isEmpty()

    /** The list position of [month]'s header; -1 if it has no data. */
    fun indexOf(month: YearMonth): Int =
        rows.indexOfFirst { it is HistoryRow.Month && it.month == month }

    /** The logged day with [date], or null. */
    fun day(date: LocalDate): DaySummary? = days.firstOrNull { it.date == date }
}

/**
 * Builds History's rows from the [days]: each month headed by its name and averages, and
 * followed by its days when it is open. A month is open by default ([openByDefault]) unless
 * it is in [toggled], which holds the months opened or closed by hand.
 */
internal fun historyState(
    days: List<DaySummary>,
    today: LocalDate,
    toggled: Set<YearMonth> = emptySet(),
): HistoryUiState {
    val months = days.groupBy { YearMonth.from(it.date) }
    val rows = months.flatMap { (month, inMonth) ->
        val open = openByDefault(month, today) != (month in toggled)
        val header = HistoryRow.Month(month, monthAverage(inMonth), open)
        if (!open) {
            listOf(header)
        } else {
            listOf(header) + inMonth.map {
                HistoryRow.Day(it, it.date == today, it.bodyFatTenths, it.notes)
            }
        }
    }
    val years = months.keys.groupBy { it.year }.map { (year, inYear) -> PickerYear(year, inYear.sorted()) }
    return HistoryUiState(rows, years, days)
}

class HistoryViewModel(
    logStore: LogStore,
    today: Today,
    computation: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    /** The months opened or closed by hand, the other way from how they start. */
    private val toggled = MutableStateFlow<Set<YearMonth>>(emptySet())

    /** Null until the entries have been read. */
    val state: StateFlow<HistoryUiState?> = combine(
        logStore.days.filterNotNull(),
        today.date,
        toggled,
        ::historyState,
    ).flowOn(computation).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Opens [month] if it is closed, and closes it if it is open. */
    fun toggle(month: YearMonth) = toggled.update { if (month in it) it - month else it + month }

    /** Opens [month], as when jumping to it; an open month stays open. */
    fun open(month: YearMonth) {
        val row = state.value?.rows?.firstOrNull { it is HistoryRow.Month && it.month == month } as? HistoryRow.Month
        if (row != null && !row.open) toggle(month)
    }
}
