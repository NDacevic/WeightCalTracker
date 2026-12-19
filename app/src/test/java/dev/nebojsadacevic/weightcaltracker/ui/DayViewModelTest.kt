package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.ui.today.DayViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DayViewModelTest {
    private var clock = LocalDate.parse("2026-12-10")
    private val dispatcher = UnconfinedTestDispatcher()
    private val repository = FakeRepository(FakeGoalRepository())
    private val today = Today { clock.atStartOfDay() }
    private lateinit var store: LogStore

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        store = LogStore(repository, CoroutineScope(dispatcher), dispatcher)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun nothingIsShownUntilTheScreenWatches() {
        assertNull(DayViewModel(repository, store, today, date = null).state.value)
    }

    @Test
    fun withoutADateShowsTodayAndFollowsIt() = runTest {
        repository.givenCalories(clock, 500)
        repository.givenCalories(clock.plusDays(1), 700)
        val viewModel = DayViewModel(repository, store, today, date = null)
        watch(viewModel.state, dispatcher)
        assertEquals(clock, viewModel.state.value?.date)
        assertEquals(500, viewModel.state.value?.day?.totalKcal)

        clock = clock.plusDays(1)
        today.refresh()

        assertEquals(clock, viewModel.state.value?.date)
        assertEquals(700, viewModel.state.value?.day?.totalKcal)
    }

    @Test
    fun withADateShowsThatDayWhateverTodayIs() = runTest {
        val date = clock.minusDays(3)
        repository.givenCalories(date, 1200)
        val viewModel = DayViewModel(repository, store, today, date)
        watch(viewModel.state, dispatcher)

        clock = clock.plusDays(1)
        today.refresh()

        assertEquals(date, viewModel.state.value?.date)
        assertEquals(1200, viewModel.state.value?.day?.totalKcal)
    }

    @Test
    fun aDayWithNothingLoggedHasNoEntries() = runTest {
        repository.givenCalories(clock.minusDays(1), 800)
        val viewModel = DayViewModel(repository, store, today, date = null)
        watch(viewModel.state, dispatcher)

        assertEquals(clock, viewModel.state.value?.date)
        assertNull(viewModel.state.value?.day)
    }

    @Test
    fun theDayCanBeMarkedAsAGuessAndUnmarked() = runTest {
        repository.givenCalories(clock, 800)
        repository.givenCalories(clock, 400)
        repository.givenCalories(clock.minusDays(1), 900)
        val viewModel = DayViewModel(repository, store, today, date = null)
        watch(viewModel.state, dispatcher)

        viewModel.setDayGuess(true)
        assertTrue(viewModel.state.value!!.day!!.allGuessed)
        // Only the shown day's entries
        assertEquals(listOf(true, true, false), repository.calorieEntries.value.map { it.guess })

        viewModel.setDayGuess(false)
        assertFalse(viewModel.state.value!!.day!!.guessed)
    }

    @Test
    fun theRouteArgumentIsAnEpochDay() {
        assertEquals(clock, dateFromArgument(clock.toEpochDay().toString()))
        assertNull(dateFromArgument(null))
        assertNull(dateFromArgument("not a day"))
    }
}
