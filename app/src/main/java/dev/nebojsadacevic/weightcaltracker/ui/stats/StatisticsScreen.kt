package dev.nebojsadacevic.weightcaltracker.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import dev.nebojsadacevic.weightcaltracker.domain.BURN_WEEKS_RANGE
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.ui.components.Detail
import dev.nebojsadacevic.weightcaltracker.ui.chart.WeightChart
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.CALORIE_TARGET_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.CALORIE_WEEKS_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.TrendSettings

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

/** Smoothing, prediction and weighting, for the Settings screen. */
@Composable
fun TrendSettingsSection(state: StatisticsUiState, viewModel: StatisticsViewModel, modifier: Modifier = Modifier) {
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

/**
 * The weeks the calorie average covers, the daily target, whether it follows the estimated
 * burn, and how many weeks the burn averages (PLAN 5.6), for the Settings screen.
 */
@Composable
fun CalorieSettingsSection(state: StatisticsUiState, viewModel: StatisticsViewModel, modifier: Modifier = Modifier) {
    Column(modifier.testTag("calorie settings"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Stepper(
            stringResource(R.string.weeks), stringResource(R.string.weeks_hint), state.calorieWeeks,
            viewModel::stepCalorieWeeks, viewModel::typeCalorieWeeks, "calorie weeks", CALORIE_WEEKS_RANGE,
        )
        CalorieTargetField(state.calorieTarget, state.targetIsAuto, viewModel::typeCalorieTarget)
        AutoAdjustRow(state.autoAdjust, state.targetIsAuto, viewModel::setAutoAdjust)
        Stepper(
            stringResource(R.string.burn_weeks), stringResource(R.string.burn_weeks_hint), state.burnWeeks,
            viewModel::stepBurnWeeks, viewModel::typeBurnWeeks, "burn weeks", BURN_WEEKS_RANGE,
        )
    }
}

/** The auto-adjust checkbox, with a line saying what it does now. */
@Composable
private fun AutoAdjustRow(on: Boolean, active: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 4.dp)
            .testTag("auto adjust"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = on, onCheckedChange = null)
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(stringResource(R.string.auto_adjust_target), style = MaterialTheme.typography.bodyLarge)
            Detail(
                stringResource(
                    when {
                        active -> R.string.auto_adjust_on_hint
                        on -> R.string.auto_adjust_waiting_hint
                        else -> R.string.auto_adjust_off_hint
                    },
                ),
            )
        }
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
    range: IntRange = TrendSettings.WINDOW_RANGE,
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

/**
 * The calories to eat per day, typed in; empty means no target. While auto-adjust sets it,
 * it shows that value and cannot be typed in.
 */
@Composable
private fun CalorieTargetField(target: Int?, auto: Boolean, onType: (Int?) -> Unit) {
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
        supportingText = {
            Text(stringResource(if (auto) R.string.calorie_target_auto_hint else R.string.calorie_target_hint))
        },
        enabled = !auto,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("calorie target field"),
    )
}

