package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDateTime

class FoodTest {
    private val chicken = Food(1, "Grilled chicken", "Kött", FoodUnit.PER_100_G, 239)
    private val rice = Food(2, "Cooked rice", null, FoodUnit.PER_100_G, 121)
    private val whiskey = Food(3, "Whiskey", "Alkohol", FoodUnit.PER_CL, 25)
    private val dough = Food(4, "Pizza dough", null, FoodUnit.PER_ITEM, 750, itemName = "dough")
    private val kale = Food(5, "Kål", "Ägg & grönt", FoodUnit.PER_100_G, 50)
    private val apple = Food(6, "Äpple", "ägg & grönt", FoodUnit.PER_100_G, 56)

    @Test
    fun categoriesAreSortedTheSwedishWayAndCountedOnce() {
        // Ä after Z, and capitals counting the same
        assertEquals(listOf("Alkohol", "Kött", "Ägg & grönt"), categoriesInUse(listOf(kale, chicken, whiskey, apple, rice)))
    }

    @Test
    fun foodsAreListedByCategoryWithThoseWithoutOneLast() {
        val sections = foodSections(listOf(rice, dough, chicken, whiskey))
        assertEquals(listOf("Alkohol", "Kött", null), sections.map { it.category })
        assertEquals(listOf("Cooked rice", "Pizza dough"), sections.last().foods.map { it.name })
    }

    @Test
    fun searchingKeepsOnlyMatchingFoodsAndTheirCategories() {
        val sections = foodSections(listOf(rice, dough, chicken, whiskey), "RICE")
        assertEquals(listOf(null), sections.map { it.category })
        assertEquals(listOf("Cooked rice"), sections.single().foods.map { it.name })
        assertTrue(foodSections(listOf(rice), "kiwi").isEmpty())
    }

    @Test
    fun recentFoodsAreTheLastPickedNewestFirst() {
        val day = LocalDateTime.parse("2026-12-16T12:00")
        val foods = listOf(
            rice.copy(lastUsed = day),
            chicken.copy(lastUsed = day.plusHours(1)),
            whiskey,
        )
        assertEquals(listOf("Grilled chicken", "Cooked rice"), recentFoods(foods).map { it.name })
        assertEquals(1, recentFoods(foods, count = 1).size)
    }

    @Test
    fun aPortionIsWrittenAsTheFoodsKcalTimesAFactor() {
        assertEquals(BigDecimal("1.5"), foodFactor(chicken, BigDecimal("150")))
        assertEquals(359, foodKcal(chicken, BigDecimal("150")))
        assertEquals(BigDecimal("2"), foodFactor(rice, BigDecimal("200.00")))
        assertEquals(BigDecimal("4"), foodFactor(whiskey, BigDecimal("4")))
        assertEquals(BigDecimal("0.5"), foodFactor(dough, BigDecimal("0.50")))
        assertEquals(375, foodKcal(dough, BigDecimal("0.5")))
    }

    @Test
    fun aTermIsAddedToTheCalculationWithAPlusWhenNeeded() {
        assertEquals("239×1,5", appendTerm("", "239×1,5"))
        assertEquals("239×1,5+121×2", appendTerm("239×1,5", "121×2"))
        assertEquals("500+121×2", appendTerm("500+", "121×2"))
        assertEquals("(121×2", appendTerm("(", "121×2"))
    }

    @Test
    fun theFormNeedsANameNotInUseAndKcalInRange() {
        val foods = listOf(chicken, rice)
        val missing = checkFood(null, " ", null, FoodUnit.PER_100_G, "", "", foods) as FoodCheck.Invalid
        assertEquals(FoodNameProblem.Required, missing.nameProblem)
        assertEquals(FieldProblem.Required, missing.kcalProblem)

        val taken = checkFood(null, "cooked RICE", null, FoodUnit.PER_100_G, "", "100", foods) as FoodCheck.Invalid
        assertEquals(FoodNameProblem.Taken("Cooked rice"), taken.nameProblem)

        val tooMuch = checkFood(null, "Oil", null, FoodUnit.PER_100_G, "", "10000", foods) as FoodCheck.Invalid
        assertTrue(tooMuch.kcalProblem is FieldProblem.OutOfRange)

        // Editing a food keeps its own name
        assertTrue(checkFood(rice, "Cooked rice", null, FoodUnit.PER_100_G, "", "130", foods) is FoodCheck.Valid)
    }

    @Test
    fun theFormTakesACalculationAndMatchesTheCategoryInUse() {
        val used = LocalDateTime.parse("2026-12-16T12:00")
        val valid = checkFood(dough.copy(lastUsed = used), " Pizza dough ", "kött", FoodUnit.PER_ITEM, " dough ", "1500÷2", listOf(chicken, dough)) as FoodCheck.Valid
        assertEquals(Food(4, "Pizza dough", "Kött", FoodUnit.PER_ITEM, 750, "dough", used), valid.food)

        // A new category, or none; the item name only for items
        val other = checkFood(null, "Kiwi", "  Frukt ", FoodUnit.PER_100_G, "piece", "56", listOf(chicken)) as FoodCheck.Valid
        assertEquals("Frukt", other.food.category)
        assertEquals(null, other.food.itemName)
        assertEquals(null, (checkFood(null, "Kiwi", " ", FoodUnit.PER_100_G, "", "56", emptyList()) as FoodCheck.Valid).food.category)
    }

    @Test
    fun mergingAddsOnlyFoodsWithNewNames() {
        val incoming = listOf(rice.copy(id = 9, kcal = 130), Food(10, "Kiwi", "Frukt", FoodUnit.PER_100_G, 56), Food(11, "KIWI", null, FoodUnit.PER_100_G, 60))
        assertEquals(listOf(Food(0, "Kiwi", "Frukt", FoodUnit.PER_100_G, 56)), missingFoods(listOf(rice), incoming))
    }

    @Test
    fun aFoodIsValidWithinTheFormsLimits() {
        assertTrue(dough.isValid())
        assertFalse(chicken.copy(name = " ").isValid())
        assertFalse(chicken.copy(kcal = 10_000).isValid())
        // An item name only belongs to foods counted in items
        assertFalse(chicken.copy(itemName = "slice").isValid())
    }
}
