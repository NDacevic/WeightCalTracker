package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.AutoBackupSettings
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailure
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailureReason
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.TrendSettings
import dev.nebojsadacevic.weightcaltracker.ui.today.TodayViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class TodayViewModelTest {
    private var clock = LocalDate.parse("2026-12-10")
    private val dispatcher = UnconfinedTestDispatcher()
    private val goals = FakeGoalRepository()
    private val repository = FakeRepository(goals)
    private val settings = FakeSettingsRepository()
    private val today = Today { clock.atStartOfDay() }
    private lateinit var viewModel: TodayViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val store = LogStore(repository, CoroutineScope(dispatcher), dispatcher)
        viewModel = TodayViewModel(store, today, settings, goals, dispatcher)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val state get() = viewModel.state.value!!

    @Test
    fun nothingIsShownUntilTheScreenWatches() {
        assertNull(viewModel.state.value)
    }

    @Test
    fun showsTodaysEntriesAndTheLastDayWithAWeighIn() = runTest {
        repository.givenWeighIns(clock.minusDays(2), count = 1)
        repository.givenCalories(clock, 500)
        watch(viewModel.state, dispatcher)

        assertEquals(clock, state.today)
        assertEquals(500, state.day?.totalKcal)
        assertNull(state.day?.averageGrams)
        assertEquals(clock.minusDays(2), state.lastWeighed?.date)
    }

    @Test
    fun theTrendFollowsTheSmoothingSetting() = runTest {
        repository.givenWeighIns(clock, count = 10)
        watch(viewModel.state, dispatcher)
        assertEquals(7, state.trend?.values)

        settings.setSmoothing(3)

        assertEquals(3, state.trend?.values)
    }

    @Test
    fun theCalorieCardUsesTheWeeksAndTarget() = runTest {
        repository.givenCalories(clock.minusDays(1), 2400)
        watch(viewModel.state, dispatcher)
        assertNull(state.calories.need)

        settings.setCalorieTarget(2000)

        assertEquals(2400, state.calories.average?.kcal)
        assertEquals(1600, state.calories.need?.neededKcal)
    }

    @Test
    fun anActiveGoalShowsItsProgress() = runTest {
        repository.givenWeighIns(clock, count = 3)
        goals.setGoal(Goal(type = GoalType.LOSE, startDate = clock, targetGrams = 80_000, weeklyRateGrams = 500), clock)
        watch(viewModel.state, dispatcher)
        assertTrue(state.goal is GoalProgress.Directional)

        goals.endGoal(clock)

        assertNull(state.goal)
    }

    @Test
    fun aNewDayStartsOnceTodayIsRefreshed() = runTest {
        repository.givenCalories(clock, 500)
        watch(viewModel.state, dispatcher)
        assertEquals(500, state.day?.totalKcal)

        clock = clock.plusDays(1)
        today.refresh()

        assertEquals(clock, state.today)
        assertNull(state.day)
        assertEquals(500, state.calories.average?.kcal)
    }

    @Test
    fun usesTheStoredSettings() = runTest {
        val custom = FakeSettingsRepository(TrendSettings(smoothing = 2))
        val store = LogStore(repository, CoroutineScope(dispatcher), dispatcher)
        val other = TodayViewModel(store, today, custom, goals, dispatcher)
        repository.givenWeighIns(clock, count = 10)
        watch(other.state, dispatcher)

        assertEquals(2, other.state.value!!.trend?.values)
    }

    @Test
    fun aFailedDailyBackupIsShownWhileItIsOn() = runTest {
        watch(viewModel.state, dispatcher)
        assertNull(state.backupFailure)

        val failure = BackupFailure(clock.atTime(4, 0), BackupFailureReason.FOLDER_GONE)
        settings.storedAutoBackup.value = AutoBackupSettings(folder = "content://backups", failure = failure)
        assertEquals(failure, state.backupFailure)

        settings.storedAutoBackup.value = AutoBackupSettings(failure = failure)
        assertNull(state.backupFailure)
    }
}
