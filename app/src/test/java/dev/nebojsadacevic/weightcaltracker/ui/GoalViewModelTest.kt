package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class GoalViewModelTest {
    private var clock = LocalDate.parse("2026-12-03")
    private val dispatcher = UnconfinedTestDispatcher()
    private val goals = FakeGoalRepository()
    private val repository = FakeRepository(goals)
    private val today = Today { clock.atStartOfDay() }
    private val messages = AppMessages(CoroutineScope(dispatcher))
    private lateinit var viewModel: GoalViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val store = LogStore(repository, CoroutineScope(dispatcher), dispatcher)
        viewModel = GoalViewModel(goals, store, today, FakeSettingsRepository(), messages, dispatcher)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val state get() = viewModel.state.value!!

    private fun goal(target: Int) =
        Goal(type = GoalType.LOSE, startDate = clock, targetGrams = target, weeklyRateGrams = 500)

    @Test
    fun nothingIsShownUntilTheScreenWatches() {
        assertNull(viewModel.state.value)
    }

    @Test
    fun settingAGoalMakesItActiveAndEndsTheOldOneToday() = runTest {
        watch(viewModel.state, dispatcher)
        viewModel.setGoal(goal(80_000))
        clock = clock.plusDays(10)
        today.refresh()

        viewModel.setGoal(goal(75_000))

        assertEquals(75_000, state.active?.targetGrams)
        // The old goal is kept, though no longer shown, ended today.
        val ended = goals.goals.first().filter { !it.active }
        assertEquals(listOf(80_000), ended.map { it.targetGrams })
        assertEquals(clock, ended.single().endDate)
    }

    @Test
    fun endingAGoalKeepsItStored() = runTest {
        watch(viewModel.state, dispatcher)
        viewModel.setGoal(goal(80_000))
        viewModel.setGoal(goal(75_000))

        viewModel.endGoal()

        assertNull(state.active)
        assertEquals(listOf(80_000, 75_000), goals.goals.first().map { it.targetGrams })
        assertTrue(goals.goals.first().none { it.active })
    }

    @Test
    fun theActiveGoalShowsItsProgressOnceThereIsAWeighIn() = runTest {
        watch(viewModel.state, dispatcher)
        viewModel.setGoal(goal(80_000))
        assertNull(state.progress)

        repository.givenWeighIns(clock, count = 3)

        assertTrue(state.progress is GoalProgress.Directional)
    }

    @Test
    fun aGoalThatCannotBeSavedSaysSo() = runTest {
        val message = async { messages.messages.first() }
        goals.failWrites = true

        viewModel.setGoal(goal(85_000))

        assertEquals("Not saved. The phone's storage may be full.", message.await().text.en())
        assertTrue(goals.current.value.isEmpty())
    }
}
