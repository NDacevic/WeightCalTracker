package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.MAX_NOTE_LENGTH
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorState
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorViewModel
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModelTest {
    private val now = LocalDateTime.parse("2026-11-30T08:15:42")
    private val today = now.toLocalDate()
    private val yesterday = today.minusDays(1)
    private val repository = FakeRepository()
    private val dispatcher = UnconfinedTestDispatcher()
    private val appMessages = AppMessages(CoroutineScope(dispatcher))
    private lateinit var viewModel: EditorViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val store = LogStore(repository, CoroutineScope(dispatcher), dispatcher)
        viewModel = EditorViewModel(repository, store, Today { now }, appMessages)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun type(keys: String) = keys.forEach(viewModel::type)

    private val weightEditor get() = viewModel.state.value as EditorState.Weight

    private val calorieEditor get() = viewModel.state.value as EditorState.Calories

    private suspend fun givenWeight(grams: Int, time: String = "2026-11-29T07:00") {
        repository.saveWeighIn(WeighIn(measuredAt = LocalDateTime.parse(time), grams = grams))
    }

    private suspend fun givenCalories(expression: String, kcal: Int, date: LocalDate = today) {
        repository.saveCalorieEntry(
            CalorieEntry(date = date, kcal = kcal, expression = expression)
        )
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

        appMessages.undo(appMessages.messages.first())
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
    fun removingTheNoteOfASavedWeighInDeletesIt() = runTest {
        viewModel.addWeight()
        type("95")
        viewModel.setNote("Salty dinner")
        viewModel.save()

        viewModel.editWeight(repository.weighIns.value.single())
        viewModel.setNote(null)
        viewModel.save()

        assertNull(repository.weighIns.value.single().note)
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
        appMessages.messages.first()

        viewModel.editWeight(repository.weighIns.value.single())
        viewModel.delete()
        assertTrue(repository.weighIns.value.isEmpty())

        appMessages.undo(appMessages.messages.first())
        assertEquals(95_600, repository.weighIns.value.single().grams)
    }

    @Test
    fun newCalorieEntryStartsEmptyAndShowsTheDaysTotal() = runTest {
        givenCalories("450+620", 1070)
        givenCalories("999", 999, yesterday)

        viewModel.addCalories()

        assertEquals("", calorieEditor.input.text)
        assertEquals(1070, calorieEditor.dayTotal)
        assertFalse(calorieEditor.canDelete)
    }

    @Test
    fun aNoteKeepsToItsLongestLength() = runTest {
        viewModel.addCalories()
        type("350")
        viewModel.setNote("x".repeat(MAX_NOTE_LENGTH + 50))

        viewModel.save()

        assertEquals(MAX_NOTE_LENGTH, repository.calorieEntries.value.single().note?.length)
    }

    @Test
    fun savingAddsAnEntryBesideTheEarlierOnes() = runTest {
        givenCalories("450+620", 1070)
        viewModel.addCalories()
        type("350")
        viewModel.setNote("  Pasta ")

        viewModel.save()

        val saved = repository.calorieEntries.value
        assertEquals(listOf(1070, 350), saved.map { it.kcal })
        assertEquals("Pasta", saved.last().note)

        appMessages.undo(appMessages.messages.first())
        assertEquals(listOf(1070), repository.calorieEntries.value.map { it.kcal })
    }

    @Test
    fun editingACalculationAddsToItAndKeepsTheEntry() = runTest {
        givenCalories("450+620", 1070)
        val entry = repository.calorieEntries.value.single()

        viewModel.editCalories(entry)
        type("+350")
        viewModel.save()

        assertEquals(
            entry.copy(kcal = 1420, expression = "450+620+350"),
            repository.calorieEntries.value.single(),
        )
    }

    @Test
    fun typingReplacesASingleSavedNumber() = runTest {
        givenCalories("500", 500)

        viewModel.editCalories(repository.calorieEntries.value.single())
        type("650")

        assertEquals("650", calorieEditor.input.text)
    }

    @Test
    fun deletingAnEntryLeavesTheOthersAndCanBeUndone() = runTest {
        givenCalories("500", 500)
        givenCalories("300", 300)

        viewModel.editCalories(repository.calorieEntries.value.first())
        viewModel.delete()

        assertEquals(listOf(300), repository.calorieEntries.value.map { it.kcal })

        appMessages.undo(appMessages.messages.first())
        assertEquals(2, repository.calorieEntries.value.size)
    }

    @Test
    fun unfinishedCaloriesCannotBeSaved() = runTest {
        viewModel.addCalories()
        type("450+")

        assertFalse(calorieEditor.canSave)
        viewModel.save()

        assertTrue(repository.calorieEntries.value.isEmpty())
    }

    @Test
    fun changingTheDateKeepsWhatWasTyped() = runTest {
        givenCalories("1500", 1500, yesterday)
        viewModel.addCalories()
        type("200")

        viewModel.setDate(yesterday)

        assertEquals("200", calorieEditor.input.text)
        assertEquals(1500, calorieEditor.dayTotal)
        viewModel.save()
        assertEquals(
            listOf(yesterday, yesterday),
            repository.calorieEntries.value.map { it.date },
        )
    }

    @Test
    fun theLastWeightFollowsTheChosenTime() = runTest {
        givenWeight(96_000, "2026-11-30T06:00")
        givenWeight(95_300, "2026-11-30T07:00")
        viewModel.addWeight()
        assertEquals(95_300, weightEditor.previous?.grams)

        viewModel.setTime(6, 30)

        assertEquals(96_000, weightEditor.previous?.grams)
    }

    @Test
    fun theEditorKnowsTheAppsToday() = runTest {
        viewModel.addCalories(yesterday)

        assertEquals(today, calorieEditor.today)
        assertEquals(yesterday, calorieEditor.date)
    }

    @Test
    fun anEditedEntryIsNotShownAgainstAnother() = runTest {
        givenWeight(96_000, "2026-11-29T06:00")
        givenWeight(95_300)

        viewModel.editWeight(repository.weighIns.value.last())

        assertNull(weightEditor.previous)
    }

    @Test
    fun aSaveThatFailsKeepsTheEditorOpenAndSaysSo() = runTest {
        val message = async { appMessages.messages.first() }
        viewModel.addCalories()
        type("350")
        repository.failWrites = true

        viewModel.save()

        assertEquals("Not saved. The phone's storage may be full.", message.await().text.en())
        assertNull(message.await().undo)
        assertEquals("350", calorieEditor.input.text)
        assertTrue(repository.calorieEntries.value.isEmpty())
    }

    @Test
    fun anUndoThatFailsSaysSo() = runTest {
        viewModel.addCalories()
        type("350")
        viewModel.save()
        val saved = appMessages.messages.first()
        repository.failWrites = true
        val problem = async { appMessages.messages.first() }

        appMessages.undo(AppMessage(saved.text) { repository.deleteCalorieEntry(1) })

        assertEquals("The change could not be undone.", problem.await().text.en())
    }
}
