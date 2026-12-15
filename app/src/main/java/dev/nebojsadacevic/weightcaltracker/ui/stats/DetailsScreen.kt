package dev.nebojsadacevic.weightcaltracker.ui.stats

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.Burn
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.goalIntake
import dev.nebojsadacevic.weightcaltracker.domain.Projection
import dev.nebojsadacevic.weightcaltracker.domain.RateStatus
import dev.nebojsadacevic.weightcaltracker.domain.TrendChange
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.UiText
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.components.OceanCard
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalUiState
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import dev.nebojsadacevic.weightcaltracker.ui.uiPlural
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import java.time.LocalDate

// The type of the Details design (details_screen_ui_spec_coding_agent.md, section 3).
private val DisplayHero = OceanType.DisplayHero.copy(fontSize = 36.sp, lineHeight = 38.sp)
private val MetricMedium = OceanType.TitleLarge.copy(lineHeight = 28.sp)
private val LabelMedium = OceanType.LabelMedium
private val ValueMedium = OceanType.LabelMedium.copy(fontFamily = Headline)
private val LabelSmall = OceanType.LabelSmall

/**
 * The figures behind the charts (details_screen_ui_spec_coding_agent.md), opened from the
 * Graph top bar and from Home's goal card. Four cards, the most useful first: the goal and
 * its pace (or the pace alone without a goal), the calorie average against the target, the
 * trend weight with its change, and the averages. How each is worked out sits behind an
 * (i) button. [goal] is null while it loads.
 */
@Composable
fun StatisticsDetailsScreen(state: StatisticsUiState, goal: GoalUiState?, modifier: Modifier = Modifier) {
    // Which explanation is open, if any.
    var info by rememberSaveable { mutableStateOf<Info?>(null) }
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 40.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val progress = goal?.progress
        val active = goal?.active
        when {
            active != null -> GoalPaceCard(state, progress, active.startDate) {
                info = if (active.type == GoalType.MAINTAIN) Info.GOAL_MAINTAIN else Info.GOAL
            }
            state.summary.rate != null -> PaceCard(state) { info = Info.PACE }
        }
        CalorieAverageCard(state, active) { info = Info.CALORIES }
        TrendWeightCard(state) { info = Info.TREND }
        AveragesCard(state) { info = Info.AVERAGES }
    }
    info?.let { InfoSheet(it) { info = null } }
}

/** The explanations behind the (i) buttons: the card's name and the paragraphs about it. */
private enum class Info(@StringRes val title: Int, @StringRes vararg val paragraphs: Int) {
    GOAL(R.string.goal_and_pace, R.string.info_goal_pace, R.string.info_goal_progress, R.string.info_rate),
    GOAL_MAINTAIN(R.string.goal_and_pace, R.string.info_goal_maintain, R.string.info_rate),
    PACE(R.string.pace, R.string.info_rate),
    CALORIES(R.string.calorie_average, R.string.info_calorie_average, R.string.info_calorie_target, R.string.info_burn),
    TREND(R.string.trend_weight, R.string.info_trend_weight, R.string.info_trend_change),
    AVERAGES(R.string.averages, R.string.info_averages),
}

/** An explanation, sliding up from the bottom of the screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoSheet(info: Info, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Ocean.Surface, contentColor = Ocean.Ice) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp)
                .testTag("info sheet"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(info.title),
                style = OceanType.TitleLarge.copy(fontSize = 20.sp),
                modifier = Modifier.semantics { heading() },
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                info.paragraphs.forEach {
                    Text(stringResource(it), style = OceanType.LabelMedium.copy(lineHeight = 20.sp), color = Ocean.Mist)
                }
            }
        }
    }
}

// ---- Goal & Pace ----

/**
 * The active goal: how it is going with the current rate, how far along it is, where the
 * weight started and is now, when the plan reaches the target, and the projections.
 * [progress] is null until there is a weigh-in.
 */
