package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class BurnTest {
    // A Sunday: the week of 7 Dec is still running, so the last finished week began 30 Nov.
    private val today = LocalDate.parse("2026-12-13")
    private val monday = LocalDate.parse("2026-11-30")

    private fun day(date: LocalDate, grams: Int? = null, kcal: Int? = null) = DaySummary(
        date,
        listOfNotNull(grams?.let { WeighIn(date.toEpochDay(), date.atTime(7, 0), it) }),
        listOfNotNull(kcal?.let { CalorieEntry(date.toEpochDay(), date, it, it.toString()) }),
    )

    /** Every day of the week starting [start] at [grams] and [kcal]. */
    private fun week(start: LocalDate, grams: Int?, kcal: Int?) = (0L..6L).map { day(start.plusDays(it), grams, kcal) }

    private fun estimate(days: List<DaySummary>, weeks: Int = DEFAULT_BURN_WEEKS) =
        (estimatedBurn(days, today, weeks) as Burn.Estimated).estimate

    @Test
    fun aWeekBurnsWhatWasEatenPlusWhatWasLost() {
        // Eating 2000 a day and losing 0,5 kg a week burns 2000 + 0,5 × 7716 ÷ 7 = 2551.
        val days = week(monday.minusWeeks(2), 90_000, 2000) +
            week(monday.minusWeeks(1), 89_500, 2000) +
            week(monday, 89_000, 2000)
        val burn = estimate(days)
        assertEquals(2550, burn.kcal)
        assertEquals(2, burn.weeks)
        assertEquals(monday.minusWeeks(1), burn.from)
        assertEquals(monday.plusDays(6), burn.to)
    }

    @Test
    fun gainingMeansBurningLessThanWasEaten() {
        val days = week(monday.minusWeeks(2), 80_000, 3000) +
            week(monday.minusWeeks(1), 80_500, 3000) +
            week(monday, 81_000, 3000)
        assertEquals(2450, estimate(days).kcal)
    }

    @Test
    fun theEstimateIsThePlainAverageOfTheWeeks() {
        // Steady weight: the burn is what was eaten, 2000 one week and 3000 the next.
        val days = week(monday.minusWeeks(2), 80_000, 2500) +
            week(monday.minusWeeks(1), 80_000, 2000) +
            week(monday, 80_000, 3000)
        assertEquals(2500, estimate(days).kcal)
    }

    @Test
    fun theUnfinishedWeekDoesNotCount() {
        val days = week(monday.minusWeeks(2), 80_000, 2000) +
            week(monday.minusWeeks(1), 80_000, 2000) +
            week(monday, 80_000, 2000) +
            week(monday.plusWeeks(1), 70_000, 500)
        assertEquals(2000, estimate(days).kcal)
    }

    @Test
    fun thinWeeksAreSkippedNotFilledIn() {
        // Three days of calories is too few, so the week of 23 Nov is left out, and so is
        // the week after it, which has nothing to be compared with.
        val thin = week(monday.minusWeeks(1), 80_000, null).mapIndexed { i, d ->
            if (i < 3) day(d.date, 80_000, 9000) else d
        }
        val days = week(monday.minusWeeks(3), 80_000, 2000) +
            week(monday.minusWeeks(2), 80_000, 2000) +
            thin +
            week(monday, 80_000, 2000)
        assertEquals(Burn.NeedsWeeks(1), estimatedBurn(days, today))
        // One weigh-in is too few as well.
        val oneWeighIn = week(monday.minusWeeks(2), null, 2000).mapIndexed { i, d -> if (i == 0) day(d.date, 80_000, 2000) else d }
        val days2 = week(monday.minusWeeks(3), 80_000, 2000) + oneWeighIn +
            week(monday.minusWeeks(1), 80_000, 2000) + week(monday, 80_000, 2000)
        // Counted: 9 Nov (against 2 Nov) and 30 Nov; 16 Nov has one weigh-in, so 23 Nov has nothing to compare with.
        assertEquals(2, estimate(days2 + week(monday.minusWeeks(4), 80_000, 2000)).weeks)
    }

    @Test
    fun countsOnlyTheDaysThatHaveValues() {
        // Four days at 2000 and three unlogged: the average is 2000, not lower.
        val sparse = (0L..3L).map { day(monday.plusDays(it), 80_000, 2000) }
        val days = week(monday.minusWeeks(2), 80_000, 2000) + week(monday.minusWeeks(1), 80_000, 2000) + sparse
        assertEquals(2000, estimate(days).kcal)
    }

    @Test
    fun guessedDaysAreLeftOut() {
        // Two guessed days at 9000 in the last week do not raise the burn; five counted days are enough.
        val guessed = week(monday, 80_000, 2000).mapIndexed { i, d ->
            if (i < 2) d.copy(calories = listOf(CalorieEntry(0, d.date, 9000, "9000", guess = true))) else d
        }
        val days = week(monday.minusWeeks(2), 80_000, 2000) + week(monday.minusWeeks(1), 80_000, 2000) + guessed
        assertEquals(2000, estimate(days).kcal)
        assertEquals(2, estimate(days).weeks)
        // With four guessed days, only three are counted, so the week is too thin and one more is needed.
        val thin = week(monday, 80_000, 2000).mapIndexed { i, d ->
            if (i < 4) d.copy(calories = listOf(CalorieEntry(0, d.date, 2000, "2000", guess = true))) else d
        }
        val withThin = week(monday.minusWeeks(2), 80_000, 2000) + week(monday.minusWeeks(1), 80_000, 2000) + thin
        assertEquals(Burn.NeedsWeeks(1), estimatedBurn(withThin, today))
    }

    @Test
    fun weeksOlderThanTheWindowDropOut() {
        val old = week(monday.minusWeeks(4), 80_000, 5000) + week(monday.minusWeeks(3), 80_000, 5000)
        val recent = week(monday.minusWeeks(2), 80_000, 2000) + week(monday.minusWeeks(1), 80_000, 2000) +
            week(monday, 80_000, 2000)
        // Four weeks reach back to 9 Nov, which ate 5000 against a steady weight.
        assertEquals(4, estimate(old + recent, weeks = 4).weeks)
        assertEquals(2750, estimate(old + recent, weeks = 4).kcal)
        // Two weeks leave it out.
        assertEquals(2000, estimate(old + recent, weeks = 2).kcal)
    }

    @Test
    fun needsTwoWeeksBeforeItShows() {
        assertEquals(Burn.NeedsWeeks(2), estimatedBurn(emptyList(), today))
        val days = week(monday.minusWeeks(1), 80_000, 2000) + week(monday, 80_000, 2000)
        assertEquals(Burn.NeedsWeeks(1), estimatedBurn(days, today))
    }

    @Test
    fun theIntakeForAGoal() {
        val start = LocalDate.parse("2026-12-01")
        // 0,5 kg a week is 551 kcal a day: the spreadsheet's 2350 burn gives 1800.
        assertEquals(1800, goalIntake(2350, Goal(type = GoalType.LOSE, startDate = start, targetGrams = 85_000, weeklyRateGrams = 500)))
        assertEquals(2900, goalIntake(2350, Goal(type = GoalType.GAIN, startDate = start, targetGrams = 95_000, weeklyRateGrams = 500)))
        assertEquals(2350, goalIntake(2350, Goal(type = GoalType.MAINTAIN, startDate = start, targetGrams = 90_000)))
    }

    @Test
    fun theTargetInUse() {
        val burn = Burn.Estimated(BurnEstimate(2350, 4, monday, monday.plusDays(6)))
        val lose = Goal(type = GoalType.LOSE, startDate = monday, targetGrams = 85_000, weeklyRateGrams = 500)
        // Auto-adjust off: the target set by hand, even with an estimate.
        assertEquals(2500, calorieTarget(2500, autoAdjust = false, burn = burn, goal = lose))
        // On: the intake for the goal, or the burn without one.
        assertEquals(1800, calorieTarget(2500, autoAdjust = true, burn = burn, goal = lose))
        assertEquals(2350, calorieTarget(null, autoAdjust = true, burn = burn, goal = null))
        // On, but no estimate yet: still the target set by hand.
        assertEquals(2500, calorieTarget(2500, autoAdjust = true, burn = Burn.NeedsWeeks(1), goal = lose))
    }

    @Test
    fun anAutomaticTargetStaysInItsRange() {
        val low = Burn.Estimated(BurnEstimate(500, 4, monday, monday.plusDays(6)))
        val fast = Goal(type = GoalType.LOSE, startDate = monday, targetGrams = 80_000, weeklyRateGrams = 1_000)
        assertEquals(CALORIE_TARGET_RANGE.first, calorieTarget(null, autoAdjust = true, burn = low, goal = fast))

        val high = Burn.Estimated(BurnEstimate(25_000, 4, monday, monday.plusDays(6)))
        assertEquals(CALORIE_TARGET_RANGE.last, calorieTarget(null, autoAdjust = true, burn = high, goal = null))
    }
}
