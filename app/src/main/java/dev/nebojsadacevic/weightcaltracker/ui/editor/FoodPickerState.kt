package dev.nebojsadacevic.weightcaltracker.ui.editor

import dev.nebojsadacevic.weightcaltracker.domain.ExpressionInput
import dev.nebojsadacevic.weightcaltracker.domain.FieldValue
import dev.nebojsadacevic.weightcaltracker.domain.Food
import dev.nebojsadacevic.weightcaltracker.domain.FoodSection
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.domain.foodKcal
import dev.nebojsadacevic.weightcaltracker.domain.foodSections
import dev.nebojsadacevic.weightcaltracker.domain.recentFoods
import dev.nebojsadacevic.weightcaltracker.ui.foods.FoodForm
import dev.nebojsadacevic.weightcaltracker.ui.foods.FoodFormUiState
import dev.nebojsadacevic.weightcaltracker.ui.foods.foodFormState
import java.math.BigDecimal

/** Where the food picker over the calorie editor is (saved foods redesign). */
sealed interface FoodPicker {
    /** What was searched for, kept while going on to the amount and back. */
    val query: String

    /** Choosing a food from the list. */
    data class Choosing(override val query: String = "") : FoodPicker

    /** Typing how much of [food]. */
    data class Amount(val food: Food, val amount: ExpressionInput = ExpressionInput(), override val query: String) : FoodPicker

    /** Adding a new food, in the food form. */
    data class NewFood(override val query: String) : FoodPicker
}

/** What the food picker shows. */
data class FoodPickerUiState(
    val step: FoodPicker,
    /** How many foods are saved. */
    val count: Int,
    /** The foods picked last, newest first; empty while searching. */
    val recent: List<Food>,
    /** The foods matching the search, by category. */
    val sections: List<FoodSection>,
    /** The new food's form, while one is added. */
    val form: FoodFormUiState? = null,
    /** In the amount step: the kcal of the amount typed; null until it is above 0. */
    val amountKcal: Int? = null,
)

fun foodPickerState(step: FoodPicker, foods: List<Food>, form: FoodForm?): FoodPickerUiState = FoodPickerUiState(
    step = step,
    count = foods.size,
    recent = if (step.query.isBlank()) recentFoods(foods) else emptyList(),
    sections = foodSections(foods, step.query),
    form = form?.takeIf { step is FoodPicker.NewFood }?.let { foodFormState(it, foods) },
    amountKcal = (step as? FoodPicker.Amount)?.let { amount -> foodAmount(amount.amount.text)?.let { foodKcal(amount.food, it) } },
)

/** The amount typed, as a number above 0; null otherwise. */
fun foodAmount(text: String): BigDecimal? =
    (NumberField.FOOD_AMOUNT.parse(text) as? FieldValue.Valid)?.steps
        ?.takeIf { it > 0 }
        ?.let { BigDecimal(it).movePointLeft(NumberField.FOOD_AMOUNT.decimals) }