@Composable
private fun GoalPaceCard(
    state: StatisticsUiState,
    progress: GoalProgress?,
    since: LocalDate,
    onInfo: () -> Unit,
) {
    DetailsCard(Ocean.Elevated, Modifier.testTag("goal progress")) {
        CardHeader(R.drawable.ic_flag, stringResource(R.string.goal_and_pace), InfoAction(R.string.about_goal_and_pace, onInfo)) {
            progress?.let { PacePill(Formats.goalStatusText(it), offPace(it), Modifier.testTag("goal status")) }
        }
        val goal = progress?.goal
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            goal?.let {
                Text(Formats.goal(it).resolve(), style = MetricMedium, color = Ocean.Ice, modifier = Modifier.weight(1f))
            }
            Text(
                stringResource(R.string.since, Formats.dateWithoutWeekday(since)),
                style = LabelSmall,
                color = Ocean.Mist,
                modifier = Modifier.padding(bottom = 3.dp),
            )
        }
        when (progress) {
            null -> Text(stringResource(R.string.log_a_weigh_in), style = LabelSmall, color = Ocean.Mist)
            is GoalProgress.Directional -> {
                val p = progress.progress
                GoalProgressBar(p.doneGrams, p.remainingGrams)
                Tiles(
                    R.string.started_now, uiText(R.string.started_now_value, Formats.kg(p.startGrams), Formats.kg(p.trendGrams)),
                    R.string.planned_target, p.dateAsPlanned?.let { UiText.Raw(Formats.dateWithoutWeekday(it)) } ?: uiText(R.string.no_estimate),
                )
            }
            is GoalProgress.Maintain -> {
                val p = progress.progress
                Tiles(
                    R.string.trend_weight_now, Formats.kgText(p.trendGrams),
                    R.string.from_the_target, Formats.signedKg(p.offTargetGrams),
                )
                if (p.headingOut) Text(stringResource(R.string.heading_out), style = LabelSmall, color = Ocean.Rose)
            }
        }
        ProjectionFooter(state.summary.projections, rate = progress?.let(Formats::displayedRate))
    }
}

/** Without a goal: the current rate and the projections. */
@Composable
private fun PaceCard(state: StatisticsUiState, onInfo: () -> Unit) {
    val rate = state.summary.rate ?: return
    DetailsCard(Ocean.Elevated, Modifier.testTag("pace card")) {
        CardHeader(R.drawable.ic_trend_up, stringResource(R.string.pace), InfoAction(R.string.about_pace, onInfo)) {
            PacePill(Formats.weeklyRate(rate.gramsPerWeek), off = false)
        }
        ProjectionFooter(state.summary.projections, divider = false)
    }
}

/** Moving away from a lose or gain goal, slower than planned, or out of a maintain range. */
private fun offPace(progress: GoalProgress): Boolean = when (progress) {
    is GoalProgress.Maintain -> !progress.progress.inRange
    is GoalProgress.Directional -> !progress.progress.reached &&
        progress.progress.status in setOf(RateStatus.WRONG_DIRECTION, RateStatus.SLOWER)
}

/** The status and rate, rose when off pace and sky blue otherwise. */
@Composable
private fun PacePill(text: UiText, off: Boolean, modifier: Modifier = Modifier) {
    Text(
        text.resolve(),
        style = LabelSmall,
        color = if (off) Ocean.Rose else Ocean.Sky,
        modifier = modifier
            .clip(CircleShape)
            .background(if (off) Ocean.RoseSoft else Ocean.CyanSoft)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/**
 * How far along a lose or gain goal is: "0,6 kg done" over a bar filled by the part done,
 * and "11,2 kg left". Moved the wrong way since the start, the bar stays empty.
 */
@Composable
private fun GoalProgressBar(doneGrams: Int, remainingGrams: Int) {
    Column(Modifier.testTag("goal progress bar"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (doneGrams < 0) {
                Text(stringResource(R.string.goal_wrong_way_by, Formats.kg(-doneGrams)), style = LabelSmall, color = Ocean.Rose)
            } else {
                Text(stringResource(R.string.goal_done, Formats.kg(doneGrams)), style = LabelSmall, color = Ocean.Ice)
            }
            Text(stringResource(R.string.goal_left, Formats.kg(remainingGrams)), style = LabelSmall, color = Ocean.Mist)
        }
        val total = doneGrams.coerceAtLeast(0) + remainingGrams
        val fraction = if (total == 0) 1f else doneGrams.coerceAtLeast(0).toFloat() / total
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(Ocean.Surface),
        ) {
            if (fraction > 0f) {
                // Something done always shows, however little.
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .sizeIn(minWidth = 8.dp)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(Ocean.Sky),
                )
            }
        }
    }
}

