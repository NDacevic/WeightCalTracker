package dev.nebojsadacevic.weightcaltracker.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Collator
import java.time.LocalDateTime
import java.util.Locale

// Saved foods (PLAN 3.2, saved foods redesign): foods with their calories per unit, picked in
// the calorie editor so that a portion needs no lookup.

/** What a food's calories are given per. */
enum class FoodUnit {
    /** Per 100 g; the amount is typed in grams. */
    PER_100_G,

    /** Per cl, for drinks; the amount is typed in cl. */
    PER_CL,

    /** Per item, for things counted whole; the amount is a number of items. */
    PER_ITEM,
}

/** The most a food may have per unit. */
const val MAX_FOOD_KCAL = 9_999

/** The longest name a food or a category can have, in characters. */
const val MAX_FOOD_NAME_LENGTH = 100

/**
 * A saved food.
 *
 * @param category null when it has none. Categories are the user's own: one exists while a
 *   food is in it.
 * @param itemName what one item is, such as "dough", for [FoodUnit.PER_ITEM]; null otherwise
 *   or when not given.
 * @param lastUsed when it was last picked in the calorie editor; null if never.
 */
data class Food(
    val id: Long = 0,
    val name: String,
    val category: String? = null,
    val unit: FoodUnit,
    val kcal: Int,
    val itemName: String? = null,
    val lastUsed: LocalDateTime? = null,
)

/** Names in Swedish order, so that å, ä and ö come last, with capitals counting the same. */
private val collator: Collator = Collator.getInstance(Locale.forLanguageTag("sv")).apply {
    strength = Collator.SECONDARY
}

/** The same name, ignoring capitals and spaces around it. */
fun sameName(a: String, b: String): Boolean = a.trim().equals(b.trim(), ignoreCase = true)

/** The categories in use, each once, in alphabetical order. */
fun categoriesInUse(foods: List<Food>): List<String> =
    foods.mapNotNull { it.category }
        .distinctBy { it.lowercase() }
        .sortedWith(collator)

/** The foods of one category; [category] is null for those without one. */
data class FoodSection(val category: String?, val foods: List<Food>)

/**
 * The foods whose name contains [query], ignoring capitals, by category: categories in
 * alphabetical order, those without one last, and the foods in each in alphabetical order.
 * Categories without a match are left out.
 */
fun foodSections(foods: List<Food>, query: String = ""): List<FoodSection> {
    val matching = foods.filter { it.name.contains(query.trim(), ignoreCase = true) }
    val byName = compareBy(collator) { food: Food -> food.name }
    val named = categoriesInUse(matching).map { category ->
        FoodSection(category, matching.filter { it.category != null && sameName(it.category, category) }.sortedWith(byName))
    }
    val without = matching.filter { it.category == null }.sortedWith(byName)
    return if (without.isEmpty()) named else named + FoodSection(null, without)
}

/** The foods picked most recently, newest first, at most [count]. */
fun recentFoods(foods: List<Food>, count: Int = 5): List<Food> =
    foods.filter { it.lastUsed != null }.sortedByDescending { it.lastUsed }.take(count)

/**
 * What [amount] of [food] is multiplied by in the calorie calculation: grams ÷ 100 per 100 g,
 * the amount itself per cl and per item. Without trailing zeros, so 150 g gives 1.5.
 */
fun foodFactor(food: Food, amount: BigDecimal): BigDecimal {
    val factor = if (food.unit == FoodUnit.PER_100_G) amount.movePointLeft(2) else amount
    return factor.stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }
}

/** The calories in [amount] of [food], rounded to whole kcal. */
fun foodKcal(food: Food, amount: BigDecimal): Int =
    (BigDecimal(food.kcal) * foodFactor(food, amount)).setScale(0, RoundingMode.HALF_UP).toInt()

/**
 * [term] added to the calculation [text]: after a + when there is something to add it to, or
 * straight after an operator or an opening parenthesis already typed.
 */
fun appendTerm(text: String, term: String): String = when {
    text.isBlank() -> term
    text.last() in Expression.OPERATORS || text.last() == '(' -> text + term
    else -> "$text+$term"
}

/** Why a food's name cannot be saved. */
sealed interface FoodNameProblem {
    data object Required : FoodNameProblem

    data object TooLong : FoodNameProblem

    /** Another food already has the name, as [name]. */
    data class Taken(val name: String) : FoodNameProblem
}

/** The food form's values as checked. */
sealed interface FoodCheck {
    data class Valid(val food: Food) : FoodCheck

    /** What is wrong with each field; null fields are fine. */
    data class Invalid(val nameProblem: FoodNameProblem?, val kcalProblem: FieldProblem?) : FoodCheck
}

/**
 * Checks the food form against [foods], the ones already saved. [original] is the food being
 * edited, whose id and last use are kept; null for a new one. A [category] that differs from
 * one in use only in capitals becomes that one, and a blank one none.
 */
fun checkFood(
    original: Food?,
    name: String,
    category: String?,
    unit: FoodUnit,
    itemName: String,
    kcalText: String,
    foods: List<Food>,
): FoodCheck {
    val trimmed = name.trim()
    val nameProblem = when {
        trimmed.isEmpty() -> FoodNameProblem.Required
        trimmed.length > MAX_FOOD_NAME_LENGTH -> FoodNameProblem.TooLong
        else -> foods.firstOrNull { it.id != original?.id && sameName(it.name, trimmed) }?.let { FoodNameProblem.Taken(it.name) }
    }
    val kcal = NumberField.FOOD_KCAL.parse(kcalText)
    val kcalProblem = when (kcal) {
        FieldValue.Empty -> FieldProblem.Required
        is FieldValue.Invalid -> kcal.problem
        is FieldValue.Valid -> null
    }
    if (nameProblem != null || kcal !is FieldValue.Valid) return FoodCheck.Invalid(nameProblem, kcalProblem)
    val typedCategory = category?.trim()?.take(MAX_FOOD_NAME_LENGTH)?.takeIf { it.isNotEmpty() }
    return FoodCheck.Valid(
        Food(
            id = original?.id ?: 0,
            name = trimmed,
            category = typedCategory?.let { typed -> categoriesInUse(foods).firstOrNull { sameName(it, typed) } ?: typed },
            unit = unit,
            kcal = kcal.steps,
            itemName = itemName.trim().take(MAX_FOOD_NAME_LENGTH).takeIf { unit == FoodUnit.PER_ITEM && it.isNotEmpty() },
            lastUsed = original?.lastUsed,
        ),
    )
}

/**
 * The foods of [incoming] that [existing] does not have, ready to be added. A food counts as
 * present if one has the same name, whatever its values, so that names stay unique.
 */
fun missingFoods(existing: List<Food>, incoming: List<Food>): List<Food> {
    val names = existing.map { it.name.trim().lowercase() }.toMutableSet()
    return incoming.filter { names.add(it.name.trim().lowercase()) }.map { it.copy(id = 0) }
}
