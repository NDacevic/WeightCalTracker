package dev.nebojsadacevic.weightcaltracker.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.ui.components.AppCard
import dev.nebojsadacevic.weightcaltracker.ui.components.Detail
import dev.nebojsadacevic.weightcaltracker.ui.components.TrendArrow
import dev.nebojsadacevic.weightcaltracker.ui.chart.WeightChart
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalProgressCard
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalUiState
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.data.CALORIE_TARGET_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.CALORIE_WEEKS_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.CalorieAverage
import dev.nebojsadacevic.weightcaltracker.domain.StatSettings
import dev.nebojsadacevic.weightcaltracker.domain.StatsSummary
import dev.nebojsadacevic.weightcaltracker.domain.TrendChange
import dev.nebojsadacevic.weightcaltracker.domain.WeightAverage
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.UiText
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.uiPlural
import dev.nebojsadacevic.weightcaltracker.ui.uiText

/**
 * The charts (PLAN 8.5), filling the screen without a card. The figures behind them are on
 * [StatisticsDetailsScreen].
 */
@Composable
fun StatisticsScreen(state: StatisticsUiState, modifier: Modifier = Modifier) {
    if (state.chart.days.isEmpty()) {
        Box(modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Detail(stringResource(R.string.no_weigh_ins_yet))
        }
    } else {
        WeightChart(
            state.chart,
            state.today,
            modifier.fillMaxSize().padding(bottom = 8.dp).testTag("charts"),
        )
    }
}

/**
 * The figures behind the charts, opened from the Graph top bar and from Home's goal card:
 * the trend weight, how the goal is going, calorie average, averages, change in trend
 * weight, rate and projections. Their settings, and the goal, are
 * set on the Settings screen. [goal] is null while it loads.
 */
@Composable
fun StatisticsDetailsScreen(state: StatisticsUiState, goal: GoalUiState?, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TrendCard(state.summary, state.settings)
        goal?.active?.let { GoalProgressCard(it, goal.progress) }
        CalorieCard(state)
        AveragesCard(state.summary)
        ChangeCard(state.summary)
        RateCard(state.summary)
    }
}

@Composable
private fun TrendCard(summary: StatsSummary, settings: StatSettings) {
    AppCard(stringResource(R.string.trend_weight), Modifier.testTag("trend card"), spacing = 4.dp) {
        val trend = summary.trendGrams
        val basis = summary.basis
        if (trend == null || basis == null) {
            Text(stringResource(R.string.no_weigh_ins_yet), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@AppCard
        }
        Text(Formats.kgText(trend).resolve(), style = MaterialTheme.typography.displayMedium)
        val days = uiPlural(R.plurals.weighed_days, basis.values)
        Detail(uiText(R.string.trend_basis, days, Formats.shortDate(basis.from), Formats.shortDate(basis.to)))
        if (basis.values < settings.smoothing) {
            Detail(
                pluralStringResource(R.plurals.smoothing_more_than_logged, basis.values, settings.smoothing, basis.values),
            )
        }
    }
}

/** Smoothing, prediction and weighting, for the Settings screen. */
@Composable
fun TrendSettings(state: StatisticsUiState, viewModel: StatisticsViewModel, modifier: Modifier = Modifier) {
    // Where the thumb is while it is dragged, so that it follows the finger at once while the
    // statistics are worked out again for each position.
    var dragging by remember { mutableStateOf<Int?>(null) }
    val weighting = dragging ?: state.weighting
    Column(modifier.testTag("trend settings"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Stepper(
            stringResource(R.string.smoothing), stringResource(R.string.smoothing_hint), state.settings.smoothing,
            viewModel::stepSmoothing, viewModel::typeSmoothing, "smoothing",
        )
        Stepper(
            stringResource(R.string.prediction), stringResource(R.string.prediction_hint), state.settings.prediction,
            viewModel::stepPrediction, viewModel::typePrediction, "prediction",
        )
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.recent_weighting), style = MaterialTheme.typography.bodyLarge)
                Detail(stringResource(R.string.recent_weighting_hint))
            }
            Text(stringResource(R.string.percent_value, weighting), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("weighting value"))
        }
        val sliderDescription = stringResource(R.string.recent_weighting)
        Slider(
            value = weighting.toFloat(),
            onValueChange = {
                dragging = it.toInt()
                viewModel.dragWeighting(it.toInt())
            },
            onValueChangeFinished = {
                viewModel.finishDragging()
                dragging = null
            },
            valueRange = 0f..100f,
            modifier = Modifier
                .testTag("weighting slider")
                .semantics { contentDescription = sliderDescription },
        )
    }
}

/** The weeks the calorie average covers and the daily target, for the Settings screen. */
@Composable
fun CalorieSettings(state: StatisticsUiState, viewModel: StatisticsViewModel, modifier: Modifier = Modifier) {
    Column(modifier.testTag("calorie settings"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Stepper(
            stringResource(R.string.weeks), stringResource(R.string.weeks_hint), state.calorieWeeks,
            viewModel::stepCalorieWeeks, viewModel::typeCalorieWeeks, "calorie weeks", CALORIE_WEEKS_RANGE,
        )
        CalorieTargetField(state.calorieTarget, viewModel::typeCalorieTarget)
    }
}

/**
 * A number within [range] (1 to 60 unless given) that can be stepped with the buttons or
 * typed. A step is saved at once; typing hands over each typed value, or null while what is
 * typed is not one.
 */
@Composable
private fun Stepper(
    label: String,
    hint: String,
    value: Int,
    onStep: (Int) -> Unit,
    onType: (Int?) -> Unit,
    tag: String,
    range: IntRange = StatSettings.WINDOW_RANGE,
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    val typed = text.toIntOrNull()
    val valid = typed != null && typed in range
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Detail(hint)
        }
        IconButton(
            onClick = { onStep((value - 1).coerceIn(range)) },
            enabled = value > range.first,
            modifier = Modifier.testTag("$tag minus"),
        ) { Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.decrease, label)) }
        OutlinedTextField(
            value = text,
            onValueChange = { new ->
                text = new.filter(Char::isDigit).take(range.last.toString().length)
                onType(text.toIntOrNull()?.takeIf { it in range })
            },
            isError = !valid,
            supportingText = { if (!valid) Text(stringResource(R.string.range_hint, range.first, range.last)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(76.dp).testTag("$tag value"),
        )
        IconButton(
            onClick = { onStep((value + 1).coerceIn(range)) },
            enabled = value < range.last,
            modifier = Modifier.testTag("$tag plus"),
        ) { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.increase, label)) }
    }
}

