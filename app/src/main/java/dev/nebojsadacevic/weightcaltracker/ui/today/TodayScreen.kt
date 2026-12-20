package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import dev.nebojsadacevic.weightcaltracker.domain.Burn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.CalorieSummary
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailure
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.TrendChange
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.UiText
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.components.OceanCard
import dev.nebojsadacevic.weightcaltracker.ui.components.Pill
import dev.nebojsadacevic.weightcaltracker.ui.components.TrendArrow
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import dev.nebojsadacevic.weightcaltracker.ui.uiPlural
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import java.time.LocalDate

/** Home's cards are a little tighter than elsewhere, so that all of them fit on a phone. */
private val CARD_PADDING = 16.dp
private val CARD_SPACING = 12.dp

/**
 * Today (the Home tab): calories on a cobalt card at the top, weight and the goal below.
 * The date sits in the top bar. Every card is tapped as a whole.
 */
@Composable
fun TodayScreen(
    state: TodayUiState,
    onAddWeight: () -> Unit,
    onShowWeighIns: () -> Unit,
    onAddCalories: () -> Unit,
    onShowCalories: () -> Unit,
    onShowGoal: () -> Unit,
    onShowSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        state.backupFailure?.let { BackupWarning(it, state.today, onShowSettings) }
        CaloriesCard(state.day, state.calories, (state.burn as? Burn.Estimated)?.estimate?.kcal, state.dietBreak, onAddCalories, onShowCalories)
        WeightCard(state, onAddWeight, onShowWeighIns)
        state.goal?.let { GoalCard(it, state.today, onShowGoal) }
    }
}

/** Says the daily backup failed and why, until one works (PLAN 7.3); a tap opens Settings. */
@Composable
private fun BackupWarning(failure: BackupFailure, today: LocalDate, onShowSettings: () -> Unit) {
    OceanCard(
        modifier = Modifier.testTag("backup warning"),
        padding = CARD_PADDING,
        spacing = 4.dp,
        color = Ocean.RoseSoft,
        border = BorderStroke(1.dp, Ocean.Rose),
        onClick = onShowSettings,
        onClickLabel = stringResource(R.string.open_settings),
    ) {
        Text(stringResource(R.string.daily_backup_failed), style = OceanType.LabelMedium, color = Ocean.Rose)
        Text(Formats.backupFailed(failure, today).resolve(), style = OceanType.LabelSmall, color = Ocean.Ice)
    }
}

@Composable
private fun CaloriesCard(
    day: DaySummary?,
    calories: CalorieSummary,
    burnKcal: Int?,
    dietBreak: Boolean,
    onAdd: () -> Unit,
    onShowDay: () -> Unit,
) {
    val total = day?.totalKcal
    val progress = calorieProgress(total ?: 0, calories)
    OceanCard(
        padding = CARD_PADDING,
        spacing = CARD_SPACING,
        color = Ocean.Cobalt,
        border = null,
        // The first entry of the day is added at once; after that the card opens the list.
        onClick = if (total != null) onShowDay else onAdd,
        onClickLabel = stringResource(if (total != null) R.string.show_entries else R.string.add_entry),
        modifier = Modifier.testTag("calories card"),
    ) {
        CardHeader(R.drawable.ic_fire, stringResource(R.string.calories), Ocean.SkySoft) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // The target is the diet break's while it runs.
                if (dietBreak) {
                    Pill(
                        stringResource(R.string.diet_break_flag),
                        container = Ocean.EmeraldSoft,
                        content = Ocean.Emerald,
                        modifier = Modifier.testTag("diet break flag"),
                        horizontalPadding = 10.dp,
                        verticalPadding = 2.dp,
                    )
                }
                Formats.averageKcal(calories.average, calories.withToday)?.let {
                    Text(it.resolve(), style = OceanType.LabelSmall, color = Ocean.SkySoft)
                }
            }
        }
        // The estimated burn rests on the line below, the figure stays level with the ring.
        // Without a ring it goes under the figure.
        val burn: (@Composable (Modifier) -> Unit)? = burnKcal?.let { kcal ->
            { modifier ->
                Text(
                    stringResource(R.string.estimated_burn_short, kcal),
                    style = OceanType.LabelSmall,
                    color = Ocean.SkySoft,
                    modifier = modifier.testTag("estimated burn"),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                Column(Modifier.align(Alignment.CenterStart)) {
                    if (total != null) {
                        HeroValue(Formats.kcal(total, day.guessed).resolve(), Ocean.SkySoft)
                    } else {
                        NotLogged(Ocean.SkySoft)
                    }
                    if (progress == null) burn?.invoke(Modifier)
                }
                if (progress != null) burn?.invoke(Modifier.align(Alignment.BottomStart))
            }
            progress?.let { ProgressRing(it) }
        }
        Footer(Ocean.CobaltSoft) {
            Pill(
                text = if (total != null) {
                    uiPlural(R.plurals.entries, day.calories.size).resolve()
                } else {
                    stringResource(R.string.tap_to_log)
                },
                container = Ocean.Ice,
                content = Ocean.Cobalt,
                chevron = true,
            )
            // What to eat today when a target is set; otherwise how today compares with the average.
            val need = calories.need
            val average = calories.average
            when {
                need != null -> FooterText(Formats.calorieNeed(need), Ocean.SkySoft, Modifier.testTag("calorie need"))
                total != null && average != null -> FooterText(Formats.kcalFromAverage(total, average), Ocean.SkySoft)
            }
        }
    }
}

