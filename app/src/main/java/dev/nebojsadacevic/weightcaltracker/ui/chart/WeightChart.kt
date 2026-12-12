package dev.nebojsadacevic.weightcaltracker.ui.chart

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.ChartData
import dev.nebojsadacevic.weightcaltracker.domain.ChartDay
import dev.nebojsadacevic.weightcaltracker.domain.ChartPoint
import dev.nebojsadacevic.weightcaltracker.domain.Extent
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.components.Detail
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// Room around the plot for the axis labels.
private val PLOT_LEFT = 40.dp
private val PLOT_RIGHT = 4.dp
private val PLOT_TOP = 8.dp
private val PLOT_BOTTOM = 22.dp

/** How much room a label needs, which decides how many gridlines fit. */
private val TIME_LABEL_ROOM = 64.dp
private val WEIGHT_LABEL_ROOM = 36.dp

/** What a one-finger drag turned out to be once it passed the touch slop. */
private enum class Drag { UNDECIDED, MOVE, SCROLL }

/**
 * The weight chart (PLAN 8.5): the trend weight as the main line, and on each weighed day a
 * bar from it to that day's weigh-ins with a dot for each. Also the projection and the goal.
 *
 * A sideways drag moves the chart and a pinch zooms it; an upward or downward drag is left
 * to the screen, so it still scrolls. A tap picks the nearest weighed day for the readout
 * above the chart. The weight axis fits what is on screen. The range buttons above it slide
 * the chart to the last month, three months, year or everything; it opens on three months.
 * [data] must have a weighed day.
 */
@Composable
fun WeightChart(data: ChartData, today: LocalDate, modifier: Modifier = Modifier) {
    val bounds = Viewport.bounds(data.firstDate ?: today, data.lastDate)
    // The range last picked, until the chart is moved or zoomed by hand.
    var picked by remember { mutableStateOf<ChartRange?>(ChartRange.THREE_MONTHS) }
    // Null until the chart is first moved, so it opens on the default window.
    var moved by remember { mutableStateOf<Viewport?>(null) }
    val viewport = (moved ?: Viewport.of(ChartRange.THREE_MONTHS, today, bounds)).within(bounds)
    val scope = rememberCoroutineScope()
    // The slide to a picked range, stopped when a finger touches the chart.
    val slide = remember { mutableStateOf<Job?>(null) }
    var selected by remember { mutableStateOf<LocalDate?>(null) }

    val extent = data.weightExtent(viewport.firstDate, viewport.lastDate)
        ?: data.weightExtent(LocalDate.MIN, LocalDate.MAX)
        ?: Extent(0.0, 0.0)
    val range = weightRange(extent)
    val low by animateFloatAsState(range.min.toFloat(), label = "chart low")
    val high by animateFloatAsState(range.max.toFloat(), label = "chart high")

    val readout = selected?.let { date -> data.days.firstOrNull { it.date == date } } ?: data.days.last()
    val currentViewport by rememberUpdatedState(viewport)
    val currentBounds by rememberUpdatedState(bounds)
    val currentDays by rememberUpdatedState(data.days)
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = Ocean.Mist)
    val description = stringResource(
        R.string.weight_chart_window,
        Formats.shortDate(viewport.firstWholeDate),
        Formats.shortDate(viewport.lastWholeDate),
    )

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RangeSelector(picked) { option ->
            picked = option
            val from = viewport
            val to = Viewport.of(option, today, bounds)
            slide.value?.cancel()
            slide.value = scope.launch {
                animate(0f, 1f, animationSpec = tween(350)) { fraction, _ -> moved = from.towards(to, fraction) }
                moved = to
            }
        }
        Readout(readout)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(240.dp)
                .testTag("weight chart")
                .semantics { contentDescription = description }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        slide.value?.cancel()
                        val plotLeft = PLOT_LEFT.toPx()
                        val plotWidth = size.width - plotLeft - PLOT_RIGHT.toPx()
                        // Kept here and not read back from the state, which only updates
                        // when the chart is drawn again, so no movement is lost.
                        var shown = currentViewport
                        var drag = Drag.UNDECIDED
                        var travel = Offset.Zero
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            val daysPerPx = shown.span / plotWidth
                            if (pressed.size >= 2 && drag != Drag.SCROLL) {
                                drag = Drag.MOVE
                                picked = null
                                val zoom = event.calculateZoom()
                                val focus = shown.start + (event.calculateCentroid().x - plotLeft) * daysPerPx
                                shown = shown.pannedBy(-event.calculatePan().x * daysPerPx, currentBounds)
                                    .zoomedBy(zoom.toDouble(), focus, currentBounds)
                                moved = shown
                                event.changes.forEach { it.consume() }
                            } else if (pressed.size == 1) {
                                val change = pressed.first()
                                if (drag == Drag.UNDECIDED) {
                                    travel += change.positionChange()
                                    if (travel.getDistance() > viewConfiguration.touchSlop) {
                                        drag = if (abs(travel.x) > abs(travel.y)) Drag.MOVE else Drag.SCROLL
                                        if (drag == Drag.MOVE) picked = null
                                    }
                                }
                                if (drag == Drag.MOVE) {
                                    shown = shown.pannedBy(-change.positionChange().x * daysPerPx, currentBounds)
                                    moved = shown
                                    change.consume()
                                }
                            }
                        } while (event.changes.any { it.pressed })
                        if (drag == Drag.UNDECIDED) {
                            val day = shown.start + (down.position.x - plotLeft) * (shown.span / plotWidth)
                            nearestDay(currentDays, day)?.let { selected = it.date }
                        }
                    }
                },
        ) {
            drawChart(data, today, viewport, Extent(low.toDouble(), high.toDouble()), readout.date, measurer, labelStyle)
        }
        Detail(stringResource(R.string.weight_chart_hint))
    }
}

