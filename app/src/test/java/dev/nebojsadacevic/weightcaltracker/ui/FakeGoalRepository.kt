package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.data.GoalRepository
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

/** Keeps the goals in memory. [FakeRepository] can share them, as both real repositories share one database. */
class FakeGoalRepository : GoalRepository {
    val current = MutableStateFlow<List<Goal>>(emptyList())
    override val goals: Flow<List<Goal>> = current
    private var nextId = 1L

    /** While true, setting and ending a goal fail, as when the phone's storage is full. */
    var failWrites = false

    /** An id no goal has had yet, like the database's autoincrement. */
    fun newId() = nextId++

    override suspend fun allGoals(): List<Goal> = current.value

    override suspend fun setGoal(goal: Goal, today: LocalDate) {
        if (failWrites) throw IllegalStateException("disk full")
        val ended = current.value.map { if (it.active) it.copy(endDate = today) else it }
        current.value = ended + goal.copy(id = newId(), endDate = null)
    }

    override suspend fun endGoal(today: LocalDate) {
        current.value = current.value.map { if (it.active) it.copy(endDate = today) else it }
    }

    override suspend fun replaceAll(goals: List<Goal>) {
        current.value = goals.map { it.copy(id = newId()) }
    }
}
