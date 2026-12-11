package dev.nebojsadacevic.weightcaltracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class LogUiState(
    val today: LocalDate,
    /** Days with data, newest first. Null while loading. */
    val days: List<DaySummary>? = null,
)

/** The logged data shown by the Today and History screens. */
class LogViewModel(logStore: LogStore, private val today: Today) : ViewModel() {
    val state: StateFlow<LogUiState> =
        combine(logStore.days, today.date) { days, date -> LogUiState(date, days) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LogUiState(today.date.value))

    /** Call when the app comes to the foreground, as the date may have changed. */
    fun refreshToday() = today.refresh()
}