/** The range buttons: 1M, 3M, 1Y and All, with [selected] lit, or none once the chart was moved. */
@Composable
private fun RangeSelector(selected: ChartRange?, onSelect: (ChartRange) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Ocean.Abyss)
            .border(Hairline, CircleShape)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ChartRange.entries.forEach { option ->
            val on = option == selected
            val (label, spoken) = when (option) {
                ChartRange.ONE_MONTH -> R.string.chart_range_1m to R.string.chart_range_1m_description
                ChartRange.THREE_MONTHS -> R.string.chart_range_3m to R.string.chart_range_3m_description
                ChartRange.ONE_YEAR -> R.string.chart_range_1y to R.string.chart_range_1y_description
                ChartRange.ALL -> R.string.chart_range_all to R.string.chart_range_all_description
            }
            val spokenText = stringResource(spoken)
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(CircleShape)
                    .background(if (on) Ocean.CyanSoft else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(option) })
                    .semantics { contentDescription = spokenText }
                    .testTag("range ${option.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(label),
                    style = OceanType.LabelSmall,
                    color = if (on) Ocean.Sky else Ocean.Mist,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

/** The picked day: its date, the trend that day and each weigh-in. */
@Composable
private fun Readout(day: ChartDay) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(Formats.date(day.date), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                uiText(R.string.chart_trend, Formats.kg(day.trendGrams.roundToInt())).resolve(),
                style = MaterialTheme.typography.titleMedium,
                color = Ocean.Sky,
                modifier = Modifier.testTag("chart readout trend"),
            )
        }
        Text(
            uiText(R.string.kg_value, day.weighIns.joinToString(", ") { Formats.kg(it) }).resolve(),
            style = MaterialTheme.typography.bodyMedium,
            color = Ocean.Mist,
            modifier = Modifier.testTag("chart readout weigh-ins"),
        )
    }
}

private fun DrawScope.drawChart(
    data: ChartData,
    today: LocalDate,
    viewport: Viewport,
    range: Extent,
    selected: LocalDate,
    measurer: TextMeasurer,
    labelStyle: TextStyle,
) {
    val left = PLOT_LEFT.toPx()
    val top = PLOT_TOP.toPx()
    val right = size.width - PLOT_RIGHT.toPx()
    val bottom = size.height - PLOT_BOTTOM.toPx()
    if (right <= left || bottom <= top || range.max <= range.min) return
    val plot = Plot(left, top, right, bottom, viewport, range)
    val hairline = 1.dp.toPx()

    // Weight gridlines with their labels on the left.
    val weightStep = weightStep(range, max(2, ((bottom - top) / WEIGHT_LABEL_ROOM.toPx()).toInt()))
    weightTicks(range, weightStep).forEach { grams ->
        val y = plot.y(grams.toDouble())
        drawLine(Ocean.Border, Offset(left, y), Offset(right, y), hairline)
        val label = measurer.measure(weightLabel(grams, weightStep), labelStyle)
        drawText(label, topLeft = Offset(left - label.size.width - 6.dp.toPx(), y - label.size.height / 2f))
    }

    // Time gridlines with their labels below.
    val timeStep = timeStep(viewport.span, max(2, ((right - left) / TIME_LABEL_ROOM.toPx()).toInt()))
    timeTicks(viewport, timeStep).forEach { date ->
        val x = plot.x(date)
        drawLine(Ocean.Border.copy(alpha = 0.5f), Offset(x, top), Offset(x, bottom), hairline)
        val label = measurer.measure(timeLabel(date, timeStep), labelStyle)
        val labelLeft = x - label.size.width / 2f
        if (labelLeft >= 0f && labelLeft + label.size.width <= size.width) {
            drawText(label, topLeft = Offset(labelLeft, bottom + 4.dp.toPx()))
        }
    }

    clipRect(left, top, right, bottom) {
        val todayX = plot.x(today)
        drawLine(Ocean.Mist.copy(alpha = 0.35f), Offset(todayX, top), Offset(todayX, bottom), hairline)
        drawGoal(data, plot)
        drawSeries(data.projection, plot, Ocean.Sky.copy(alpha = 0.7f), 2.dp.toPx(), dashed = true)
        drawDays(data.days, plot, selected)
        drawSeries(visibleTrend(data, viewport), plot, Ocean.Sky, 2.5.dp.toPx(), dashed = false)
    }
}

