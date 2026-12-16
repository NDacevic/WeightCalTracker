package dev.nebojsadacevic.weightcaltracker.ui.foods

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.domain.Food
import dev.nebojsadacevic.weightcaltracker.domain.FoodCheck
import dev.nebojsadacevic.weightcaltracker.domain.FoodSection
import dev.nebojsadacevic.weightcaltracker.domain.categoriesInUse
import dev.nebojsadacevic.weightcaltracker.domain.foodSections
import dev.nebojsadacevic.weightcaltracker.ui.AppMessage
import dev.nebojsadacevic.weightcaltracker.ui.AppMessages
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The food form as shown: what is typed, the categories to choose from, and the check of it. */
data class FoodFormUiState(val form: FoodForm, val categories: List<String>, val check: FoodCheck)

/** [form] with what [foods], the saved ones, give it. */
fun foodFormState(form: FoodForm, foods: List<Food>) = FoodFormUiState(form, categoriesInUse(foods), form.check(foods))

/** Everything the Foods tab shows. */
data class FoodsUiState(
    /** How many foods are saved. */
    val count: Int,
    val query: String,
    /** The foods matching [query], by category. */
    val sections: List<FoodSection>,
    /** The open food form; null when none is open. */
    val form: FoodFormUiState? = null,
)

/** The saved foods on their tab (saved foods redesign): searching, adding, editing and deleting them. */
class FoodsViewModel(
    private val repository: LogRepository,
    private val messages: AppMessages,
    computation: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    /** The food form, opened from the tab. */
    val formEditor = FoodFormEditor()

    private val query = MutableStateFlow("")

    /** Null until the foods have been read. */
    val state: StateFlow<FoodsUiState?> = combine(repository.foods, query, formEditor.form) { foods, query, form ->
        FoodsUiState(
            count = foods.size,
            query = query,
            sections = foodSections(foods, query),
            form = form?.let { foodFormState(it, foods) },
        )
    }.flowOn(computation).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun search(text: String) {
        query.value = text
    }

    /** Opens the form for a new food, named [name] when the search found nothing by that name. */
    fun add(name: String = "") = formEditor.open(FoodForm(name = name.trim()))

    fun edit(food: Food) = formEditor.open(FoodForm.edit(food))

    fun closeForm() = formEditor.close()

    /** Saves the form's food and closes the form, or shows what is wrong. */
    fun save() {
        formEditor.submit() ?: return
        // The check does not depend on the form being submitted, so the current one stands.
        val check = state.value?.form?.check as? FoodCheck.Valid ?: return
        viewModelScope.launch {
            messages.attempt(uiText(R.string.change_not_saved)) {
                repository.saveFood(check.food)
                formEditor.close()
            }
        }
    }

    /** Deletes the food being edited; the message offers to undo it. */
    fun delete() {
        val food = formEditor.form.value?.original ?: return
        formEditor.close()
        viewModelScope.launch {
            messages.attempt(uiText(R.string.change_not_saved)) {
                val undo = repository.deleteFood(food.id)
                messages.send(AppMessage(uiText(R.string.food_deleted, food.name), undo))
            }
        }
    }
}