/** Two small tiles side by side, each a label over a value. */
@Composable
private fun Tiles(@StringRes firstLabel: Int, first: UiText, @StringRes secondLabel: Int, second: UiText) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(firstLabel, first, Modifier.weight(1f))
        Tile(secondLabel, second, Modifier.weight(1f))
    }
}

@Composable
private fun Tile(@StringRes label: Int, value: UiText, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(16.dp), color = Ocean.Surface, border = Hairline) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(label), style = LabelSmall, color = Ocean.Mist)
            Text(value.resolve(), style = ValueMedium, color = Ocean.Ice)
        }
    }
}

/**
 * With a goal, the current [rate] in grams per week; then "Projection" and where the weight
 * is in 2, 4 and 12 weeks at that rate.
 */
@Composable
private fun ProjectionFooter(projections: List<Projection>, divider: Boolean = true, rate: Double? = null) {
    if (projections.isEmpty() && rate == null) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (divider) HorizontalDivider(thickness = 1.dp, color = Ocean.Border)
        rate?.let { FooterRow(R.string.rate, Formats.weeklyRate(it), "goal rate") }
        if (projections.isNotEmpty()) FooterRow(R.string.projection, Formats.projections(projections), "projections")
    }
}

/** A name on the left and its value, in the brighter colour, on the right. */
@Composable
private fun FooterRow(@StringRes label: Int, value: UiText, tag: String) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(label), style = LabelSmall, color = Ocean.Mist)
        Text(
            value.resolve(),
            style = LabelSmall,
            color = Ocean.Ice,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f).testTag(tag),
        )
    }
}

// ---- Calorie average ----

/**
 * The calorie average since the interval began, with today if logged, and how far the
 * interval is over or under the daily target. Below them, the estimated burn and, with a
 * goal, what to eat per day to follow it.
 */
@Composable
private fun CalorieAverageCard(state: StatisticsUiState, goal: Goal?, onInfo: () -> Unit) {
    val (average, withToday, need) = state.calories
    val shown = withToday ?: average
    DetailsCard(Ocean.Surface, Modifier.testTag("calorie average card")) {
        CardHeader(R.drawable.ic_fire, stringResource(R.string.calorie_average), InfoAction(R.string.about_calorie_average, onInfo)) {
            shown?.let {
                Text(uiPlural(R.plurals.logged_days, it.days).resolve(), style = LabelSmall, color = Ocean.Mist)
            }
        }
        if (shown == null) {
            Text(stringResource(R.string.no_calories_yet), style = LabelSmall, color = Ocean.Mist)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Figure(
                    uiText(R.string.kcal_value, shown.kcal),
                    Ocean.Ice,
                    when {
                        withToday != null && average != null -> uiText(R.string.including_today_previous, average.kcal)
                        withToday != null -> uiText(R.string.including_today)
                        else -> uiText(R.string.today_not_logged)
                    },
                    Modifier.weight(1f),
                )
                need?.let {
                    val difference = it.differenceKcal
                    val since = Formats.shortDate(state.calorieStart)
                    Figure(
                        uiText(R.string.kcal_value_text, Formats.signedKcal(difference)),
                        if (difference > 0) Ocean.Rose else Ocean.Sky,
                        uiText(if (difference > 0) R.string.over_target_since else R.string.under_target_since, since),
                        Modifier.weight(1f).testTag("calorie difference"),
                    )
                }
            }
        }
        BurnRows(state.burn, goal)
    }
}

/**
 * The estimated burn and, with a goal, the intake that follows it; or how many more weeks of
 * logging the estimate needs.
 */
