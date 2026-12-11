package dev.nebojsadacevic.weightcaltracker.ui.goal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.data.GoalRepository
import dev.nebojsadacevic.weightcaltracker.data.SettingsRepository
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.goalProgress
import dev.nebojsadacevic.weightcaltracker.ui.LogStore
import dev.nebojsadacevic.weightcaltracker.ui.Today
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

/** Everything the Goal screen shows. */
data class GoalUiState(
    val today: LocalDate,
    /** The goal being worked towards; null if there is none. */
    val active: Goal?,
    /** How [active] is going; null without an active goal or a weigh-in. */
    val progress: GoalProgress?,
    /** The goals that have ended, newest first. */
    val earlier: List<Goal>,
)

/** The goals behind the Goal screen. */
class GoalViewModel(
    private val repository: GoalRepository,
    logStore: LogStore,
    private val today: Today,
    settings: SettingsRepository,
    computation: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    /** Null until everything has been read. */
    val state: StateFlow<GoalUiState?> = combine(
        repository.goals,
        logStore.days.filterNotNull(),
        today.date,
        settings.settings,
    ) { goals, days, date, stats ->
        val active = goals.firstOrNull { it.active }
        GoalUiState(
            today = date,
            active = active,
            progress = active?.let { goalProgress(it, days, date, stats) },
            earlier = goals.filter { !it.active }.asReversed(),
        )
    }.flowOn(computation).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Makes [goal] the active one from today, ending the one before it. */
    fun setGoal(goal: Goal) {
        viewModelScope.launch { repository.setGoal(goal, today.date.value) }
    }

    /** Ends the active goal today, keeping it in the history. */
    fun endGoal() {
        viewModelScope.launch { repository.endGoal(today.date.value) }
    }
}
