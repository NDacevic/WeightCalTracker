package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.DirectionalProgress
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.MaintainProgress
import dev.nebojsadacevic.weightcaltracker.domain.RateStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** The top line of the goal card's pace badge. */
class PaceHeadlineTest {
    private val today = LocalDate.parse("2026-12-11")
    private val lose = Goal(type = GoalType.LOSE, startDate = today.minusWeeks(4), targetGrams = 85_000, weeklyRateGrams = 500)

    private fun lose(
        rate: Double?,
        date: LocalDate? = null,
        reached: Boolean = false,
        status: RateStatus? = null,
    ) = GoalProgress.Directional(
        lose,
        DirectionalProgress(
            startGrams = 98_000, trendGrams = 96_800, plannedGrams = 96_000, doneGrams = 1_200,
            remainingGrams = if (reached) 0 else 11_800, reached = reached, actualGramsPerWeek = rate,
            status = status, dateAtCurrentRate = date, dateAsPlanned = null,
        ),
    )

    @Test
    fun weeksWhileHeadingForTheTarget() {
        val progress = lose(rate = 700.0, date = today.plusDays(110), status = RateStatus.FASTER)
        assertEquals("~16 wks", Formats.paceHeadline(progress, today)?.en())
        assertEquals(today.plusDays(110), Formats.goalEstimate(progress))
    }

    @Test
    fun wrongWayWhenTheWeightMovesAwayFromTheTarget() {
        val progress = lose(rate = -300.0, status = RateStatus.WRONG_DIRECTION)
        assertEquals("Wrong way", Formats.paceHeadline(progress, today)?.en())
        assertNull(Formats.goalEstimate(progress))
    }

    @Test
    fun stalledWhenTooSlowToGiveADate() {
        assertEquals("Stalled", Formats.paceHeadline(lose(rate = 5.0, status = RateStatus.SLOWER), today)?.en())
    }

    @Test
    fun reachedAndTooFewWeighIns() {
        assertEquals("Target reached", Formats.paceHeadline(lose(rate = 400.0, reached = true), today)?.en())
        assertNull(Formats.paceHeadline(lose(rate = null), today))
    }

    @Test
    fun maintainSaysWhetherItIsInRange() {
        val maintain = Goal(type = GoalType.MAINTAIN, startDate = today, targetGrams = 90_000)
        fun progress(inRange: Boolean) = GoalProgress.Maintain(
            maintain,
            MaintainProgress(trendGrams = 90_400, offTargetGrams = 400, inRange = inRange, headingOut = false),
        )
        assertEquals("In range", Formats.paceHeadline(progress(true), today)?.en())
        assertEquals("Out of range", Formats.paceHeadline(progress(false), today)?.en())
    }
}
