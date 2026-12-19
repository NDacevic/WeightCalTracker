package dev.nebojsadacevic.weightcaltracker.ui.chart

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.CalorieBar
import dev.nebojsadacevic.weightcaltracker.domain.ChartData
import dev.nebojsadacevic.weightcaltracker.domain.ChartDay
import dev.nebojsadacevic.weightcaltracker.domain.ChartPoint
import dev.nebojsadacevic.weightcaltracker.domain.Extent
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

// Room around the plot for the axis labels.
internal val PLOT_LEFT = 40.dp
internal val PLOT_RIGHT = 12.dp
private val PLOT_TOP = 8.dp
private val PLOT_BOTTOM = 22.dp
// The weight chart's bottom when the calorie chart below it carries the dates.
private val PLOT_BOTTOM_PLAIN = 4.dp

/** The weight chart's share of the height when the calorie chart is shown below it. */
private const val WEIGHT_SHARE = 0.65f
private const val CALORIE_SHARE = 1f - WEIGHT_SHARE

/** How much room a label needs, which decides how many gridlines fit. */
private val TIME_LABEL_ROOM = 64.dp
private val WEIGHT_LABEL_ROOM = 36.dp
private val CALORIE_LABEL_ROOM = 28.dp

/**
 * The weight chart (PLAN 8.5): the trend weight as the main line, and on each weighed day a
 * bar from it to that day's weigh-ins with a dot for each. Also the projection and the goal.
 * Below it, once calories have been logged, a bar for each day's calories and the target,
 * on the same time axis.
 *
 * A drag on either chart moves both in time; on the weight chart it moves the weights up
 * and down too, and they stay where they are put, so the chart only ever moves with the
 * finger. A pinch zooms time as the fingers spread sideways and the weights as they spread
 * up and down. When the weight line is wholly above or below the plot, an arrow at that edge
 * points to it and fits the weights to what is shown; a double tap and the range buttons do
 * that too. The calorie axis fits the days shown once the chart is at rest. A tap picks the
 * nearest weighed day for the readout above the charts. The range buttons slide the charts
 * to the last month, three months, year or everything; they open on three months. The charts
 * share whatever height [modifier] gives, which must be bounded; the range buttons and
 * readout keep [sidePadding] from the edges, while the charts run edge to edge. [data] must
 * have a weighed day.
 */
