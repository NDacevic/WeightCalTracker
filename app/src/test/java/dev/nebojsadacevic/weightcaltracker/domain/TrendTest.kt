package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class TrendTest {
    private fun value(date: String, grams: Int) = WeightValue(LocalDate.parse(date), grams)

    /** Newest first, one per day ending on 2026-12-10, with the given weights newest first. */
    private fun series(vararg grams: Int) = grams.mapIndexed { i, g ->
        WeightValue(LocalDate.parse("2026-12-10").minusDays(i.toLong()), g)
    }

    private fun settings(n: Int = 7, m: Int = 14, r: Int = 0) = TrendSettings(n, m, r)

    /** How much each of five values counts, in percent, found by trending 100 g on one value and 0 on the rest. */
    private fun shares(r: Int): List<Double> = (0 until 5).map { k ->
        val values = series(*IntArray(5) { if (it == k) 100_000 else 0 })
        trendWeight(values, settings(n = 5, r = r))!! / 1000.0
    }

    @Test
    fun plainAverageAtZeroWeighting() {
        assertEquals(90_500.0, trendWeight(series(91_000, 90_000, 91_000, 90_000), settings(n = 4))!!, 0.001)
    }

    @Test
    fun weightingMatchesThePlansTable() {
        fun assertShares(r: Int, vararg expected: Double) =
            shares(r).zip(expected.toList()).forEach { (actual, wanted) -> assertEquals(wanted, actual, 0.6) }
        assertShares(0, 20.0, 20.0, 20.0, 20.0, 20.0)
        assertShares(25, 33.0, 27.0, 20.0, 13.0, 7.0)
        assertShares(50, 45.0, 29.0, 16.0, 7.0, 2.0)
        assertShares(100, 64.0, 26.0, 8.0, 2.0, 0.1)
    }

    @Test
    fun theSharesAlwaysAddUpToAWhole() {
        listOf(0, 10, 37, 100).forEach { r -> assertEquals(100.0, shares(r).sum(), 0.001) }
    }

    @Test
    fun smoothingOfOneIsTheLatestValueWhateverTheWeighting() {
        val values = series(90_000, 95_000, 99_000)
        assertEquals(90_000.0, trendWeight(values, settings(n = 1, r = 0))!!, 0.001)
        assertEquals(90_000.0, trendWeight(values, settings(n = 1, r = 100))!!, 0.001)
    }

    @Test
    fun fewerValuesThanTheSettingUseTheOnesThatExist() {
        val values = series(90_000, 92_000)
        assertEquals(91_000.0, trendWeight(values, settings(n = 60))!!, 0.001)
        // With weighting, n in the formula is 2: weights 1 and 0.5 at p = 4 give 1 and 0.0625
        assertEquals((90_000 + 0.0625 * 92_000) / 1.0625, trendWeight(values, settings(n = 60, r = 100))!!, 0.001)
    }

    @Test
    fun skippingGivesTheTrendAsItWasEarlier() {
        val values = series(90_000, 91_000, 92_000, 93_000)
        // Without the two newest, the trend is the average of 92 and 93 kg
        assertEquals(92_500.0, trendWeight(values, settings(n = 2), skip = 2)!!, 0.001)
    }

    @Test
    fun noValuesGiveNoTrend() {
        assertNull(trendWeight(emptyList(), settings()))
        assertNull(trendWeight(series(90_000), settings(), skip = 1))
    }

    @Test
    fun averagesTheLastFewWeighedDays() {
        val values = series(90_000, 91_000, 92_000, 100_000)
        assertEquals(WeightAverage(91_000, 3), weightAverage(values, 3))
        assertEquals(WeightAverage(93_250, 4), weightAverage(values, 30))
        assertNull(weightAverage(emptyList(), 7))
    }

    @Test
    fun theWeightingDoesNotChangeThePlainAverage() {
        // weightAverage takes no settings at all (PLAN 5.4), so there is nothing to vary.
        assertEquals(WeightAverage(91_000, 2), weightAverage(series(90_000, 92_000), 7))
    }

    @Test
    fun valuesAreNewestFirstAndLeaveOutLaterDays() {
        val day = { date: String, grams: Int ->
            DaySummary(
                LocalDate.parse(date),
                listOf(WeighIn(1, LocalDate.parse(date).atTime(7, 0), grams)),
                emptyList(),
            )
        }
        val days = listOf(
            day("2026-12-12", 99_000), // after today
            day("2026-12-09", 90_000),
            DaySummary(LocalDate.parse("2026-12-08"), emptyList(), listOf(CalorieEntry(1, LocalDate.parse("2026-12-08"), 100, "100"))),
            day("2026-12-07", 91_000),
        )
        assertEquals(
            listOf(value("2026-12-09", 90_000), value("2026-12-07", 91_000)),
            weightValues(days, LocalDate.parse("2026-12-10")),
        )
    }

    @Test
    fun trendChangeOverComparesWithValuesAgo() {
        // Rising by 1 kg a day, newest first
        val values = series(95_000, 94_000, 93_000, 92_000, 91_000)
        assertEquals(TrendChange(2_000, 2), trendChangeOver(values, settings(n = 2), back = 2))
        assertEquals(TrendChange(4_000, 4), trendChangeOver(values, settings(n = 1), back = 99))
        assertNull(trendChangeOver(series(90_000), settings(), back = 7))
    }

    @Test
    fun weeklyRateTurnsTheChangeIntoKilosPerWeek() {
        // 100 g lighter each day for 10 days, trend of one value (n = 1)
        val values = series(90_000, 90_100, 90_200, 90_300, 90_400, 90_500, 90_600, 90_700, 90_800, 90_900, 91_000)
        val rate = weeklyRate(values, settings(n = 1, m = 10))!!
        assertEquals(-700.0, rate.gramsPerWeek, 0.001)
        assertEquals(10, rate.values)
        assertEquals(LocalDate.parse("2026-11-30"), rate.from)
        assertEquals(LocalDate.parse("2026-12-10"), rate.to)
        assertEquals(90_000.0, rate.trendGrams, 0.001)
    }

    @Test
    fun aGapInTheDatesDoesNotInflateTheRate() {
        // The same two weights, 10 and 100 days apart: the rate scales with the dates.
        val close = listOf(value("2026-12-10", 90_000), value("2026-11-30", 91_000))
        val far = listOf(value("2026-12-10", 90_000), value("2026-09-01", 91_000))
        assertEquals(-700.0, weeklyRate(close, settings(n = 1, m = 1))!!.gramsPerWeek, 0.001)
        assertEquals(-70.0, weeklyRate(far, settings(n = 1, m = 1))!!.gramsPerWeek, 0.001)
    }

    @Test
    fun predictionIsLimitedToTheValuesThereAre() {
        val values = series(90_000, 91_000, 92_000)
        assertEquals(2, weeklyRate(values, settings(n = 1, m = 60))!!.values)
    }

    @Test
    fun noRateWithFewerThanTwoValues() {
        assertNull(weeklyRate(emptyList(), settings()))
        assertNull(weeklyRate(series(90_000), settings()))
    }

    @Test
    fun projectionExtendsTheRateInAStraightLine() {
        val rate = WeeklyRate(-500.0, 90_000.0, 7, LocalDate.parse("2026-12-03"), LocalDate.parse("2026-12-10"))
        assertEquals(89_000.0, rate.projectedGrams(14), 0.001)
        assertEquals(88_000.0, rate.projectedGrams(28), 0.001)
        assertEquals(84_000.0, rate.projectedGrams(84), 0.001)
        assertEquals(90_000.0, rate.projectedGrams(0), 0.001)
        assertEquals(listOf(2, 4, 12), PROJECTION_WEEKS)
    }

    @Test
    fun settingsStayInTheirRanges() {
        assertEquals(TrendSettings(1, 60, 100), TrendSettings.clamped(0, 99, 250))
        assertEquals(TrendSettings(1, 1, 0), TrendSettings.clamped(-5, 0, -1))
        assertThrows(IllegalArgumentException::class.java) { TrendSettings(smoothing = 0) }
        assertThrows(IllegalArgumentException::class.java) { TrendSettings(prediction = 61) }
        assertThrows(IllegalArgumentException::class.java) { TrendSettings(weighting = 101) }
        assertEquals(TrendSettings(7, 14, 0), TrendSettings())
    }
}
