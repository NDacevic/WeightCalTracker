package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.data.GoalRepository
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

/** Keeps the goals in memory. */
class FakeGoalRepository : GoalRepository {
    private val current = MutableStateFlow<List<Goal>>(emptyList())
    override val goals: Flow<List<Goal>> = current

    override suspend fun allGoals(): List<Goal> = current.value

    override suspend fun setGoal(goal: Goal, today: LocalDate) {
        val ended = current.value.map { if (it.active) it.copy(endDate = today) else it }
        current.value = ended + goal.copy(id = ended.size + 1L, endDate = null)
    }

    override suspend fun endGoal(today: LocalDate) {
        current.value = current.value.map { if (it.active) it.copy(endDate = today) else it }
    }

    override suspend fun replaceAll(goals: List<Goal>) {
        current.value = goals
    }
}
