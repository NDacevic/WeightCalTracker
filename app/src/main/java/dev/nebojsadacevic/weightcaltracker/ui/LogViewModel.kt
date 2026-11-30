package dev.nebojsadacevic.weightcaltracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.summariseDays
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class LogUiState(
    val today: LocalDate = LocalDate.now(),
    /** Days with data, newest first. Null while loading. */
    val days: List<DaySummary>? = null,
)

/** The logged data shown by the Today and History screens. */
class LogViewModel(
    repository: LogRepository,
    private val currentDate: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val today = MutableStateFlow(currentDate())

    val state: StateFlow<LogUiState> =
        combine(repository.weighIns, repository.calorieEntries, today) { weighIns, calories, today ->
            LogUiState(today, summariseDays(weighIns, calories))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LogUiState(currentDate()))

    /** Call when the app comes to the foreground, as the date may have changed. */
    fun refreshToday() {
        today.value = currentDate()
    }
}
