package dev.nebojsadacevic.weightcaltracker.ui.chart

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.domain.ChartDay
import dev.nebojsadacevic.weightcaltracker.domain.Extent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

/** A pinch only zooms an axis while the fingers are at least this far apart along it. */
private val PINCH_AXIS_MIN = 32.dp

/**
 * What the chart gestures read and change. The chart holds the state; the gestures read
 * the current values through these each time and report what the finger asks for.
 *
 * @param viewport the window shown now.
 * @param bounds how far the window can go.
 * @param days the weighed days a tap can pick.
 * @param slide the running glide or slide, stopped when a finger touches the chart.
 * @param onMove the window a gesture moves the chart to.
 * @param onMovedByHand a gesture moved the chart, so no range button stays lit.
 * @param onPick the day a tap picked.
 * @param onFit a double tap asks for the weight axis to fit what is shown.
 * @param onRest the chart stopped moving: the finger is off and any glide is over.
 */
internal class ChartGestureTarget(
    val viewport: () -> Viewport,
    val bounds: () -> Viewport,
    val days: () -> List<ChartDay>,
    val scope: CoroutineScope,
    val slide: MutableState<Job?>,
    val onMove: (Viewport) -> Unit,
    val onMovedByHand: () -> Unit,
    val onPick: (LocalDate) -> Unit,
    val onFit: () -> Unit,
    val onRest: () -> Unit,
)

/**
 * The weight axis, for the chart whose drags also move it up and down.
 *
 * @param shown the weights shown now.
 * @param limits how far they can be moved and zoomed.
 * @param plotTop and [plotBottom] the room above and below the plot on the canvas.
 * @param onMove the weights a gesture moves the axis to.
 */
internal class WeightGestureTarget(
    val shown: () -> Extent,
    val limits: () -> WeightLimits,
    val plotTop: Dp,
    val plotBottom: Dp,
    val onMove: (Extent) -> Unit,
)

/**
 * The gestures the weight and calorie charts share, so either one moves both in time. A
 * drag moves the chart with the finger and a flick lets it glide on; with [weights], that
 * goes up and down as well, so the weight axis stays where it is put. A pinch zooms time
 * as the fingers spread sideways and, with [weights], the weights as they spread up and
 * down. A tap picks the nearest weighed day, and a double tap fits the weight axis.
 */
