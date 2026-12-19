package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.on
import dev.nebojsadacevic.weightcaltracker.ui.LogStore
import dev.nebojsadacevic.weightcaltracker.ui.Today
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** One day's entries. */
data class DayUiState(
    val date: LocalDate,
    /** Null if nothing is logged on [date]. */
    val day: DaySummary?,
)

/** The entries of [date], or of today if it is null, for the weigh-in and calorie lists. */
class DayViewModel(
    private val repository: LogRepository,
    logStore: LogStore,
    today: Today,
    date: LocalDate?,
) : ViewModel() {
    /** Null until the entries have been read. */
    val state: StateFlow<DayUiState?> =
        combine(logStore.days.filterNotNull(), today.date) { days, todayDate ->
            val shown = date ?: todayDate
            DayUiState(shown, days.on(shown))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Marks all of the shown day's calorie entries as a guess, or none of them. */
    fun setDayGuess(guess: Boolean) {
        val date = state.value?.date ?: return
        viewModelScope.launch { repository.setDayGuess(date, guess) }
    }
}
