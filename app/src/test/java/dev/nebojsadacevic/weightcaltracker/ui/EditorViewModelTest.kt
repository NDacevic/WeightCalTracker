package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.MAX_NOTE_LENGTH
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.ui.editor.FoodPicker
import dev.nebojsadacevic.weightcaltracker.domain.FieldValue
import dev.nebojsadacevic.weightcaltracker.domain.FoodUnit
import dev.nebojsadacevic.weightcaltracker.domain.Food
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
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
    fun newWeighInStartsEmptyAtTheTimeNow() = runTest {
        viewModel.addWeight()

        assertEquals("", weightEditor.weight.text)
        assertFalse(weightEditor.canSave)
        assertEquals("2026-11-30T08:15", weightEditor.measuredAt.toString())
    }

    @Test
    fun savingAWeighInStoresItAndCanBeUndone() = runTest {
        viewModel.addWeight()
        type("95.4")
        viewModel.selectField(NumberField.BODY_FAT)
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
        viewModel.setNote("")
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
    fun newCalorieEntryStartsEmpty() = runTest {
        viewModel.addCalories()

        assertEquals("", calorieEditor.input.text)
        assertFalse(calorieEditor.canDelete)
    }

    @Test
    fun equalsTurnsAFinishedCalculationIntoItsResult() = runTest {
        viewModel.addCalories()
        type("(450+620)÷2")
        viewModel.evaluate()
        assertEquals("535", calorieEditor.input.text)

        // An unfinished calculation stays as it is
        viewModel.clearInput()
        type("450+")
        viewModel.evaluate()
        assertEquals("450+", calorieEditor.input.text)

        // A weight keeps one decimal, with the app's comma
        viewModel.addWeight()
        type("95,4+0,25")
        viewModel.evaluate()
        assertEquals("95,7", weightEditor.weight.text)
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
    fun aGuessIsSavedAndShownAgainWhenEditing() = runTest {
        viewModel.addCalories()
        assertFalse(calorieEditor.guess)
        type("3000")
        viewModel.setGuess(true)
        viewModel.save()

        val saved = repository.calorieEntries.value.single()
        assertTrue(saved.guess)
        viewModel.editCalories(saved)
        assertTrue(calorieEditor.guess)
    }

    @Test
    fun aNewEntryOnAGuessedDayIsAGuessUntilUnmarked() = runTest {
        givenCalories("2000", 2000)
        givenCalories("500", 500)
        repository.setDayGuess(today, true)

        viewModel.addCalories()
        assertTrue(calorieEditor.guess)
        // Unmarking the new one leaves the others marked, so the day is no longer all a guess.
        viewModel.setGuess(false)
        type("300")
        viewModel.save()
        assertEquals(listOf(true, true, false), repository.calorieEntries.value.map { it.guess })

        viewModel.addCalories()
        assertFalse(calorieEditor.guess)
        viewModel.close()
        // Another day is not affected.
        viewModel.addCalories(today.minusDays(1))
        assertFalse(calorieEditor.guess)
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
        viewModel.save()
        assertEquals(
            listOf(yesterday, yesterday),
            repository.calorieEntries.value.map { it.date },
        )
    }

    @Test
    fun theEditorKnowsTheAppsToday() = runTest {
        viewModel.addCalories(yesterday)

        assertEquals(today, calorieEditor.today)
        assertEquals(yesterday, calorieEditor.date)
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

    @Test
    fun pickedFoodsAreAddedToTheCalculationAndNameTheMeal() = runTest {
        repository.saveFood(Food(name = "Grilled chicken", unit = FoodUnit.PER_100_G, kcal = 239))
        repository.saveFood(Food(name = "Cooked rice", unit = FoodUnit.PER_100_G, kcal = 121))
        watch(viewModel.pickerState, dispatcher)
        viewModel.addCalories()

        viewModel.openFoods()
        viewModel.pickFood(repository.foods.value[0])
        type("150")
        assertEquals(359, viewModel.pickerState.value?.amountKcal)
        viewModel.addFoodToEntry()

        assertNull(viewModel.pickerState.value)
        assertEquals("239×1,5", calorieEditor.input.text)
        assertEquals("Grilled chicken", calorieEditor.note)
        assertEquals(now.withSecond(0).withNano(0).toLocalDate(), repository.foods.value[0].lastUsed?.toLocalDate())

        // A second food comes after a +, and the meal keeps its name
        viewModel.openFoods()
        assertEquals(listOf("Grilled chicken"), viewModel.pickerState.value?.recent?.map { it.name })
        viewModel.pickFood(repository.foods.value[1])
        type("200")
        viewModel.addFoodToEntry()
        assertEquals("239×1,5+121×2", calorieEditor.input.text)
        assertEquals("Grilled chicken", calorieEditor.note)
        assertEquals(601, (NumberField.CALORIES.parse(calorieEditor.input.text) as FieldValue.Valid).steps)
    }

    @Test
    fun anAmountMustBeAboveNothingAndCalculationsAreWorkedOut() = runTest {
        repository.saveFood(Food(name = "Pizza dough", unit = FoodUnit.PER_ITEM, kcal = 750, itemName = "dough"))
        watch(viewModel.pickerState, dispatcher)
        viewModel.addCalories()
        viewModel.openFoods()
        viewModel.pickFood(repository.foods.value.single())

        type("0")
        assertNull(viewModel.pickerState.value?.amountKcal)
        viewModel.addFoodToEntry()
        assertTrue(viewModel.pickerState.value?.step is FoodPicker.Amount)

        viewModel.clearInput()
        type("1÷2")
        viewModel.addFoodToEntry()
        assertEquals("750×0,5", calorieEditor.input.text)

        // A whole item adds its kcal alone
        viewModel.openFoods()
        viewModel.pickFood(repository.foods.value.single())
        type("1")
        viewModel.addFoodToEntry()
        assertEquals("750×0,5+750", calorieEditor.input.text)
    }

    @Test
    fun aNewFoodFromThePickerIsSavedAndPicked() = runTest {
        watch(viewModel.pickerState, dispatcher)
        viewModel.addCalories()
        viewModel.openFoods()
        viewModel.searchFoods("Kiwi")
        assertTrue(viewModel.pickerState.value!!.sections.isEmpty())

        viewModel.newFood()
        assertEquals("Kiwi", viewModel.pickerState.value?.form?.form?.name)
        type("56")
        viewModel.saveNewFood()

        val step = viewModel.pickerState.value?.step as FoodPicker.Amount
        assertEquals("Kiwi", step.food.name)
        assertEquals(listOf("Kiwi"), repository.foods.value.map { it.name })
    }

    @Test
    fun backLeavesThePickerAStepAtATime() = runTest {
        repository.saveFood(Food(name = "Kiwi", unit = FoodUnit.PER_100_G, kcal = 56))
        watch(viewModel.pickerState, dispatcher)
        viewModel.addCalories()
        viewModel.openFoods()
        viewModel.searchFoods("ki")
        viewModel.pickFood(repository.foods.value.single())

        viewModel.backFromFoods()
        assertEquals(FoodPicker.Choosing("ki"), viewModel.pickerState.value?.step)
        viewModel.backFromFoods()
        assertNull(viewModel.pickerState.value)
        assertEquals("", calorieEditor.input.text)
    }
}