@Composable
fun WeightChart(data: ChartData, today: LocalDate, modifier: Modifier = Modifier, sidePadding: Dp = 16.dp) {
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

    val all = data.weightExtent(LocalDate.MIN, LocalDate.MAX) ?: Extent(0.0, 0.0)
    val limits = WeightLimits.of(all)
    // The weights that fit what [window] shows.
    fun fit(window: Viewport): Extent =
        weightRange(data.weightExtent(window.firstDate, window.lastDate) ?: all).within(limits)
    // Null until the weights are first moved, so they fit the opening window.
    var placed by remember { mutableStateOf<Extent?>(null) }
    val weights = placed ?: fit(viewport)
    // Where the chart last came to rest, which the calorie axis fits; null until it moves.
    var rested by remember { mutableStateOf<Viewport?>(null) }
    val withCalories = data.calories.isNotEmpty()
    val calorieWindow = rested ?: viewport
    val calorieTop by animateFloatAsState(
        calorieTop(data.calorieMax(calorieWindow.firstDate, calorieWindow.lastDate)).toFloat(),
        label = "calorie top",
    )
    val outside = lineOutside(data.weightExtent(viewport.firstDate, viewport.lastDate, includeGoal = false), weights)

    val readout = selected?.let { date -> data.days.firstOrNull { it.date == date } } ?: data.days.last()
    val currentViewport by rememberUpdatedState(viewport)
    val currentBounds by rememberUpdatedState(bounds)
    val currentDays by rememberUpdatedState(data.days)
    val currentWeights by rememberUpdatedState(weights)
    val currentLimits by rememberUpdatedState(limits)
    val currentFit by rememberUpdatedState(::fit)
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = Ocean.Mist)
    val firstShown = Formats.shortDate(viewport.firstWholeDate)
    val lastShown = Formats.shortDate(viewport.lastWholeDate)
    val description = stringResource(R.string.weight_chart_window, firstShown, lastShown)
    val calorieDescription = stringResource(R.string.calorie_chart_window, firstShown, lastShown)

    // Slides the chart to [to] in time, with the weights fitting it, and leaves it at rest there.
    fun slideTo(to: Viewport) {
        val from = currentViewport
        val fromWeights = currentWeights
        val toWeights = currentFit(to)
        if (rested == null) rested = from
        slide.value?.cancel()
        slide.value = scope.launch {
            animate(0f, 1f, animationSpec = tween(350)) { fraction, _ ->
                moved = from.towards(to, fraction)
                placed = fromWeights.towards(toWeights, fraction)
            }
            moved = to
            placed = toWeights
            rested = to
        }
    }

    // Shared by both charts, so either one moves, zooms and picks a day for both.
    val target = ChartGestureTarget(
        viewport = { currentViewport },
        bounds = { currentBounds },
        days = { currentDays },
        scope = scope,
        slide = slide,
        onMove = { moved = it },
        onMovedByHand = {
            picked = null
            if (rested == null) rested = currentViewport
        },
        onPick = { selected = it },
        onFit = { slideTo(currentViewport) },
        onRest = { rested = currentViewport },
    )
    val weightGestures = WeightGestureTarget(
        shown = { currentWeights },
        limits = { currentLimits },
        plotTop = PLOT_TOP,
        plotBottom = if (withCalories) PLOT_BOTTOM_PLAIN else PLOT_BOTTOM,
        onMove = { placed = it },
    )

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RangeSelector(picked, Modifier.padding(horizontal = sidePadding)) { option ->
            picked = option
            slideTo(Viewport.of(option, today, bounds))
        }
        Readout(
            readout, data.calories.firstOrNull { it.date == readout.date },
            Modifier.padding(horizontal = sidePadding),
        )
        Column(Modifier.fillMaxWidth().weight(1f)) {
            Box(Modifier.fillMaxWidth().weight(if (withCalories) WEIGHT_SHARE else 1f)) {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .testTag("weight chart")
                        .semantics { contentDescription = description }
                        .chartGestures(target, weightGestures),
                ) {
                    drawChart(data, today, viewport, weights, readout.date, !withCalories, measurer, labelStyle)
                }
                if (outside != LineOutside.NONE) {
                    FindLineButton(
                        up = outside == LineOutside.ABOVE,
                        modifier = Modifier
                            .align(if (outside == LineOutside.ABOVE) Alignment.TopCenter else Alignment.BottomCenter)
                            .padding(
                                start = PLOT_LEFT - PLOT_RIGHT,
                                top = PLOT_TOP + 8.dp,
                                bottom = weightGestures.plotBottom + 8.dp,
                            ),
                    ) { slideTo(viewport) }
                }
            }
            if (withCalories) {
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .weight(CALORIE_SHARE)
                        .testTag("calorie chart")
                        .semantics { contentDescription = calorieDescription }
                        .chartGestures(target),
                ) {
                    val kcal = Extent(0.0, calorieTop.toDouble())
                    drawCalories(data, today, viewport, kcal, readout.date, measurer, labelStyle)
                }
            }
        }
    }
}

/** A round arrow pointing [up] or down to the weight line when it is off the plot; a tap brings it back. */
@Composable
private fun FindLineButton(up: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Ocean.Elevated)
            .border(Hairline, CircleShape)
            .clickable(onClickLabel = stringResource(R.string.show_weight_line), role = Role.Button, onClick = onClick)
            .testTag("find weight line"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_arrow_back),
            contentDescription = stringResource(if (up) R.string.weight_line_above else R.string.weight_line_below),
            tint = Ocean.Sky,
            modifier = Modifier.size(20.dp).rotate(if (up) 90f else -90f),
        )
    }
}

/** The range buttons: 1M, 3M, 1Y and All, with [selected] lit, or none once the chart was moved. */
@Composable
private fun RangeSelector(selected: ChartRange?, modifier: Modifier, onSelect: (ChartRange) -> Unit) {
    Row(
        modifier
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

/** The picked day: its date, the trend that day, each weigh-in and the calories, if logged. */
@Composable
private fun Readout(day: ChartDay, calories: CalorieBar?, modifier: Modifier) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(Formats.date(day.date), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                uiText(R.string.chart_trend, Formats.kg(day.trendGrams.roundToInt())).resolve(),
                style = MaterialTheme.typography.titleMedium,
                color = Ocean.Sky,
                modifier = Modifier.testTag("chart readout trend"),
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                uiText(R.string.kg_value, day.weighIns.joinToString(" · ") { Formats.kg(it) }).resolve(),
                style = MaterialTheme.typography.bodyMedium,
                color = Ocean.Mist,
                modifier = Modifier.weight(1f).testTag("chart readout weigh-ins"),
            )
            if (calories != null) {
                Text(
                    Formats.kcal(calories.kcal, calories.guess).resolve(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ocean.Mist,
                    modifier = Modifier.testTag("chart readout kcal"),
                )
            }
        }
    }
}

