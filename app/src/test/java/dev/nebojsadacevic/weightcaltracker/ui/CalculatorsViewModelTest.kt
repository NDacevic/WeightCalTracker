package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.DietBreakSettings
import dev.nebojsadacevic.weightcaltracker.domain.DietPhase
import dev.nebojsadacevic.weightcaltracker.domain.FixedPart
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.TargetAverage
import dev.nebojsadacevic.weightcaltracker.domain.TrainingSplit
import dev.nebojsadacevic.weightcaltracker.ui.calculators.CalcInput
import dev.nebojsadacevic.weightcaltracker.ui.calculators.Calculator
import dev.nebojsadacevic.weightcaltracker.ui.calculators.CalculatorsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.calculators.InputSource
import dev.nebojsadacevic.weightcaltracker.ui.calculators.ReverseDietState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class CalculatorsViewModelTest {
    /** A Wednesday: five days through Sunday, and the interval starts on Monday 7 December. */
    private val clock = LocalDate.parse("2026-12-16")
    private val dispatcher = UnconfinedTestDispatcher()
    private val goals = FakeGoalRepository()
    private val repository = FakeRepository(goals)
    private val settings = FakeSettingsRepository()
    private val today = Today { clock.atStartOfDay() }
    private lateinit var viewModel: CalculatorsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val store = LogStore(repository, CoroutineScope(dispatcher), dispatcher)
        viewModel = CalculatorsViewModel(store, today, settings, goals, AppMessages(CoroutineScope(dispatcher)), dispatcher)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val state get() = viewModel.state.value!!

    private fun type(text: String) = text.forEach { viewModel.type(if (it == '.') ',' else it) }

    @Test
    fun theTargetAverageStartsFromTheLogAndTheTarget() = runTest {
        repository.givenCalories(clock.minusDays(2), 2400)
        repository.givenCalories(clock.minusDays(1), 2500)
        // Today's entries do not count: today is still a day left
        repository.givenCalories(clock, 900)
        settings.setCalorieTarget(2300)
        watch(viewModel.state, dispatcher)

        assertEquals(2450, state.input(CalcInput.TARGET_AVERAGE_SO_FAR).number)
        assertEquals(2, state.input(CalcInput.TARGET_DAYS_SO_FAR).number)
        assertEquals(5, state.input(CalcInput.TARGET_DAYS_LEFT).number)
        assertEquals(InputSource.APP, state.input(CalcInput.TARGET_TARGET).source)
        // 7 days at 2300 less the 4900 already eaten, over 5 days
        assertEquals(TargetAverage.PerDay(2240, 11200), state.targetAverage)
    }

    @Test
    fun withoutLoggedDaysTheTargetAverageIsTheTarget() = runTest {
        settings.setCalorieTarget(2300)
        watch(viewModel.state, dispatcher)

        assertEquals("", state.input(CalcInput.TARGET_AVERAGE_SO_FAR).text.text)
        assertEquals(TargetAverage.PerDay(2300, 2300 * 5), state.targetAverage)
    }

    @Test
    fun typingReplacesTheAppsValueUntilItIsReset() = runTest {
        settings.setCalorieTarget(2300)
        watch(viewModel.state, dispatcher)
        viewModel.open(Calculator.TARGET_AVERAGE)
        assertEquals(CalcInput.TARGET_AVERAGE_SO_FAR, state.active)

        viewModel.select(CalcInput.TARGET_TARGET)
        type("2000")

        assertEquals("2000", state.input(CalcInput.TARGET_TARGET).text.text)
        assertEquals(InputSource.EDITED, state.input(CalcInput.TARGET_TARGET).source)
        // Typed values stay when the sheet closes
        viewModel.close()
        assertEquals(2000, state.input(CalcInput.TARGET_TARGET).number)

        viewModel.reset(Calculator.TARGET_AVERAGE)
        assertEquals(2300, state.input(CalcInput.TARGET_TARGET).number)
        assertEquals(InputSource.APP, state.input(CalcInput.TARGET_TARGET).source)
    }

    @Test
    fun inputsTakeCalculationsAndEqualsTurnsThemIntoTheResult() = runTest {
        watch(viewModel.state, dispatcher)
        viewModel.open(Calculator.WHAT_IF)
        viewModel.select(CalcInput.WHAT_IF_KCAL)
        type("700+300+550")
        assertEquals(1550, state.input(CalcInput.WHAT_IF_KCAL).number)

        viewModel.evaluate()
        assertEquals("1550", state.input(CalcInput.WHAT_IF_KCAL).text.text)
        // No logged days and 5 days at 1550
        assertEquals(1550, state.whatIf)
    }

    @Test
    fun weekdaysAndWeekendsSaysWhenItIsNotPossible() = runTest {
        settings.setCalorieTarget(2300)
        watch(viewModel.state, dispatcher)
        viewModel.open(Calculator.WEEK_SPLIT)
        viewModel.select(CalcInput.SPLIT_FIXED)
        type("2000")
        assertEquals(3050, state.weekSplit)

        viewModel.setFixedPart(FixedPart.WEEKENDS)
        viewModel.backspace()
        viewModel.backspace()
        viewModel.backspace()
        viewModel.backspace()
        type("9000")
        assertNull(state.weekSplit)
        assertTrue(state.complete(Calculator.WEEK_SPLIT))
    }

    @Test
    fun trainingDaysSplitTheWeek() = runTest {
        settings.setCalorieTarget(2300)
        watch(viewModel.state, dispatcher)
        viewModel.select(CalcInput.TRAINING_DAYS)
        type("3")
        viewModel.select(CalcInput.TRAINING_EXTRA)
        type("400")

        assertEquals(TrainingSplit(2129, 2529), state.training)
    }

    @Test
    fun theDietBreakWeeksAreRememberedAndTheWeekCounted() = runTest {
        watch(viewModel.state, dispatcher)
        viewModel.open(Calculator.DIET_BREAK)
        viewModel.setDietStart(LocalDate.parse("2026-10-19"))
        type("16")
        // No answer until the break's length is typed too
        assertNull(state.dietBreak)
        viewModel.select(CalcInput.BREAK_LENGTH)
        type("2")

        assertEquals(16, settings.storedDietBreak.value.weeks)
        assertEquals(2, settings.storedDietBreak.value.breakWeeks)
        val plan = state.dietBreak!!
        assertEquals(9, plan.week)
        assertEquals(7, plan.weeksToBreak)
        assertEquals(DietPhase.DIETING, plan.phase)
    }

    @Test
    fun aStartedReverseDietSetsTheTargetUntilItIsStopped() = runTest {
        settings.setCalorieTarget(2000)
        watch(viewModel.state, dispatcher)
        viewModel.open(Calculator.REVERSE_DIET)
        // Without an estimated burn, To is typed
        viewModel.select(CalcInput.REVERSE_TO)
        type("2300")
        val planning = state.reverseDiet as ReverseDietState.Planning
        assertEquals(LocalDate.parse("2026-12-21"), planning.plan?.start)

        viewModel.startReverseDiet()

        val running = state.reverseDiet as ReverseDietState.Running
        assertEquals(2300, running.plan.toKcal)
        // It starts next Monday; until then the target stays where it started
        assertNull(running.current)
        assertEquals(2000, state.app.target)
        assertEquals(2300, settings.calorieTarget.first())

        viewModel.stopReverseDiet()

        assertNull(settings.reverse.value)
        assertEquals(2000, settings.calorieTarget.first())
        assertTrue(state.reverseDiet is ReverseDietState.Planning)
    }

    @Test
    fun theDietStartStaysEmptyUntilPickedEvenWithAGoal() = runTest {
        goals.setGoal(Goal(type = GoalType.LOSE, startDate = LocalDate.parse("2026-12-11"), targetGrams = 85_000, weeklyRateGrams = 500), clock)
        watch(viewModel.state, dispatcher)
        viewModel.open(Calculator.DIET_BREAK)
        type("8")
        viewModel.select(CalcInput.BREAK_LENGTH)
        type("2")

        assertNull(state.dietStart.date)
        assertNull(state.dietBreak)

        // A diet that starts later is planned ahead
        viewModel.setDietStart(LocalDate.parse("2027-01-04"))
        assertEquals(DietPhase.NOT_STARTED, state.dietBreak?.phase)

    }

    @Test
    fun stopClearClearsTheWholeDietBreak() = runTest {
        settings.setCalorieTarget(2000)
        watch(viewModel.state, dispatcher)
        viewModel.open(Calculator.DIET_BREAK)
        viewModel.setDietStart(LocalDate.parse("2026-10-19"))
        type("8")
        viewModel.select(CalcInput.BREAK_LENGTH)
        type("2")
        viewModel.select(CalcInput.BREAK_KCAL)
        type("2600")
        viewModel.setBreakSetsTarget(true)
        assertEquals(2600, state.app.target)

        viewModel.reset(Calculator.DIET_BREAK)

        assertEquals(DietBreakSettings(), settings.storedDietBreak.value)
        assertNull(state.dietStart.date)
        assertNull(state.input(CalcInput.BREAK_WEEKS).number)
        assertNull(state.input(CalcInput.BREAK_LENGTH).number)
        assertNull(state.input(CalcInput.BREAK_KCAL).number)
        assertNull(state.dietBreak)
        assertEquals(false, state.onBreak)
        assertEquals(2000, state.app.target)
    }

    @Test
    fun aDietBreakCanSetTheTargetWhileItRuns() = runTest {
        settings.setCalorieTarget(2000)
        watch(viewModel.state, dispatcher)
        viewModel.open(Calculator.DIET_BREAK)
        // Eight weeks from 19 October, the break runs from Monday 14 to Sunday 27 December
        viewModel.setDietStart(LocalDate.parse("2026-10-19"))
        type("8")
        viewModel.select(CalcInput.BREAK_LENGTH)
        type("2")
        viewModel.select(CalcInput.BREAK_KCAL)
        type("2600")
        assertEquals(LocalDate.parse("2026-12-27"), state.dietBreak?.breakEnd)
        assertEquals(DietPhase.BREAK_DUE, state.dietBreak?.phase)
        assertEquals(2000, state.app.target)

        viewModel.setBreakSetsTarget(true)

        assertTrue(state.onBreak)
        assertEquals(2600, state.app.target)
        assertEquals(LocalDate.parse("2026-10-19"), settings.storedDietBreak.value.start)

        // Without an estimate, the typed calories stay in use
        viewModel.setBreakUseBurn(true)
        assertEquals(2600, state.breakKcal)
    }
}