/** The calories to eat per day, typed in; empty means no target. */
@Composable
private fun CalorieTargetField(target: Int?, onType: (Int?) -> Unit) {
    var text by remember(target) { mutableStateOf(target?.toString() ?: "") }
    OutlinedTextField(
        value = text,
        onValueChange = { new ->
            text = new.filter(Char::isDigit).take(CALORIE_TARGET_RANGE.last.toString().length)
            // Empty, or too small to be a target, removes it.
            onType(text.toIntOrNull()?.takeIf { it in CALORIE_TARGET_RANGE })
        },
        label = { Text(stringResource(R.string.daily_calorie_target)) },
        suffix = { Text(stringResource(R.string.unit_kcal)) },
        supportingText = { Text(stringResource(R.string.calorie_target_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("calorie target field"),
    )
}

/** The calorie average the Home card shows, with what its settings make of it. */
@Composable
private fun CalorieCard(state: StatisticsUiState) {
    val (average, withToday, need) = state.calories
    AppCard(stringResource(R.string.calorie_average), Modifier.testTag("calorie average card"), spacing = 4.dp) {
        val text = Formats.averageKcal(average, withToday)?.resolve()
        if (text == null) {
            Text(stringResource(R.string.no_calories_yet), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(text, style = MaterialTheme.typography.displaySmall)
        }
        need?.let { Text(Formats.calorieNeed(it).resolve(), style = MaterialTheme.typography.titleMedium) }
        val covered = (withToday ?: average)?.days
        val start = Formats.shortDate(state.calorieStart)
        Detail(
            covered?.let { uiText(R.string.calorie_average_detail_with_days, start, uiPlural(R.plurals.logged_days, it)) }
                ?: uiText(R.string.calorie_average_detail, start),
        )
    }
}

@Composable
private fun AveragesCard(summary: StatsSummary) {
    AppCard(stringResource(R.string.averages), Modifier.testTag("averages card"), spacing = 4.dp) {
        Row(Modifier.fillMaxWidth()) {
            Detail(stringResource(R.string.averages_last), Modifier.weight(0.6f))
            Detail(stringResource(R.string.weight), Modifier.weight(1f))
            Detail(stringResource(R.string.calories), Modifier.weight(1f))
        }
        summary.averages.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text("${row.window}", Modifier.weight(0.6f), style = MaterialTheme.typography.bodyLarge)
                Text(weightText(row.weight, row.window).resolve(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(calorieText(row.calories, row.window).resolve(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Detail(stringResource(R.string.averages_note))
    }
}

private fun weightText(average: WeightAverage?, window: Int): UiText = when {
    average == null -> uiText(R.string.no_value)
    average.values < window -> uiText(R.string.value_with_count, Formats.kgText(average.grams), average.values)
    else -> Formats.kgText(average.grams)
}

private fun calorieText(average: CalorieAverage?, window: Int): UiText = when {
    average == null -> uiText(R.string.no_value)
    average.days < window -> uiText(R.string.value_with_count, uiText(R.string.kcal_value, average.kcal), average.days)
    else -> uiText(R.string.kcal_value, average.kcal)
}

@Composable
private fun ChangeCard(summary: StatsSummary) {
    AppCard(stringResource(R.string.change_in_trend_weight), Modifier.testTag("change card"), spacing = 4.dp) {
        summary.changes.forEach { (window, change) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(pluralStringResource(R.plurals.over_values, window, window), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                if (change != null) {
                    TrendArrow(change)
                    Text(changeText(change, window).resolve(), style = MaterialTheme.typography.bodyLarge)
                } else {
                    Text(stringResource(R.string.no_value), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

private fun changeText(change: TrendChange, window: Int): UiText {
    val amount = if (change.steady) uiText(R.string.steady) else Formats.signedKg(change.grams)
    return if (change.values < window) uiText(R.string.value_with_count, amount, change.values) else amount
}

@Composable
private fun RateCard(summary: StatsSummary) {
    AppCard(stringResource(R.string.rate_and_projection), Modifier.testTag("rate card"), spacing = 4.dp) {
        val rate = summary.rate
        if (rate == null) {
            Detail(stringResource(R.string.needs_two_weighed_days))
            return@AppCard
        }
        Text(Formats.weeklyRate(rate.gramsPerWeek).resolve(), style = MaterialTheme.typography.displaySmall)
        Detail(
            uiText(
                R.string.rate_basis, uiPlural(R.plurals.weighed_days, rate.values),
                Formats.shortDate(rate.from), Formats.shortDate(rate.to),
            ),
        )
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            summary.projections.forEach { projection ->
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        pluralStringResource(
                            R.plurals.in_weeks, projection.weeks, projection.weeks, Formats.shortDate(projection.date),
                        ),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(Formats.kgText(projection.grams).resolve(), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        Detail(stringResource(R.string.projection_note))
    }
}
