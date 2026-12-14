package dev.nebojsadacevic.weightcaltracker.ui.chart

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import dev.nebojsadacevic.weightcaltracker.domain.ChartDay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

/** What a one-finger drag turned out to be once it passed the touch slop. */
private enum class Drag { UNDECIDED, MOVE, SCROLL }

/**
 * What the chart gestures read and change. The chart holds the state; the gestures read
 * the current values through these each time and report what the finger asks for.
 *
 * @param viewport the window shown now.
 * @param bounds how far the window can go.
 * @param days the weighed days a tap can pick.
 * @param slide the running glide or slide to a range, stopped when a finger touches the chart.
 * @param onMove the window a gesture moves the chart to.
 * @param onMovedByHand a gesture moved the chart, so no range button stays lit.
 * @param onPick the day a tap picked.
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
)

/**
 * The gestures the weight and calorie charts share, so either one moves both: a sideways
 * drag moves them and a flick lets them glide on, a pinch zooms them, and a tap picks the
 * nearest weighed day. An upward or downward drag is left to the screen, so it still scrolls.
 */
internal fun Modifier.chartGestures(target: ChartGestureTarget): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        target.slide.value?.cancel()
        val plotLeft = PLOT_LEFT.toPx()
        val plotWidth = size.width - plotLeft - PLOT_RIGHT.toPx()
        // Kept here and not read back from the state, which only updates
        // when the chart is drawn again, so no movement is lost.
        var shown = target.viewport()
        var drag = Drag.UNDECIDED
        var travel = Offset.Zero
        // How fast a one-finger drag goes, to let the chart glide on once it is let go.
        val velocity = VelocityTracker()
        var pinched = false
        do {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            val daysPerPx = shown.span / plotWidth
            if (pressed.size >= 2 && drag != Drag.SCROLL) {
                drag = Drag.MOVE
                pinched = true
                target.onMovedByHand()
                val zoom = event.calculateZoom()
                val focus = shown.start + (event.calculateCentroid().x - plotLeft) * daysPerPx
                shown = shown.pannedBy(-event.calculatePan().x * daysPerPx, target.bounds())
                    .zoomedBy(zoom.toDouble(), focus, target.bounds())
                target.onMove(shown)
                event.changes.forEach { it.consume() }
            } else if (pressed.size == 1) {
                val change = pressed.first()
                if (drag == Drag.UNDECIDED) {
                    travel += change.positionChange()
                    if (travel.getDistance() > viewConfiguration.touchSlop) {
                        drag = if (abs(travel.x) > abs(travel.y)) Drag.MOVE else Drag.SCROLL
                        if (drag == Drag.MOVE) target.onMovedByHand()
                    }
                }
                velocity.addPointerInputChange(change)
                if (drag == Drag.MOVE) {
                    shown = shown.pannedBy(-change.positionChange().x * daysPerPx, target.bounds())
                    target.onMove(shown)
                    change.consume()
                }
            }
        } while (event.changes.any { it.pressed })
        // Not after a pinch, where the speed is the zoom's.
        if (drag == Drag.MOVE && !pinched) {
            glide(target, from = shown, pxPerSecond = velocity.calculateVelocity().x, daysPerPx = shown.span / plotWidth)
        }
        if (drag == Drag.UNDECIDED) {
            val day = shown.start + (down.position.x - plotLeft) * (shown.span / plotWidth)
            nearestDay(target.days(), day)?.let { target.onPick(it.date) }
        }
    }
}

/**
 * A flick: the chart glides on from [from] and slows down, until a finger stops it or it
 * reaches the end of the data.
 */
private fun PointerInputScope.glide(target: ChartGestureTarget, from: Viewport, pxPerSecond: Float, daysPerPx: Double) {
    val decay = splineBasedDecay<Float>(this)
    var glided = from
    target.slide.value = target.scope.launch {
        var last = 0f
        AnimationState(0f, pxPerSecond).animateDecay(decay) {
            val next = glided.pannedBy(-(value - last) * daysPerPx, target.bounds())
            last = value
            if (next == glided) cancelAnimation()
            glided = next
            target.onMove(next)
        }
    }
}