@Composable
private fun BurnRows(burn: Burn, goal: Goal?) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalDivider(thickness = 1.dp, color = Ocean.Border)
        when (burn) {
            is Burn.NeedsWeeks -> LabelValue(
                uiText(R.string.estimated_burn),
                uiPlural(R.plurals.burn_needs_weeks, burn.weeks),
                Ocean.Mist,
                Modifier.testTag("estimated burn"),
            )
            is Burn.Estimated -> {
                val kcal = burn.estimate.kcal
                LabelValue(
                    uiText(R.string.estimated_burn),
                    uiText(R.string.kcal_per_day, kcal),
                    Ocean.Ice,
                    Modifier.testTag("estimated burn"),
                )
                val label = goal?.let(::goalIntakeLabel)
                if (goal != null && label != null) {
                    LabelValue(
                        label,
                        uiText(R.string.eat_kcal_per_day, goalIntake(kcal, goal)),
                        Ocean.Ice,
                        Modifier.testTag("goal intake"),
                    )
                }
            }
        }
    }
}

/** "To lose 0,5 kg/week", "To gain …" or "To maintain"; null without a planned rate. */
private fun goalIntakeLabel(goal: Goal): UiText? = when {
    goal.type == GoalType.MAINTAIN -> uiText(R.string.to_maintain)
    goal.weeklyRateGrams <= 0 -> null
    goal.type == GoalType.LOSE -> uiText(R.string.to_lose_per_week, Formats.kg(goal.weeklyRateGrams))
    else -> uiText(R.string.to_gain_per_week, Formats.kg(goal.weeklyRateGrams))
}

/** A label on the left and its value on the right, on one line, read out together. */
@Composable
private fun LabelValue(label: UiText, value: UiText, valueColor: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label.resolve(), style = LabelSmall, color = Ocean.Mist, modifier = Modifier.weight(1f))
        Text(value.resolve(), style = ValueMedium, color = valueColor)
    }
}

/** A figure over a line saying what it is. */
@Composable
private fun Figure(value: UiText, color: Color, caption: UiText, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value.resolve(), style = MetricMedium, color = color)
        Text(caption.resolve(), style = LabelSmall, color = Ocean.Mist)
    }
}

// ---- Trend weight ----

/**
 * The trend weight, the dates of the weighed days it is made of, and how it changed over 7
 * and 30 of them. Raised like the first card, so the cards alternate down the screen.
 */
@Composable
private fun TrendWeightCard(state: StatisticsUiState, onInfo: () -> Unit) {
    val summary = state.summary
    DetailsCard(Ocean.Elevated, Modifier.testTag("trend card")) {
        CardHeader(R.drawable.ic_monitor_weight, stringResource(R.string.trend_weight), InfoAction(R.string.about_trend_weight, onInfo)) {
            summary.basis?.let { basis ->
                Text(
                    uiText(R.string.trend_basis_range, Formats.shortDate(basis.from), Formats.shortDate(basis.to)).resolve(),
                    style = LabelSmall,
                    color = Ocean.Mist,
                    modifier = Modifier.testTag("trend basis"),
                )
            }
        }
        val trend = summary.trendGrams
        if (trend == null) {
            Text(stringResource(R.string.no_weigh_ins_yet), style = LabelSmall, color = Ocean.Mist)
            return@DetailsCard
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(Formats.kgText(trend).resolve(), style = DisplayHero, color = Ocean.Ice, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                summary.changes.forEachIndexed { index, row ->
                    row.change?.let { ChangePill(row.window, it, first = index == 0) }
                }
            }
        }
    }
}

/** "7 days: −0,4 kg" with an arrow: the first window tinted, the longer one quieter. */
@Composable
private fun ChangePill(window: Int, change: TrendChange, first: Boolean) {
    val color = if (first) Ocean.Sky else Ocean.Mist
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (first) Ocean.CyanSoft else Ocean.Surface)
            .then(if (first) Modifier else Modifier.border(Hairline, CircleShape))
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag("change $window"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painterResource(R.drawable.ic_trend_up),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(14.dp).rotate(
                when {
                    change.steady -> 45f
                    change.grams > 0 -> 0f
                    else -> 90f
                },
            ),
        )
        val amount = if (change.steady) uiText(R.string.steady) else Formats.signedKg(change.grams)
        Text(
            uiText(R.string.change_over_days, uiPlural(R.plurals.days, window), amount).resolve(),
            style = LabelSmall,
            color = color,
        )
    }
}

// ---- Averages ----

