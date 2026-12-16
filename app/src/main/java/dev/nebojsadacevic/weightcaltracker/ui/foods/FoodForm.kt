package dev.nebojsadacevic.weightcaltracker.ui.foods

import dev.nebojsadacevic.weightcaltracker.domain.Expression
import dev.nebojsadacevic.weightcaltracker.domain.ExpressionInput
import dev.nebojsadacevic.weightcaltracker.domain.Food
import dev.nebojsadacevic.weightcaltracker.domain.FoodCheck
import dev.nebojsadacevic.weightcaltracker.domain.FoodUnit
import dev.nebojsadacevic.weightcaltracker.domain.MAX_FOOD_NAME_LENGTH
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.domain.checkFood
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.math.RoundingMode

/**
 * What is typed into the food form.
 *
 * @param original the food being edited; null when adding one.
 * @param category the category in use that is chosen; null for none.
 * @param newCategory the new category being typed; null unless "+ New category" is chosen.
 * @param submitted Save was tapped, so what is wrong is shown.
 */
data class FoodForm(
    val original: Food? = null,
    val name: String = "",
    val category: String? = null,
    val newCategory: String? = null,
    val unit: FoodUnit = FoodUnit.PER_100_G,
    val itemName: String = "",
    val kcal: ExpressionInput = ExpressionInput(),
    val submitted: Boolean = false,
) {
    /** The form's values checked against [foods], the saved ones. */
    fun check(foods: List<Food>): FoodCheck =
        checkFood(original, name, newCategory ?: category, unit, itemName, kcal.text, foods)

    companion object {
        /** A food being edited, its kcal selected so that typing replaces it. */
        fun edit(food: Food) = FoodForm(
            original = food,
            name = food.name,
            category = food.category,
            unit = food.unit,
            itemName = food.itemName.orEmpty(),
            kcal = ExpressionInput(food.kcal.toString(), selected = true),
        )
    }
}

/**
 * The open food form, if any, and the changes made to it. Held by each screen that shows
 * the form: the Foods tab and the calorie editor's picker.
 */
class FoodFormEditor {
    private val mutable = MutableStateFlow<FoodForm?>(null)

    val form: StateFlow<FoodForm?> = mutable.asStateFlow()

    fun open(form: FoodForm) {
        mutable.value = form
    }

    fun close() {
        mutable.value = null
    }

    fun setName(name: String) = change { it.copy(name = name.take(MAX_FOOD_NAME_LENGTH)) }

    /** Chooses a category in use, or none with null. */
    fun setCategory(category: String?) = change { it.copy(category = category, newCategory = null) }

    /** Starts typing a new category. */
    fun startNewCategory() = change { it.copy(newCategory = it.newCategory ?: "") }

    fun setNewCategory(name: String) = change { it.copy(newCategory = name.take(MAX_FOOD_NAME_LENGTH)) }

    fun setUnit(unit: FoodUnit) = change { it.copy(unit = unit) }

    fun setItemName(name: String) = change { it.copy(itemName = name.take(MAX_FOOD_NAME_LENGTH)) }

    fun type(key: Char) = changeKcal { it.type(key) }

    fun backspace() = changeKcal { it.backspace() }

    fun clearKcal() = changeKcal { ExpressionInput() }

    /** The = key: a finished calculation becomes its result. */
    fun evaluate() = changeKcal { input ->
        if (!Expression.isCalculation(input.text)) return@changeKcal input
        val value = Expression.evaluate(input.text) ?: return@changeKcal input
        ExpressionInput(Formats.decimal(value.setScale(NumberField.FOOD_KCAL.decimals, RoundingMode.HALF_UP)))
    }

    /** Marks Save as tapped, so that what is wrong shows, and returns the form. */
    fun submit(): FoodForm? {
        mutable.update { it?.copy(submitted = true) }
        return mutable.value
    }

    private fun change(edit: (FoodForm) -> FoodForm) = mutable.update { it?.let(edit) }

    private fun changeKcal(edit: (ExpressionInput) -> ExpressionInput) = change { it.copy(kcal = edit(it.kcal)) }
}
