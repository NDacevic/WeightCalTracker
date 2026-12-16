package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.Food
import dev.nebojsadacevic.weightcaltracker.domain.FoodCheck
import dev.nebojsadacevic.weightcaltracker.domain.FoodNameProblem
import dev.nebojsadacevic.weightcaltracker.domain.FoodUnit
import dev.nebojsadacevic.weightcaltracker.ui.foods.FoodsViewModel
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

@OptIn(ExperimentalCoroutinesApi::class)
class FoodsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val repository = FakeRepository()
    private val messages = AppMessages(CoroutineScope(dispatcher))
    private lateinit var viewModel: FoodsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        viewModel = FoodsViewModel(repository, messages, dispatcher)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val state get() = viewModel.state.value!!

    private fun typeKcal(text: String) = text.forEach(viewModel.formEditor::type)

    @Test
    fun aNewFoodIsSavedWithItsCategoryAndUnit() = runTest {
        watch(viewModel.state, dispatcher)
        assertEquals(0, state.count)

        viewModel.add()
        viewModel.formEditor.setName("Pizza dough")
        viewModel.formEditor.startNewCategory()
        viewModel.formEditor.setNewCategory("Bakning")
        viewModel.formEditor.setUnit(FoodUnit.PER_ITEM)
        viewModel.formEditor.setItemName("dough")
        typeKcal("1500÷2")
        viewModel.save()

        assertEquals(Food(1, "Pizza dough", "Bakning", FoodUnit.PER_ITEM, 750, "dough"), repository.foods.value.single())
        assertNull(state.form)
        assertEquals(listOf("Bakning"), state.sections.map { it.category })
    }

    @Test
    fun whatIsWrongShowsOnlyAfterSave() = runTest {
        repository.saveFood(Food(name = "Kiwi", unit = FoodUnit.PER_100_G, kcal = 56))
        watch(viewModel.state, dispatcher)
        viewModel.add("kiwi")
        assertEquals("kiwi", state.form?.form?.name)
        assertTrue(state.form?.form?.submitted == false)

        viewModel.save()

        val check = state.form?.check as FoodCheck.Invalid
        assertEquals(FoodNameProblem.Taken("Kiwi"), check.nameProblem)
        assertTrue(state.form!!.form.submitted)
        assertEquals(1, repository.foods.value.size)
    }

    @Test
    fun anEditedFoodKeepsItsIdAndAnExistingCategoryIsMatched() = runTest {
        repository.saveFood(Food(name = "Chicken", category = "Kött", unit = FoodUnit.PER_100_G, kcal = 239))
        repository.saveFood(Food(name = "Kiwi", unit = FoodUnit.PER_100_G, kcal = 56))
        watch(viewModel.state, dispatcher)
        val kiwi = repository.foods.value.last()

        viewModel.edit(kiwi)
        // The kcal are selected, so typing replaces them
        typeKcal("61")
        viewModel.formEditor.startNewCategory()
        viewModel.formEditor.setNewCategory("kött")
        viewModel.save()

        assertEquals(Food(kiwi.id, "Kiwi", "Kött", FoodUnit.PER_100_G, 61), repository.foods.value.single { it.id == kiwi.id })
        assertEquals(listOf("Kött"), state.sections.map { it.category })
    }

    @Test
    fun searchingFiltersTheFoods() = runTest {
        repository.saveFood(Food(name = "Cooked rice", unit = FoodUnit.PER_100_G, kcal = 121))
        repository.saveFood(Food(name = "Kiwi", category = "Frukt", unit = FoodUnit.PER_100_G, kcal = 56))
        watch(viewModel.state, dispatcher)

        viewModel.search("RICE")

        assertEquals(listOf("Cooked rice"), state.sections.flatMap { it.foods }.map { it.name })
        assertEquals(2, state.count)
    }

    @Test
    fun aDeletedFoodCanBeBroughtBack() = runTest {
        repository.saveFood(Food(name = "Kiwi", unit = FoodUnit.PER_100_G, kcal = 56))
        watch(viewModel.state, dispatcher)
        val message = async { messages.messages.first() }

        viewModel.edit(repository.foods.value.single())
        viewModel.delete()

        assertTrue(repository.foods.value.isEmpty())
        assertNull(state.form)
        messages.undo(message.await())
        assertEquals(listOf("Kiwi"), repository.foods.value.map { it.name })
    }
}
