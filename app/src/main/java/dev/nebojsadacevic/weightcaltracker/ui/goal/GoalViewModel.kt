package dev.nebojsadacevic.weightcaltracker.ui.goal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.data.GoalRepository
import dev.nebojsadacevic.weightcaltracker.data.SettingsRepository
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.goalProgress
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.AppMessages
import dev.nebojsadacevic.weightcaltracker.ui.LogStore
import dev.nebojsadacevic.weightcaltracker.ui.Today
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** The goal as Settings and Details show it. */
data class GoalUiState(
    val today: LocalDate,
    /** The goal being worked towards; null if there is none. */
    val active: Goal?,
    /** How [active] is going; null without an active goal or a weigh-in. */
    val progress: GoalProgress?,
)

/** The goals behind the Goal card in Settings and the goal cards on Details. */
class GoalViewModel(
    private val repository: GoalRepository,
    logStore: LogStore,
    private val today: Today,
    settings: SettingsRepository,
    private val messages: AppMessages,
    computation: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    /** Null until everything has been read. */
    val state: StateFlow<GoalUiState?> = combine(
        repository.goals,
        logStore.days.filterNotNull(),
        today.date,
        settings.settings,
    ) { goals, days, date, trendSettings ->
        val active = goals.firstOrNull { it.active }
        GoalUiState(
            today = date,
            active = active,
            progress = active?.let { goalProgress(it, days, date, trendSettings) },
        )
    }.flowOn(computation).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Makes [goal] the active one from today, ending the one before it. */
    fun setGoal(goal: Goal) {
        save { repository.setGoal(goal, today.date.value) }
    }

    /** Ends the active goal today, keeping it in the history. */
    fun endGoal() {
        save { repository.endGoal(today.date.value) }
    }

    /** Runs a change to the goals; if it fails, a message says so instead of the app crashing. */
    private fun save(change: suspend () -> Unit) {
        viewModelScope.launch { messages.attempt(uiText(R.string.change_not_saved), change) }
    }
}
