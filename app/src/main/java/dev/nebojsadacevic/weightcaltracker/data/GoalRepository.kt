package dev.nebojsadacevic.weightcaltracker.data

import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

interface GoalRepository {
    /** Every goal, oldest first. At most one is active. */
    val goals: Flow<List<Goal>>

    suspend fun allGoals(): List<Goal>

    /** Ends the active goal on [today], if there is one, and makes [goal] the active one. */
    suspend fun setGoal(goal: Goal, today: LocalDate)

    /** Ends the active goal on [today], keeping it in the history. */
    suspend fun endGoal(today: LocalDate)

    /** Removes every goal and puts [goals] in their place. */
    suspend fun replaceAll(goals: List<Goal>)
}

class RoomGoalRepository(database: AppDatabase) : GoalRepository {
    private val dao = database.goalDao()

    override val goals: Flow<List<Goal>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun allGoals(): List<Goal> = dao.all().map { it.toModel() }

    override suspend fun setGoal(goal: Goal, today: LocalDate) {
        dao.replaceActive(goal.copy(id = 0, endDate = null).toEntity(), today.toEpochDay())
    }

    override suspend fun endGoal(today: LocalDate) = dao.endActive(today.toEpochDay())

    override suspend fun replaceAll(goals: List<Goal>) = dao.replaceAll(goals.map { it.toEntity() })
}

private fun GoalEntity.toModel() = Goal(
    id = id,
    type = GoalType.valueOf(type),
    startDate = LocalDate.ofEpochDay(startDate),
    endDate = endDate?.let(LocalDate::ofEpochDay),
    targetGrams = targetGrams,
    weeklyRateGrams = weeklyRateGrams,
    rangeGrams = rangeGrams,
)

private fun Goal.toEntity() = GoalEntity(
    id = id,
    type = type.name,
    startDate = startDate.toEpochDay(),
    endDate = endDate?.toEpochDay(),
    targetGrams = targetGrams,
    weeklyRateGrams = weeklyRateGrams,
    rangeGrams = rangeGrams,
)
