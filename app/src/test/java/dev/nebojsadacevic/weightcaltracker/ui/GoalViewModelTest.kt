package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class GoalViewModelTest {
    private val today = LocalDate.parse("2026-12-03")
    private val repository = FakeGoalRepository()
    private lateinit var viewModel: GoalViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = GoalViewModel(repository)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun goal(target: Int) = Goal(type = GoalType.LOSE, startDate = today, targetGrams = target, weeklyRateGrams = 500)

    @Test
    fun goalsAreUnknownUntilSomeoneWatches() {
        assertNull(viewModel.goals.value)
    }

    @Test
    fun settingAGoalMakesItActiveAndEndsTheOldOne() = runTest {
        val job = viewModel.goals.launchIn(CoroutineScope(Dispatchers.Main))
        viewModel.setGoal(goal(80_000), today)
        viewModel.setGoal(goal(75_000), today.plusDays(10))
        val goals = viewModel.goals.value!!
        assertEquals(listOf(80_000, 75_000), goals.map { it.targetGrams })
        assertEquals(listOf(today.plusDays(10), null), goals.map { it.endDate })
        job.cancelAndJoin()
    }

    @Test
    fun endingAGoalKeepsItInTheHistory() = runTest {
        val job = viewModel.goals.launchIn(CoroutineScope(Dispatchers.Main))
        viewModel.setGoal(goal(80_000), today)
        viewModel.endGoal(today.plusDays(5))
        assertEquals(listOf(today.plusDays(5)), viewModel.goals.value!!.map { it.endDate })
        job.cancelAndJoin()
    }
}