/** The average weight and calories over the last 7, 14 and 30 logged days. */
@Composable
private fun AveragesCard(state: StatisticsUiState, onInfo: () -> Unit) {
    DetailsCard(Ocean.Surface, Modifier.testTag("averages card"), spacing = 12.dp) {
        CardHeader(R.drawable.ic_calendar, stringResource(R.string.averages), InfoAction(R.string.about_rolling_averages, onInfo))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TableRow(
                uiText(R.string.averages_window), uiText(R.string.weight), uiText(R.string.calories),
                LabelSmall, LabelSmall, Ocean.Mist,
            )
            HorizontalDivider(thickness = 1.dp, color = Ocean.Border)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.summary.averages.forEach { row ->
                TableRow(
                    uiText(R.string.averages_last_days, uiPlural(R.plurals.days, row.window)),
                    row.weight?.let { Formats.kgText(it.grams) } ?: uiText(R.string.no_value),
                    row.calories?.let { uiText(R.string.kcal_value, it.kcal) } ?: uiText(R.string.no_value),
                    LabelMedium, ValueMedium, Ocean.Ice,
                )
            }
        }
    }
}

/** Three columns: the window on the left, weight and calories lined up on the right. */
@Composable
private fun TableRow(
    window: UiText,
    weight: UiText,
    calories: UiText,
    windowStyle: TextStyle,
    valueStyle: TextStyle,
    color: Color,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(window.resolve(), style = windowStyle, color = color, modifier = Modifier.weight(1f))
        Text(weight.resolve(), style = valueStyle, color = color, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        Text(calories.resolve(), style = valueStyle, color = color, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

// ---- Shared ----

/** A Details card: 20 dp inside, [spacing] between its parts. */
@Composable
private fun DetailsCard(
    color: Color,
    modifier: Modifier = Modifier,
    spacing: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    OceanCard(modifier, color = color, spacing = spacing, padding = 20.dp, content = content)
}

/** The (i) in a card's corner: what it is called for TalkBack, and what it opens. */
private class InfoAction(@StringRes val description: Int, val onClick: () -> Unit)

/**
 * The icon and name in sky blue on the left, the (i) in the right corner, and [end] just
 * before it. When [end] does not fit on the line, it moves below, still to the right; the
 * (i) stays in the corner.
 */
@Composable
private fun CardHeader(
    @DrawableRes icon: Int,
    title: String,
    info: InfoAction? = null,
    end: @Composable () -> Unit = {},
) {
    Layout(
        content = {
            Row(
                Modifier.heightIn(min = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(painterResource(icon), null, Modifier.size(16.dp), tint = Ocean.Sky)
                Text(title, style = LabelMedium, color = Ocean.Sky, modifier = Modifier.semantics { heading() })
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                end()
            }
            Box { info?.let { InfoButton(it.description, it.onClick) } }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val gap = 8.dp.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val button = measurables[2].measure(loose)
        val buttonSpace = if (button.width > 0) button.width + gap else 0
        val title = measurables[0].measure(loose.copy(maxWidth = (loose.maxWidth - buttonSpace).coerceAtLeast(0)))
        val width = constraints.maxWidth
        val firstFree = width - buttonSpace - title.width - gap
        val endPart = measurables[1].measure(loose)
        val oneLine = endPart.width <= firstFree
        val firstHeight = maxOf(title.height, button.height, if (oneLine) endPart.height else 0)
        val secondTop = firstHeight + 4.dp.roundToPx()
        val height = if (oneLine || endPart.height == 0) firstHeight else secondTop + endPart.height
        layout(width, height) {
            title.place(0, (firstHeight - title.height) / 2)
            button.place(width - button.width, (firstHeight - button.height) / 2)
            if (oneLine) {
                endPart.place(width - buttonSpace - endPart.width, (firstHeight - endPart.height) / 2)
            } else {
                endPart.place(width - endPart.width, secondTop)
            }
        }
    }
}

/**
 * A small (i) that opens an explanation. It takes 24 dp on the card so the header stays
 * low; Compose widens the place to tap to 48 dp, as it does for every small button.
 */
@Composable
private fun InfoButton(@StringRes description: Int, onClick: () -> Unit) {
    val label = stringResource(description)
    Box(
        Modifier
            .size(24.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_info), null, Modifier.size(16.dp), tint = Ocean.Mist)
    }
}
