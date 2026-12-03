package dev.nebojsadacevic.weightcaltracker.ui.goal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.data.GoalRepository
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** The goals behind the Goal screen and Today's goal card. */
class GoalViewModel(private val repository: GoalRepository) : ViewModel() {
    /** Every goal, oldest first. Null until read. */
    val goals: StateFlow<List<Goal>?> = repository.goals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setGoal(goal: Goal, today: LocalDate) {
        viewModelScope.launch { repository.setGoal(goal, today) }
    }

    fun endGoal(today: LocalDate) {
        viewModelScope.launch { repository.endGoal(today) }
    }
}