private fun DrawScope.drawChart(
    data: ChartData,
    today: LocalDate,
    viewport: Viewport,
    range: Extent,
    selected: LocalDate,
    timeLabels: Boolean,
    measurer: TextMeasurer,
    labelStyle: TextStyle,
) {
    val left = PLOT_LEFT.toPx()
    val top = PLOT_TOP.toPx()
    val right = size.width - PLOT_RIGHT.toPx()
    val bottom = size.height - (if (timeLabels) PLOT_BOTTOM else PLOT_BOTTOM_PLAIN).toPx()
    if (right <= left || bottom <= top || range.max <= range.min) return
    val plot = Plot(left, top, right, bottom, viewport, range)
    val hairline = 1.dp.toPx()

    // Weight gridlines with their labels on the left.
    val weightStep = weightStep(range, max(2, ((bottom - top) / WEIGHT_LABEL_ROOM.toPx()).toInt()))
    gridTicks(range, weightStep).forEach { grams ->
        val y = plot.y(grams.toDouble())
        drawLine(Ocean.Border, Offset(left, y), Offset(right, y), hairline)
        val label = measurer.measure(weightLabel(grams, weightStep), labelStyle)
        drawText(label, topLeft = Offset(left - label.size.width - 6.dp.toPx(), y - label.size.height / 2f))
    }

    drawTimeAxis(plot, timeLabels, measurer, labelStyle)

    clipRect(left, top, right, bottom) {
        drawToday(plot, today)
        drawGoal(data, plot)
        drawSeries(data.projection, plot, Ocean.Sky.copy(alpha = 0.7f), 2.dp.toPx(), dashed = true)
        drawDays(data.days, plot, selected)
        drawSeries(visibleTrend(data, viewport), plot, Ocean.Sky, 2.5.dp.toPx(), dashed = false)
    }
}

/**
 * The calorie chart below the weight chart: a bar for each day's calories, today's paler as
 * the day is not over, and the target as a dashed line. [range] runs from zero.
 */
private fun DrawScope.drawCalories(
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

    // Calorie gridlines with their labels on the left.
    val step = calorieStep(range.max, max(2, ((bottom - top) / CALORIE_LABEL_ROOM.toPx()).toInt()))
    gridTicks(range, step).forEach { kcal ->
        val y = plot.y(kcal.toDouble())
        drawLine(Ocean.Border, Offset(left, y), Offset(right, y), hairline)
        val label = measurer.measure(kcal.toString(), labelStyle)
        drawText(label, topLeft = Offset(left - label.size.width - 6.dp.toPx(), y - label.size.height / 2f))
    }

    drawTimeAxis(plot, labels = true, measurer, labelStyle)

    clipRect(left, top, right, bottom) {
        drawToday(plot, today)
        val x = plot.x(selected)
        drawLine(Ocean.Sky.copy(alpha = 0.35f), Offset(x, top), Offset(x, bottom), hairline)
        drawCalorieBars(data.calories, data.calorieAverageFrom, plot)
        data.calorieTargetKcal?.let { target ->
            val y = plot.y(target.toDouble())
            drawLine(
                Ocean.Mist.copy(alpha = 0.8f), Offset(left, y), Offset(right, y), 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
            )
        }
    }
}

/**
 * One bar a day from zero up to its calories: sky blue, like the trend line, for the days
 * in the calorie average from [averageFrom] on, and a dimmer blue for the days before.
 * Today's is paler, as the day is not over. A day whose calories are a guess has a wave
 * across its top, like the ~ in front of its number.
 */
