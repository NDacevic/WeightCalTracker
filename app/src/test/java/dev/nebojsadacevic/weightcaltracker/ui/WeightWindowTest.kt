package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.Extent
import dev.nebojsadacevic.weightcaltracker.ui.chart.LineOutside
import dev.nebojsadacevic.weightcaltracker.ui.chart.MAX_WEIGHT_SPAN_GRAMS
import dev.nebojsadacevic.weightcaltracker.ui.chart.MIN_WEIGHT_SPAN_GRAMS
import dev.nebojsadacevic.weightcaltracker.ui.chart.WeightLimits
import dev.nebojsadacevic.weightcaltracker.ui.chart.lineOutside
import dev.nebojsadacevic.weightcaltracker.ui.chart.pannedBy
import dev.nebojsadacevic.weightcaltracker.ui.chart.span
import dev.nebojsadacevic.weightcaltracker.ui.chart.towards
import dev.nebojsadacevic.weightcaltracker.ui.chart.zoomedBy
import org.junit.Assert.assertEquals
import org.junit.Test

class WeightWindowTest {
    // Weighed between 85 and 95 kg.
    private val limits = WeightLimits.of(Extent(85_000.0, 95_000.0))
    private val shown = Extent(88_000.0, 92_000.0)

    private fun assertExtent(expected: Extent, actual: Extent) {
        assertEquals(expected.min, actual.min, 1e-6)
        assertEquals(expected.max, actual.max, 1e-6)
    }

    @Test
    fun theLimitsReachFromTheLightestToTheHeaviestAndAllowAWideZoom() {
        assertEquals(85_000.0, limits.low, 0.0)
        assertEquals(95_000.0, limits.high, 0.0)
        // Twice the 11,5 kg that fits the data, as that is more than the usual limit.
        assertEquals(23_000.0, limits.maxSpan, 1.0)
        // A steady weight can still zoom out to the usual limit.
        assertEquals(MAX_WEIGHT_SPAN_GRAMS, WeightLimits.of(Extent(90_000.0, 91_000.0)).maxSpan, 0.0)
    }

    @Test
    fun panningMovesTheWeightsUntilTheMiddleReachesTheEdgeOfTheData() {
        assertExtent(Extent(89_000.0, 93_000.0), shown.pannedBy(1_000.0, limits))
        // The middle stops at 95 kg: at most half the plot is above the heaviest weight.
        assertExtent(Extent(93_000.0, 97_000.0), shown.pannedBy(50_000.0, limits))
        assertExtent(Extent(83_000.0, 87_000.0), shown.pannedBy(-50_000.0, limits))
    }

    @Test
    fun zoomingKeepsTheFocusInPlaceWithinTheSpanLimits() {
        // Zoomed in twice around 91 kg, which stays three quarters of the way up.
        val zoomed = shown.zoomedBy(2.0, 91_000.0, limits)
        assertExtent(Extent(89_500.0, 91_500.0), zoomed)
        assertEquals(MIN_WEIGHT_SPAN_GRAMS, shown.zoomedBy(100.0, 90_000.0, limits).span, 1e-6)
        assertEquals(limits.maxSpan, shown.zoomedBy(0.01, 90_000.0, limits).span, 1e-6)
    }

    @Test
    fun theArrowPointsToTheLineOnlyWhenItIsWhollyOffThePlot() {
        assertEquals(LineOutside.ABOVE, lineOutside(Extent(93_000.0, 94_000.0), shown))
        assertEquals(LineOutside.BELOW, lineOutside(Extent(85_000.0, 87_000.0), shown))
        assertEquals(LineOutside.NONE, lineOutside(Extent(91_000.0, 94_000.0), shown))
        assertEquals(LineOutside.NONE, lineOutside(null, shown))
    }

    @Test
    fun slidingToAFitGoesPartOfTheWay() {
        assertExtent(Extent(89_000.0, 93_000.0), shown.towards(Extent(90_000.0, 94_000.0), 0.5f))
    }
}