@Composable
private fun WeightCard(state: TodayUiState, onAdd: () -> Unit, onShowWeighIns: () -> Unit) {
    val weighIns = state.day?.weighIns.orEmpty()
    val average = state.day?.averageGrams
    OceanCard(
        padding = CARD_PADDING,
        spacing = CARD_SPACING,
        // The first weigh-in of the day is added at once; after that the card opens the list.
        onClick = if (average != null) onShowWeighIns else onAdd,
        onClickLabel = stringResource(if (average != null) R.string.show_weigh_ins else R.string.add_weigh_in),
        modifier = Modifier.testTag("weight card"),
    ) {
        CardHeader(R.drawable.ic_monitor_weight, stringResource(R.string.weight), Ocean.Sky) {
            state.trend?.let { TrendPill(it) }
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.weight(1f)) {
                if (average != null) HeroValue(Formats.kgText(average).resolve(), Ocean.Mist) else NotLogged(Ocean.Mist)
            }
            Sparkline(state.recentWeights)
        }
        Footer(Ocean.Border) {
            Pill(
                text = if (average != null) {
                    uiPlural(R.plurals.weigh_ins, weighIns.size).resolve()
                } else {
                    stringResource(R.string.tap_to_log)
                },
                container = Ocean.Elevated,
                content = Ocean.Sky,
                border = Hairline,
                chevron = true,
            )
            val latest = weighIns.maxByOrNull { it.measuredAt }
            val previous = state.lastWeighed?.averageGrams
            when {
                latest != null -> FooterText(uiText(R.string.latest_weigh_in, Formats.time(latest.measuredAt)), Ocean.Mist)
                previous != null -> FooterText(Formats.lastWeight(previous, state.lastWeighed.date, state.today), Ocean.Mist)
            }
        }
    }
}

/** The goal's target weight after a target icon, plain on the card without a pill. */
@Composable
private fun TargetWeight(grams: Int) {
    val description = uiText(R.string.goal_target_weight, Formats.kg(grams)).resolve()
    Row(
        Modifier
            .testTag("goal target weight")
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(painterResource(R.drawable.ic_target), null, Modifier.size(16.dp), tint = Ocean.Sky)
        Text(Formats.kgText(grams).resolve(), style = OceanType.LabelSmall, color = Ocean.Sky)
    }
}

/** Which way the trend weight is heading, and by how much, in a tinted pill. */
@Composable
private fun TrendPill(trend: TrendChange) {
    Pill(
        text = Formats.trend(trend).resolve(),
        container = Ocean.CyanSoft,
        content = Ocean.Sky,
        horizontalPadding = 12.dp,
        verticalPadding = 4.dp,
        modifier = Modifier.semantics(mergeDescendants = true) {},
        leading = { TrendArrow(trend, tint = Ocean.Sky, size = 16.dp) },
    )
}

/** The active goal: how far to go, when it is reached, and how it is going. Opens Details. */
@Composable
private fun GoalCard(progress: GoalProgress, today: LocalDate, onShow: () -> Unit) {
    val distance = Formats.goalDistance(progress)
    OceanCard(
        padding = CARD_PADDING,
        spacing = CARD_SPACING,
        color = Ocean.Elevated,
        onClick = onShow,
        onClickLabel = stringResource(R.string.show_goal),
        modifier = Modifier.testTag("goal card"),
    ) {
        // The target weight sits on the title line, as the other cards' summaries do.
        CardHeader(R.drawable.ic_flag, stringResource(R.string.goal), Ocean.Sky) {
            TargetWeight(progress.goal.targetGrams)
        }
        // How far to go is as big as the weight on the Weight card.
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.weight(1f)) { HeroValue(distance.resolve(), Ocean.Mist) }
            PaceBadge(progress, today)
        }
        Footer(Ocean.Border) {
            FooterText(Formats.goalSummary(progress), Ocean.Mist, end = false)
            // How it is going, unless the badge already says it in place of the weeks.
            if (Formats.goalEstimate(progress) != null) {
                FooterText(Formats.goalStatusText(progress), Ocean.Mist)
            }
        }
    }
}

/**
 * About how long until the goal is reached, or why that cannot be said, over the weekly rate.
 * Left out when neither is known.
 */
@Composable
private fun PaceBadge(progress: GoalProgress, today: LocalDate) {
    val headline = Formats.paceHeadline(progress, today)
    val rate = Formats.displayedRate(progress)
    if (headline == null && rate == null) return
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Ocean.CyanSoft)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.End,
    ) {
        headline?.let {
            Text(it.resolve(), style = OceanType.LabelMedium.copy(fontFamily = Headline), color = Ocean.Sky)
        }
        rate?.let { Text(Formats.weeklyRate(it).resolve(), style = OceanType.LabelSmall, color = Ocean.Mist) }
    }
}