private fun DrawScope.drawCalorieBars(bars: List<CalorieBar>, averageFrom: LocalDate?, plot: Plot) {
    val width = (plot.dayWidth * 0.6f).coerceIn(1.dp.toPx(), 14.dp.toPx())
    val corner = CornerRadius(minOf(width / 2, 3.dp.toPx()))
    val first = plot.viewport.firstDate
    val last = plot.viewport.lastDate
    bars.forEach { bar ->
        if (bar.date < first || bar.date > last || bar.kcal <= 0) return@forEach
        val x = plot.x(bar.date)
        val y = plot.y(bar.kcal.toDouble())
        val inAverage = averageFrom != null && bar.date >= averageFrom
        val color = (if (inAverage) Ocean.Sky else Ocean.CobaltSoft)
            .copy(alpha = if (bar.partial) 0.45f else if (inAverage) 0.9f else 0.55f)
        val wave = (width * 0.15f).coerceAtMost(2.dp.toPx())
        if (bar.guess && plot.bottom - y > 4 * wave + corner.y) {
            drawPath(wavyBar(x - width / 2, y, width, plot.bottom, wave, corner.x), color)
        } else {
            drawRoundRect(color, Offset(x - width / 2, y), Size(width, plot.bottom - y), corner)
        }
    }
}

/**
 * A bar from [left] and [top], [width] wide, down to [bottom], with rounded bottom corners
 * and one wave across its top whose crest is at [top] and whose trough is [wave] × 2 below it.
 */
private fun wavyBar(left: Float, top: Float, width: Float, bottom: Float, wave: Float, corner: Float): Path {
    val middle = top + wave
    // A cubic with its handles this far out has its crest and trough [wave] from the middle.
    val handle = wave / 0.2887f
    val right = left + width
    return Path().apply {
        moveTo(left, middle)
        cubicTo(left + width * 0.36f, middle - handle, left + width * 0.64f, middle + handle, right, middle)
        lineTo(right, bottom - corner)
        quadraticTo(right, bottom, right - corner, bottom)
        lineTo(left + corner, bottom)
        quadraticTo(left, bottom, left, bottom - corner)
        close()
    }
}

/** The time gridlines, and their labels below the plot when [labels] is true. */
private fun DrawScope.drawTimeAxis(plot: Plot, labels: Boolean, measurer: TextMeasurer, labelStyle: TextStyle) {
    val step = timeStep(plot.viewport.span, max(2, ((plot.right - plot.left) / TIME_LABEL_ROOM.toPx()).toInt()))
    timeTicks(plot.viewport, step).forEach { date ->
        val x = plot.x(date)
        drawLine(Ocean.Border.copy(alpha = 0.5f), Offset(x, plot.top), Offset(x, plot.bottom), 1.dp.toPx())
        if (!labels) return@forEach
        val label = measurer.measure(timeLabel(date, step), labelStyle)
        val labelLeft = x - label.size.width / 2f
        if (labelLeft >= 0f && labelLeft + label.size.width <= size.width) {
            drawText(label, topLeft = Offset(labelLeft, plot.bottom + 4.dp.toPx()))
        }
    }
}

/** A faint line through today. */
private fun DrawScope.drawToday(plot: Plot, today: LocalDate) {
    val x = plot.x(today)
    drawLine(Ocean.Mist.copy(alpha = 0.35f), Offset(x, plot.top), Offset(x, plot.bottom), 1.dp.toPx())
}

/** Turns dates and weights or calories into places on the canvas. */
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

/**
 * The bar from the trend to each day's weigh-ins, and a dot for each weigh-in. They fade
 * in as the chart is zoomed in ([dayDetailAlpha]); the picked day always shows.
 */
private fun DrawScope.drawDays(days: List<ChartDay>, plot: Plot, selected: LocalDate) {
    val radius = (plot.dayWidth * 0.3f).coerceIn(1.5.dp.toPx(), 3.5.dp.toPx())
    val barWidth = (radius * 0.7f).coerceAtLeast(1.dp.toPx())
    val detail = dayDetailAlpha(plot.dayWidth.toDp().value)
    val first = plot.viewport.firstDate
    val last = plot.viewport.lastDate
    days.forEach { day ->
        if (day.date < first || day.date > last) return@forEach
        val picked = day.date == selected
        val alpha = if (picked) 1f else detail
        if (alpha <= 0f) return@forEach
        val x = plot.x(day.date)
        if (picked) {
            drawLine(Ocean.Sky.copy(alpha = 0.35f), Offset(x, plot.top), Offset(x, plot.bottom), 1.dp.toPx())
        }
        drawLine(
            Ocean.Mist.copy(alpha = if (picked) 0.9f else 0.5f * alpha),
            Offset(x, plot.y(day.lowGrams)), Offset(x, plot.y(day.highGrams)), barWidth, cap = StrokeCap.Round,
        )
        day.weighIns.forEach { grams ->
            val center = Offset(x, plot.y(grams.toDouble()))
            drawCircle(Ocean.Ice.copy(alpha = alpha), if (picked) radius * 1.4f else radius, center)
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