internal fun Modifier.chartGestures(target: ChartGestureTarget, weights: WeightGestureTarget? = null): Modifier =
    pointerInput(weights != null) {
        // The last tap, to tell a double tap.
        var lastTapAt = 0L
        var lastTapPlace = Offset.Zero
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            target.slide.value?.cancel()
            val plotLeft = PLOT_LEFT.toPx()
            val plotWidth = size.width - plotLeft - PLOT_RIGHT.toPx()
            val plotTop = weights?.plotTop?.toPx() ?: 0f
            val plotHeight = size.height - plotTop - (weights?.plotBottom?.toPx() ?: 0f)
            val axisMin = PINCH_AXIS_MIN.toPx()
            // Kept here and not read back from the state, which only updates
            // when the chart is drawn again, so no movement is lost.
            var shown = target.viewport()
            var shownWeights = weights?.shown()
            var moving = false
            var travel = Offset.Zero
            // How fast a one-finger drag goes, to let the chart glide on once it is let go.
            val velocity = VelocityTracker()
            var pinched = false
            do {
                val event = awaitPointerEvent()
                val pressed = event.changes.filter { it.pressed }
                val daysPerPx = shown.span / plotWidth
                val gramsPerPx = shownWeights?.let { it.span / plotHeight } ?: 0.0
                if (pressed.size >= 2) {
                    if (!moving) target.onMovedByHand()
                    moving = true
                    pinched = true
                    val (zoomX, zoomY) = axisZooms(pressed[0], pressed[1], axisMin)
                    val centroid = event.calculateCentroid()
                    val pan = event.calculatePan()
                    val focusDay = shown.start + (centroid.x - plotLeft) * daysPerPx
                    shown = shown.pannedBy(-pan.x * daysPerPx, target.bounds())
                        .zoomedBy(zoomX.toDouble(), focusDay, target.bounds())
                    target.onMove(shown)
                    if (weights != null && shownWeights != null) {
                        val focusGrams = shownWeights.max - (centroid.y - plotTop) * gramsPerPx
                        shownWeights = shownWeights.pannedBy(pan.y * gramsPerPx, weights.limits())
                            .zoomedBy(zoomY.toDouble(), focusGrams, weights.limits())
                        weights.onMove(shownWeights)
                    }
                    event.changes.forEach { it.consume() }
                } else if (pressed.size == 1) {
                    val change = pressed.first()
                    if (!moving) {
                        travel += change.positionChange()
                        if (travel.getDistance() > viewConfiguration.touchSlop) {
                            moving = true
                            target.onMovedByHand()
                        }
                    }
                    velocity.addPointerInputChange(change)
                    if (moving) {
                        val move = change.positionChange()
                        shown = shown.pannedBy(-move.x * daysPerPx, target.bounds())
                        target.onMove(shown)
                        if (weights != null && shownWeights != null) {
                            shownWeights = shownWeights.pannedBy(move.y * gramsPerPx, weights.limits())
                            weights.onMove(shownWeights)
                        }
                        change.consume()
                    }
                }
            } while (event.changes.any { it.pressed })

            when {
                // Not after a pinch, where the speed is the zoom's.
                moving && !pinched -> glide(target, weights, shown, shownWeights, velocity, plotWidth, plotHeight)
                moving -> target.onRest()
                else -> {
                    val close = (down.position - lastTapPlace).getDistance() < viewConfiguration.minimumTouchTargetSize.width.toPx()
                    if (down.uptimeMillis - lastTapAt < viewConfiguration.doubleTapTimeoutMillis && close) {
                        lastTapAt = 0L
                        target.onFit()
                    } else {
                        lastTapAt = down.uptimeMillis
                        lastTapPlace = down.position
                        val day = shown.start + (down.position.x - plotLeft) * (shown.span / plotWidth)
                        nearestDay(target.days(), day)?.let { target.onPick(it.date) }
                    }
                }
            }
        }
    }

/**
 * How much a pinch zooms each axis: how much further apart the fingers went sideways, and
 * up and down. An axis along which they are close together is left as it is, as a small
 * distance would make a big, jumpy factor.
 */
private fun axisZooms(a: PointerInputChange, b: PointerInputChange, axisMin: Float): Pair<Float, Float> {
    fun zoom(before: Float, after: Float) = if (before >= axisMin && after >= axisMin) after / before else 1f
    val before = a.previousPosition - b.previousPosition
    val after = a.position - b.position
    return zoom(abs(before.x), abs(after.x)) to zoom(abs(before.y), abs(after.y))
}

/**
 * A flick: the chart glides on from [from] and [fromWeights] and slows down, until a
 * finger stops it or it reaches the end of the data, and then it is at rest.
 */
private fun PointerInputScope.glide(
    target: ChartGestureTarget,
    weights: WeightGestureTarget?,
    from: Viewport,
    fromWeights: Extent?,
    velocity: VelocityTracker,
    plotWidth: Float,
    plotHeight: Float,
) {
    val decay = splineBasedDecay<Float>(this)
    val speed = velocity.calculateVelocity()
    val job = target.scope.launch {
        coroutineScope {
            launch {
                var glided = from
                val daysPerPx = from.span / plotWidth
                var last = 0f
                AnimationState(0f, speed.x).animateDecay(decay) {
                    val next = glided.pannedBy(-(value - last) * daysPerPx, target.bounds())
                    last = value
                    if (next == glided) cancelAnimation()
                    glided = next
                    target.onMove(next)
                }
            }
            if (weights != null && fromWeights != null) {
                launch {
                    var glided: Extent = fromWeights
                    val gramsPerPx = fromWeights.span / plotHeight
                    var last = 0f
                    AnimationState(0f, speed.y).animateDecay(decay) {
                        val next = glided.pannedBy((value - last) * gramsPerPx, weights.limits())
                        last = value
                        if (next == glided) cancelAnimation()
                        glided = next
                        weights.onMove(next)
                    }
                }
            }
        }
        target.onRest()
    }
    target.slide.value = job
}
