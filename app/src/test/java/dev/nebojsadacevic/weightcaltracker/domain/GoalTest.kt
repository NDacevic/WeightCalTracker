package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalTest {
    private val start = LocalDate.parse("2026-11-01")
    private val settings = TrendSettings(smoothing = 1, prediction = 14)

    /** One weigh-in a day from [start]; [gramsPerDay] is added each day. Returned newest first. */
    private fun daily(startGrams: Int, gramsPerDay: Int, count: Int): List<DaySummary> =
        (0 until count).map { i ->
            val date = start.plusDays(i.toLong())
            DaySummary(date, listOf(WeighIn(i + 1L, date.atTime(7, 0), startGrams + gramsPerDay * i)), emptyList())
        }.reversed()

    private fun lose(target: Int = 80_000, rate: Int = 500) =
        Goal(type = GoalType.LOSE, startDate = start, targetGrams = target, weeklyRateGrams = rate)

    private fun directional(goal: Goal, days: List<DaySummary>, today: LocalDate): DirectionalProgress =
        (goalProgress(goal, days, today, settings) as GoalProgress.Directional).progress

    @Test
    fun noWeighInsGivesNoProgress() {
        assertNull(goalProgress(lose(), emptyList(), start, settings))
    }

    @Test
    fun losingAtThePlannedRateIsOnTrack() {
        // 90.0 kg falling 500 g a week: -71.43 g a day. Use 2 weeks of -1000 g.
        val days = listOf(14, 7, 0).map { d ->
            DaySummary(start.plusDays(d.toLong()), listOf(WeighIn(d + 1L, start.plusDays(d.toLong()).atTime(7, 0), 90_000 - d * 500 / 7)), emptyList())
        }
        val p = directional(lose(), days, start.plusDays(14))
        assertEquals(90_000, p.startGrams)
        assertEquals(89_000, p.trendGrams)
        assertEquals(89_000, p.plannedGrams)
        assertEquals(1_000, p.doneGrams)
        assertEquals(9_000, p.remainingGrams)
        assertEquals(RateStatus.ON_TRACK, p.status)
        assertEquals(500.0, p.actualGramsPerWeek!!, 0.5)
    }

    @Test
    fun losingFasterThanPlanned() {
        // 100 g a day = 700 g a week against 500 planned
        val p = directional(lose(), daily(90_000, -100, 15), start.plusDays(14))
        assertEquals(RateStatus.FASTER, p.status)
        assertEquals(88_600, p.trendGrams)
        assertEquals(1_400, p.doneGrams)
        assertEquals(89_000, p.plannedGrams)
    }

    @Test
    fun losingSlowerThanPlanned() {
        // 20 g a day = 140 g a week
        val p = directional(lose(), daily(90_000, -20, 15), start.plusDays(14))
        assertEquals(RateStatus.SLOWER, p.status)
    }

    @Test
    fun gainingWhileTryingToLoseIsTheWrongDirection() {
        val p = directional(lose(), daily(90_000, 50, 15), start.plusDays(14))
        assertEquals(RateStatus.WRONG_DIRECTION, p.status)
        assertEquals(-700, p.doneGrams)
        assertNull(p.dateAtCurrentRate)
    }

    @Test
    fun withinTheToleranceIsOnTrackEvenSlightlyOff() {
        // 600 g a week, planned 500: 100 g difference is still on track
        val p = directional(lose(), daily(90_000, -600 / 7 * 1, 15), start.plusDays(14))
        assertEquals(RateStatus.ON_TRACK, p.status)
    }

    @Test
    fun aGainGoalMirrorsALoseGoal() {
        val goal = Goal(type = GoalType.GAIN, startDate = start, targetGrams = 95_000, weeklyRateGrams = 500)
        val p = directional(goal, daily(90_000, 100, 15), start.plusDays(14))
        assertEquals(RateStatus.FASTER, p.status)
        assertEquals(1_400, p.doneGrams)
        assertEquals(3_600, p.remainingGrams)
        assertEquals(91_000, p.plannedGrams)
    }

    @Test
    fun theDatesOfReachingTheTarget() {
        // 90.0 -> 80.0 is 10 kg; planned 500 g/week = 20 weeks from the start
        val p = directional(lose(), daily(90_000, -100, 15), start.plusDays(14))
        assertEquals(start.plusWeeks(20), p.dateAsPlanned)
        // remaining 8_600 at 700 g/week = 12.29 weeks = 86 days
        assertEquals(start.plusDays(14).plusDays(86), p.dateAtCurrentRate)
    }

    @Test
    fun reachedTargetHasNothingRemaining() {
        val p = directional(lose(target = 89_000), daily(90_000, -100, 15), start.plusDays(14))
        assertTrue(p.reached)
        assertEquals(0, p.remainingGrams)
        assertNull(p.dateAtCurrentRate)
        assertEquals(89_000, p.plannedGrams)
    }

    @Test
    fun plannedWeightStopsAtTheTarget() {
        val p = directional(lose(target = 89_500), daily(90_000, -100, 15), start.plusDays(14))
        assertEquals(89_500, p.plannedGrams)
    }

    @Test
    fun startWeightIsTheTrendOnTheStartDate() {
        val goal = lose().copy(startDate = start.plusDays(7))
        val p = directional(goal, daily(90_000, -100, 15), start.plusDays(14))
        assertEquals(89_300, p.startGrams)
    }

    @Test
    fun withoutWeightsBeforeTheStartTheOldestIsUsed() {
        val goal = lose().copy(startDate = start.minusDays(10))
        val p = directional(goal, daily(90_000, -100, 15), start.plusDays(14))
        assertEquals(90_000, p.startGrams)
    }

    @Test
    fun aSingleWeighInHasNoRateOrStatus() {
        val p = directional(lose(), daily(90_000, 0, 1), start)
        assertNull(p.status)
        assertNull(p.actualGramsPerWeek)
        assertNull(p.dateAtCurrentRate)
        assertEquals(0, p.doneGrams)
    }

    @Test
    fun maintainInsideTheRange() {
        val goal = Goal(type = GoalType.MAINTAIN, startDate = start, targetGrams = 90_000, rangeGrams = 1_000)
        val p = (goalProgress(goal, daily(90_500, 0, 15), start.plusDays(14), settings) as GoalProgress.Maintain).progress
        assertTrue(p.inRange)
        assertEquals(500, p.offTargetGrams)
        assertFalse(p.headingOut)
    }

    @Test
    fun maintainOutsideTheRange() {
        val goal = Goal(type = GoalType.MAINTAIN, startDate = start, targetGrams = 90_000, rangeGrams = 1_000)
        val p = (goalProgress(goal, daily(88_000, 0, 15), start.plusDays(14), settings) as GoalProgress.Maintain).progress
        assertFalse(p.inRange)
        assertEquals(-2_000, p.offTargetGrams)
    }

    @Test
    fun maintainHeadingOutOfTheRange() {
        val goal = Goal(type = GoalType.MAINTAIN, startDate = start, targetGrams = 90_000, rangeGrams = 1_000)
        // ends at 90.7 kg and rises 50 g a day: 350 g a week, 1.4 kg more in 4 weeks
        val p = (goalProgress(goal, daily(90_000, 50, 15), start.plusDays(14), settings) as GoalProgress.Maintain).progress
        assertTrue(p.inRange)
        assertTrue(p.headingOut)
    }

    @Test
    fun maintainMovingBackTowardsTheTargetIsNotHeadingOut() {
        val goal = Goal(type = GoalType.MAINTAIN, startDate = start, targetGrams = 90_000, rangeGrams = 1_000)
        val p = (goalProgress(goal, daily(92_000, -20, 15), start.plusDays(14), settings) as GoalProgress.Maintain).progress
        assertFalse(p.headingOut)
    }

    @Test
    fun anActiveGoalHasNoEndDate() {
        assertTrue(lose().active)
        assertFalse(lose().copy(endDate = start).active)
        assertNotNull(Goal.DEFAULT_RANGE_GRAMS)
    }
}
