package dev.nebojsadacevic.weightcaltracker.ui.chart

import dev.nebojsadacevic.weightcaltracker.domain.Extent
import kotlin.math.max

/** The most the weight axis can span when zoomed out, unless the data needs more. */
const val MAX_WEIGHT_SPAN_GRAMS = 20_000.0

/**
 * How far the weight axis can be moved and zoomed by hand. Its middle stays between the
 * lightest and heaviest weight there is, [low] to [high], so at most half the plot is empty
 * space past the data. Its span stays between [MIN_WEIGHT_SPAN_GRAMS] and [maxSpan].
 */
data class WeightLimits(val low: Double, val high: Double, val maxSpan: Double) {
    companion object {
        /** The limits for data that runs over [all], every weight there is. */
        fun of(all: Extent): WeightLimits =
            WeightLimits(all.min, all.max, max(MAX_WEIGHT_SPAN_GRAMS, weightRange(all).span * 2))
    }
}

val Extent.span: Double get() = max - min

/** Moved up by [grams], or down when negative, and kept inside [limits]. */
fun Extent.pannedBy(grams: Double, limits: WeightLimits): Extent = Extent(min + grams, max + grams).within(limits)

/**
 * Zoomed in by [factor] (above 1 shows fewer grams) around [focus], which stays at the same
 * height on screen, and kept inside [limits].
 */
fun Extent.zoomedBy(factor: Double, focus: Double, limits: WeightLimits): Extent {
    val newSpan = (span / factor).coerceIn(MIN_WEIGHT_SPAN_GRAMS, limits.maxSpan)
    val newMin = focus - (focus - min) / span * newSpan
    return Extent(newMin, newMin + newSpan).within(limits)
}

/** Cut or widened to the allowed span, then shifted so its middle is inside [limits]. */
fun Extent.within(limits: WeightLimits): Extent {
    val newSpan = span.coerceIn(MIN_WEIGHT_SPAN_GRAMS, limits.maxSpan)
    val middle = ((min + max) / 2).coerceIn(limits.low, max(limits.low, limits.high))
    return Extent(middle - newSpan / 2, middle + newSpan / 2)
}

/** Part of the way, [fraction] from 0 to 1, from this axis to [other]. */
fun Extent.towards(other: Extent, fraction: Float): Extent =
    Extent(min + (other.min - min) * fraction, max + (other.max - max) * fraction)

/** Where the weight line is when it is not on screen. */
enum class LineOutside { NONE, ABOVE, BELOW }

/**
 * Whether [line], the weights drawn in the window shown, is wholly above or below the
 * weight axis [shown], so the arrow can point to it. Partly in view, or with no line, it is
 * [LineOutside.NONE].
 */
fun lineOutside(line: Extent?, shown: Extent): LineOutside = when {
    line == null -> LineOutside.NONE
    line.min > shown.max -> LineOutside.ABOVE
    line.max < shown.min -> LineOutside.BELOW
    else -> LineOutside.NONE
}
