package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.data.Undo
import dev.nebojsadacevic.weightcaltracker.domain.CalorieDay
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorState
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Keeps entries in memory. */
private class FakeRepository : LogRepository {
    override val weighIns = MutableStateFlow(emptyList<WeighIn>())
    override val calorieDays = MutableStateFlow(emptyList<CalorieDay>())
    private var nextId = 1L

    override suspend fun allWeighIns() = weighIns.value

    override suspend fun caloriesOn(date: LocalDate) =
        calorieDays.value.firstOrNull { it.date == date }

    override suspend fun saveWeighIn(weighIn: WeighIn): Undo {
        val before = weighIns.value
        val saved = if (weighIn.id == 0L) weighIn.copy(id = nextId++) else weighIn
        weighIns.value = before.filterNot { it.id == saved.id } + saved
        return { weighIns.value = before }
    }

    override suspend fun deleteWeighIn(id: Long): Undo {
        val before = weighIns.value
        weighIns.value = before.filterNot { it.id == id }
        return { weighIns.value = before }
    }

    override suspend fun saveCalories(day: CalorieDay): Undo {
        val before = calorieDays.value
        calorieDays.value = before.filterNot { it.date == day.date } + day
        return { calorieDays.value = before }
    }

    override suspend fun deleteCalories(date: LocalDate): Undo {
        val before = calorieDays.value
        calorieDays.value = before.filterNot { it.date == date }
        return { calorieDays.value = before }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModelTest {
    private val now = LocalDateTime.parse("2026-11-30T08:15:42")
    private val today = now.toLocalDate()
    private val yesterday = today.minusDays(1)
    private val repository = FakeRepository()
    private lateinit var viewModel: EditorViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = EditorViewModel(repository) { now }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun type(keys: String) = keys.forEach(viewModel::type)

    private val weightEditor get() = viewModel.state.value as EditorState.Weight

    private val calorieEditor get() = viewModel.state.value as EditorState.Calories

    private suspend fun givenWeight(grams: Int, time: String = "2026-11-29T07:00") {
        repository.saveWeighIn(WeighIn(measuredAt = LocalDateTime.parse(time), grams = grams))
    }

    @Test
    fun newWeighInStartsEmptyAndKnowsTheLastWeight() = runTest {
        givenWeight(95_300)

        viewModel.addWeight()

        assertEquals("", weightEditor.weight.text)
        assertFalse(weightEditor.canSave)
        assertEquals(95_300, weightEditor.previous?.grams)
        assertEquals("2026-11-30T08:15", weightEditor.measuredAt.toString())
    }

    @Test
    fun theLastWeightFollowsTheChosenDate() = runTest {
        givenWeight(96_000, "2026-11-20T07:00")
        givenWeight(95_300)
        viewModel.addWeight()

        viewModel.setDate(LocalDate.parse("2026-11-25"))
        assertEquals(96_000, weightEditor.previous?.grams)

        viewModel.setDate(LocalDate.parse("2026-11-10"))
        assertNull(weightEditor.previous)
    }

    @Test
    fun savingAWeighInStoresItAndCanBeUndone() = runTest {
        viewModel.addWeight()
        type("95.4")
        viewModel.addBodyFat()
        type("12.5")
        viewModel.setNote("  salty dinner ")

        viewModel.save()

        val saved = repository.weighIns.value.single()
        assertEquals(95_400, saved.grams)
        assertEquals(125, saved.bodyFatTenths)
        assertEquals("salty dinner", saved.note)
        assertNull(saved.expression)
        assertNull(viewModel.state.value)

        viewModel.undo(viewModel.messages.first())
        assertTrue(repository.weighIns.value.isEmpty())
    }

    @Test
    fun emptyBodyFatAndNoteAreLeftOut() = runTest {
        viewModel.addWeight()
        type("95")
        viewModel.addBodyFat()
        viewModel.setNote("")

        viewModel.save()

        val saved = repository.weighIns.value.single()
        assertNull(saved.bodyFatTenths)
        assertNull(saved.note)
    }

    @Test
    fun anUnusualWeightNeedsConfirmation() = runTest {
        givenWeight(95_300)
        viewModel.addWeight()
        type("59.3")

        viewModel.save()

        assertNotNull(weightEditor.confirmAgainst)
        assertEquals(1, repository.weighIns.value.size)

        viewModel.save(confirmed = true)

        assertEquals(2, repository.weighIns.value.size)
        assertNull(viewModel.state.value)
    }

    @Test
    fun editingKeepsTheEntryAndDeletingCanBeUndone() = runTest {
        givenWeight(95_300)
        viewModel.editWeight(repository.weighIns.value.single())
        type("95.6")
        viewModel.save()
        assertEquals(95_600, repository.weighIns.value.single().grams)
        viewModel.messages.first()

        viewModel.editWeight(repository.weighIns.value.single())
        viewModel.delete()
        assertTrue(repository.weighIns.value.isEmpty())

        viewModel.undo(viewModel.messages.first())
        assertEquals(95_600, repository.weighIns.value.single().grams)
    }

    @Test
    fun caloriesAreAppendedToTheSavedCalculation() = runTest {
        repository.saveCalories(CalorieDay(today, 1070, "450+620"))

        viewModel.editCalories()
        type("+350")
        viewModel.save()

        assertEquals(CalorieDay(today, 1420, "450+620+350"), repository.calorieDays.value.single())
    }

    @Test
    fun unfinishedCaloriesCannotBeSaved() = runTest {
        viewModel.editCalories()
        type("450+")

        assertFalse(calorieEditor.canSave)
        viewModel.save()

        assertTrue(repository.calorieDays.value.isEmpty())
    }

    @Test
    fun changingDateBeforeTypingShowsThatDaysValue() = runTest {
        repository.saveCalories(CalorieDay(yesterday, 1500, "1500"))
        viewModel.editCalories()

        viewModel.setDate(yesterday)

        assertEquals("1500", calorieEditor.input.text)
        assertFalse(calorieEditor.replacesOtherValue)
    }

    @Test
    fun changingDateAfterTypingWarnsBeforeReplacing() = runTest {
        repository.saveCalories(CalorieDay(yesterday, 1500, "1500"))
        viewModel.editCalories()
        type("2000")

        viewModel.setDate(yesterday)

        assertEquals("2000", calorieEditor.input.text)
        assertTrue(calorieEditor.replacesOtherValue)
    }
}