/** A card's icon and name on the left, with [end] on the right. */
@Composable
private fun CardHeader(@DrawableRes icon: Int, title: String, color: Color, end: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
        Box(Modifier.weight(1f)) { CardTitle(icon, title, color) }
        end()
    }
}

@Composable
private fun CardTitle(@DrawableRes icon: Int, title: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(painterResource(icon), null, Modifier.size(16.dp), tint = color)
        Text(title, style = OceanType.LabelMedium, color = color)
    }
}

/** A big figure with its unit after it, smaller and quieter: "500 kcal", "98.0 kg". */
@Composable
private fun HeroValue(text: String, unitColor: Color) {
    // One text, so that the figure and its unit are read, and found, together.
    val split = text.lastIndexOf(' ')
    val styled = buildAnnotatedString {
        if (split < 0) {
            append(text)
        } else {
            append(text.substring(0, split))
            withStyle(OceanType.TitleLarge.toSpanStyle().merge(SpanStyle(color = unitColor))) {
                append(text.substring(split))
            }
        }
    }
    Text(styled, style = OceanType.DisplayHero, color = Ocean.Ice)
}

/** "Not logged" where the figure goes, which screen readers read as "Not logged today". */
@Composable
private fun NotLogged(color: Color) {
    val description = stringResource(R.string.not_logged_today)
    Text(
        stringResource(R.string.not_logged),
        style = OceanType.TitleLarge,
        color = color,
        modifier = Modifier
            .padding(vertical = 6.dp)
            .clearAndSetSemantics { contentDescription = description },
    )
}

/**
 * How far today's calories have come, as a ring: light up to 100 %, then a second, red lap
 * past the target. Inside, the percentage over a thin line over what it is measured against.
 */
@Composable
private fun ProgressRing(progress: CalorieProgress) {
    val description = progress.label.resolve()
    Box(
        Modifier
            .size(RING_SIZE)
            .testTag("calorie ring")
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = RING_STROKE.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawCircle(Ocean.CobaltSoft, radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
            listOf(progress.fraction to Ocean.Ice, progress.overFraction to Ocean.Over).forEach { (fraction, color) ->
                if (fraction > 0f) {
                    drawArc(
                        color, startAngle = -90f, sweepAngle = 360f * fraction, useCenter = false,
                        topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(R.string.percent_value_tight, progress.percent),
                style = OceanType.LabelMedium.copy(fontFamily = Headline, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 22.sp),
                color = Ocean.Ice,
            )
            HorizontalDivider(Modifier.width(44.dp).padding(vertical = 3.dp), thickness = 1.dp, color = Ocean.SkySoft.copy(alpha = 0.6f))
            Text(
                stringResource(R.string.kcal_value, progress.referenceKcal),
                style = OceanType.LabelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = Ocean.SkySoft,
            )
        }
    }
}

private val RING_SIZE = 88.dp
private val RING_STROKE = 8.dp

/** The bottom of a card, under a divider: a pill or detail on the left, a detail on the right. */
@Composable
private fun Footer(dividerColor: Color, content: @Composable RowScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(thickness = 1.dp, color = dividerColor)
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            content = content,
        )
    }
}

/** A detail in a footer. The one on the right keeps a gap to the left part and lines up at the end. */
@Composable
private fun FooterText(text: UiText, color: Color, modifier: Modifier = Modifier, end: Boolean = true) {
    Text(
        text.resolve(),
        style = OceanType.LabelSmall,
        color = color,
        textAlign = if (end) TextAlign.End else TextAlign.Start,
        modifier = if (end) modifier.padding(start = 12.dp) else modifier,
    )
}

/**
 * The last weighed days as a line with a soft fill under it, ending in a dot. Decorative:
 * the trend pill says the same in words. Needs at least two days.
 */
@Composable
private fun Sparkline(grams: List<Int>) {
    if (grams.size < 2) return
    Canvas(Modifier.size(112.dp, 40.dp).clearAndSetSemantics {}) {
        val inset = 4.dp.toPx()
        val low = grams.min()
        val span = (grams.max() - low).toFloat()
        val width = size.width - 2 * inset
        val height = size.height - 2 * inset
        val points = grams.mapIndexed { i, value ->
            val y = if (span == 0f) 0.5f else 1f - (value - low) / span
            Offset(inset + width * i / (grams.size - 1), inset + height * y)
        }
        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(
            area,
            Brush.verticalGradient(listOf(Ocean.Sky.copy(alpha = 0.28f), Ocean.Sky.copy(alpha = 0f))),
        )
        drawPath(
            line,
            Ocean.Sky,
            style = Stroke(width = 2.25.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(Ocean.Sky, radius = 3.5.dp.toPx(), center = points.last())
    }
}
