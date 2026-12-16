package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.TrendSettings
import dev.nebojsadacevic.weightcaltracker.domain.recentStart
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatisticsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.stats.TYPING_PAUSE_MILLIS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import dev.nebojsadacevic.weightcaltracker.domain.ReverseDietPlan
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModelTest {
    private val today = LocalDate.parse("2026-12-10")
    private val dispatcher = UnconfinedTestDispatcher()
    private val repository = FakeRepository()
    private val settings = FakeSettingsRepository()
    private val goals = FakeGoalRepository()
    private val messages = AppMessages(CoroutineScope(dispatcher))
    private lateinit var viewModel: StatisticsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val store = LogStore(repository, CoroutineScope(dispatcher), dispatcher)
        viewModel = StatisticsViewModel(store, Today { today.atStartOfDay() }, settings, goals, messages, dispatcher, CoroutineScope(dispatcher))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val state get() = viewModel.state.value!!

    private suspend fun stored() = settings.settings.first()

    @Test
    fun nothingIsShownUntilTheScreenWatches() {
        assertNull(viewModel.state.value)
    }

    @Test
    fun showsTheStoredSettingsAndWhereTheCalorieAverageStarts() = runTest {
        watch(viewModel.state, dispatcher)

        assertEquals(TrendSettings(7, 14, 0), state.settings)
        assertEquals(0, state.weighting)
        assertEquals(1, state.calorieWeeks)
        assertEquals(recentStart(today, 1), state.calorieStart)
    }

    @Test
    fun aStepIsSavedAtOnce() = runTest {
        viewModel.stepSmoothing(10)
        viewModel.stepPrediction(21)
        viewModel.stepCalorieWeeks(3)

        assertEquals(TrendSettings(10, 21, 0), stored())
        assertEquals(3, settings.calorieWeeks.first())
    }

    @Test
    fun aTypedValueIsSavedOnceTypingPauses() = runTest {
        viewModel.typeSmoothing(1)
        advanceTimeBy(TYPING_PAUSE_MILLIS / 2)
        viewModel.typeSmoothing(12)
        advanceTimeBy(TYPING_PAUSE_MILLIS - 1)
        assertEquals(7, stored().smoothing)

        advanceTimeBy(2)

        assertEquals(12, stored().smoothing)
    }

    @Test
    fun aValueTypedJustBeforeTheScreenIsLeftIsStillSaved() = runTest {
        viewModel.typeSmoothing(3)
        // Leaving the screen ends the view model's own work.
        viewModel.viewModelScope.cancel()
        advanceTimeBy(TYPING_PAUSE_MILLIS + 1)

        assertEquals(3, stored().smoothing)
    }

    @Test
    fun typingSomethingInvalidDropsTheWaitingValue() = runTest {
        viewModel.typePrediction(3)
        viewModel.typePrediction(null)
        advanceTimeBy(TYPING_PAUSE_MILLIS * 2)

        assertEquals(14, stored().prediction)
    }

    @Test
    fun aStepReplacesAValueStillBeingTyped() = runTest {
        viewModel.typeCalorieWeeks(5)
        viewModel.stepCalorieWeeks(2)
        advanceTimeBy(TYPING_PAUSE_MILLIS * 2)

        assertEquals(2, settings.calorieWeeks.first())
    }

    @Test
    fun anEmptyTargetRemovesItOnceTypingPauses() = runTest {
        settings.setCalorieTarget(2000)

        viewModel.typeCalorieTarget(null)
        assertEquals(2000, settings.calorieTarget.first())
        advanceTimeBy(TYPING_PAUSE_MILLIS + 1)

        assertNull(settings.calorieTarget.first())
    }

    @Test
    fun draggingTheSliderShowsTheEffectBeforeSavingIt() = runTest {
        repository.givenWeighIns(today, count = 10)
        watch(viewModel.state, dispatcher)
        val plain = state.summary.trendGrams

        viewModel.dragWeighting(100)

        assertEquals(100, state.weighting)
        assertNotEquals(plain, state.summary.trendGrams)
        assertEquals(0, stored().weighting)

        viewModel.finishDragging()

        assertEquals(100, stored().weighting)
        assertEquals(100, state.weighting)
    }

    @Test
    fun theChartFollowsTheSliderAndShowsTheActiveGoalAndTarget() = runTest {
        repository.givenWeighIns(today, count = 10)
        settings.setCalorieTarget(2000)
        goals.setGoal(Goal(type = GoalType.MAINTAIN, startDate = today.minusDays(5), targetGrams = 90_000), today)
        watch(viewModel.state, dispatcher)

        assertEquals(10, state.chart.days.size)
        assertEquals(today, state.today)
        assertEquals(90_000, state.chart.goal!!.targetGrams)
        assertEquals(2000, state.chart.calorieTargetKcal)
        val plain = state.chart.days.last().trendGrams

        viewModel.dragWeighting(100)

        assertNotEquals(plain, state.chart.days.last().trendGrams, 0.01)
    }

    /** Four steady weeks up to last Sunday: 90 kg and 2000 kcal a day, so the burn is 2000. */
    private suspend fun givenFourSteadyWeeks() {
        val sunday = LocalDate.parse("2026-12-06")
        repository.givenWeighIns(sunday, count = 28, stepGrams = 0)
        repeat(28) { repository.givenCalories(sunday.minusDays(it.toLong()), 2000) }
    }

    @Test
    fun withAutoAdjustTheTargetFollowsTheBurnAndTheGoal() = runTest {
        givenFourSteadyWeeks()
        settings.setCalorieTarget(2500)
        watch(viewModel.state, dispatcher)
        assertEquals(2500, state.calorieTarget)
        assertFalse(state.targetIsAuto)

        viewModel.setAutoAdjust(true)
        assertEquals(2000, state.calorieTarget)
        assertTrue(state.targetIsAuto)
        assertEquals(2000, state.calories.need?.targetKcal)
        assertEquals(2000, state.chart.calorieTargetKcal)

        // Losing 0,5 kg a week takes 551 kcal a day off it.
        goals.setGoal(Goal(type = GoalType.LOSE, startDate = today, targetGrams = 85_000, weeklyRateGrams = 500), today)
        assertEquals(1450, state.calorieTarget)
    }

    @Test
    fun aRunningReverseDietSetsTheTargetBeforeAutoAdjust() = runTest {
        givenFourSteadyWeeks()
        settings.setCalorieTarget(2500)
        settings.setAutoAdjustTarget(true)
        // Started last Monday, raising 1800 by 50 every week
        settings.setReverseDiet(ReverseDietPlan(1800, 2000, 50, 1, LocalDate.parse("2026-12-07")))
        watch(viewModel.state, dispatcher)

        assertEquals(1800, state.calorieTarget)
        assertTrue(state.targetByReverseDiet)
        assertFalse(state.targetIsAuto)

        // Once it is stopped, auto-adjust sets it again
        settings.setReverseDiet(null)
        assertEquals(2000, state.calorieTarget)
        assertFalse(state.targetByReverseDiet)
    }

    @Test
    fun turningAutoAdjustOffKeepsTheTargetItSet() = runTest {
        givenFourSteadyWeeks()
        settings.setCalorieTarget(2500)
        watch(viewModel.state, dispatcher)
        viewModel.setAutoAdjust(true)

        viewModel.setAutoAdjust(false)

        assertEquals(2000, settings.calorieTarget.first())
        assertEquals(2000, state.calorieTarget)
        assertFalse(state.autoAdjust)
    }

    @Test
    fun withoutAnEstimateAutoAdjustWaitsAndKeepsTheTargetSetByHand() = runTest {
        settings.setCalorieTarget(2500)
        watch(viewModel.state, dispatcher)

        viewModel.setAutoAdjust(true)

        assertTrue(state.autoAdjust)
        assertFalse(state.targetIsAuto)
        assertEquals(2500, state.calorieTarget)
    }

    @Test
    fun theWeeksTheBurnAveragesAreSaved() = runTest {
        viewModel.stepBurnWeeks(8)
        assertEquals(8, settings.burnWeeks.first())
    }

    @Test
    fun aSettingThatCannotBeSavedSaysSoAndTheSliderGoesBack() = runTest {
        watch(viewModel.state, dispatcher)
        val stepped = async { messages.messages.first() }
        settings.failWrites = true

        viewModel.stepSmoothing(3)
        assertEquals("Not saved. The phone's storage may be full.", stepped.await().text.en())

        val dragged = async { messages.messages.first() }
        viewModel.dragWeighting(100)
        viewModel.finishDragging()
        dragged.await()
        assertEquals(stored().weighting, state.weighting)
    }
}