/** Turns dates and weights into places on the canvas. */
private class Plot(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val viewport: Viewport,
    val range: Extent,
) {
    fun x(epochDay: Double): Float = left + ((epochDay - viewport.start) / viewport.span * (right - left)).toFloat()
    fun x(date: LocalDate): Float = x(date.toEpochDay().toDouble())
    fun y(grams: Double): Float = bottom - ((grams - range.min) / (range.max - range.min) * (bottom - top)).toFloat()

    /** The width of one day on screen. */
    val dayWidth: Float get() = ((right - left) / viewport.span).toFloat()
}

/** The goal: the range as a band, the planned path and the target line, all from their start on. */
private fun DrawScope.drawGoal(data: ChartData, plot: Plot) {
    val goal = data.goal ?: return
    goal.band?.let { band ->
        val x = plot.x(goal.startDate)
        val y = plot.y(band.highGrams.toDouble())
        drawRect(Ocean.Sky.copy(alpha = 0.08f), Offset(x, y), Size(plot.right - x, plot.y(band.lowGrams.toDouble()) - y))
    }
    val color = Ocean.Mist.copy(alpha = 0.8f)
    drawSeries(goal.plannedPath, plot, color, 1.5.dp.toPx(), dashed = true)
    val y = plot.y(goal.targetGrams.toDouble())
    drawLine(
        color, Offset(plot.x(goal.targetFrom), y), Offset(plot.right, y), 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
    )
}

/** The bar from the trend to each day's weigh-ins, and a dot for each weigh-in. */
private fun DrawScope.drawDays(days: List<ChartDay>, plot: Plot, selected: LocalDate) {
    val radius = (plot.dayWidth * 0.3f).coerceIn(1.5.dp.toPx(), 3.5.dp.toPx())
    val barWidth = (radius * 0.7f).coerceAtLeast(1.dp.toPx())
    val first = plot.viewport.firstDate
    val last = plot.viewport.lastDate
    days.forEach { day ->
        if (day.date < first || day.date > last) return@forEach
        val x = plot.x(day.date)
        val picked = day.date == selected
        if (picked) {
            drawLine(Ocean.Sky.copy(alpha = 0.35f), Offset(x, plot.top), Offset(x, plot.bottom), 1.dp.toPx())
        }
        drawLine(
            Ocean.Mist.copy(alpha = if (picked) 0.9f else 0.5f),
            Offset(x, plot.y(day.lowGrams)), Offset(x, plot.y(day.highGrams)), barWidth, cap = StrokeCap.Round,
        )
        day.weighIns.forEach { grams ->
            val center = Offset(x, plot.y(grams.toDouble()))
            drawCircle(Ocean.Ice, if (picked) radius * 1.4f else radius, center)
            if (picked) drawCircle(Ocean.Sky, radius * 1.4f, center, style = Stroke(1.5.dp.toPx()))
        }
    }
}

/** The trend points that are on screen, with one more on each side so the line runs off the edges. */
private fun visibleTrend(data: ChartData, viewport: Viewport): List<ChartPoint> {
    val trend = data.trend
    val first = trend.indexOfFirst { it.date >= viewport.firstDate }.let { if (it < 0) trend.size else it }
    val last = trend.indexOfLast { it.date <= viewport.lastDate }
    if (last < 0) return trend.takeLast(1)
    return trend.subList((first - 1).coerceAtLeast(0), (last + 2).coerceAtMost(trend.size))
}

private fun DrawScope.drawSeries(points: List<ChartPoint>, plot: Plot, color: Color, width: Float, dashed: Boolean) {
    if (points.size < 2) return
    val path = Path()
    points.forEachIndexed { i, point ->
        val x = plot.x(point.date)
        val y = plot.y(point.grams)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    val effect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())) else null
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, pathEffect = effect))
}

/** Whole kilograms once the gridlines are a kilogram or more apart, else one decimal. */
private fun weightLabel(grams: Int, step: Int): String =
    if (step >= 1_000) (grams / 1_000).toString() else Formats.kg(grams)

/** Days and weeks as "3 Dec", months by name with the year at January, years by number. */
private fun timeLabel(date: LocalDate, step: TimeStep): String = when (step.unit) {
    TimeUnit.DAY, TimeUnit.WEEK -> Formats.shortDate(date)
    TimeUnit.MONTH -> if (date.monthValue == 1) date.year.toString() else Formats.shortMonth(date)
    TimeUnit.YEAR -> date.year.toString()
}
