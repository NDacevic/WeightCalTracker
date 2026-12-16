package dev.nebojsadacevic.weightcaltracker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.BURN_WEEKS_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.CALORIE_TARGET_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.CALORIE_WEEKS_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.TrendSettings
import dev.nebojsadacevic.weightcaltracker.ui.components.NumberBox
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatisticsUiState
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatisticsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

/** Smoothing, prediction and recent weighting, in one card. */
@Composable
internal fun TrendSettingsCard(state: StatisticsUiState, viewModel: StatisticsViewModel) {
    // Where the thumb is while it is dragged, so that it follows the finger at once while the
    // statistics are worked out again for each position.
    var dragging by remember { mutableStateOf<Int?>(null) }
    SettingsGroup(Modifier.testTag("trend settings")) {
        Stepper(
            stringResource(R.string.smoothing), stringResource(R.string.smoothing_hint), state.settings.smoothing,
            viewModel::stepSmoothing, viewModel::typeSmoothing, "smoothing", TrendSettings.WINDOW_RANGE,
        )
        SettingsDivider()
        Stepper(
            stringResource(R.string.prediction), stringResource(R.string.prediction_hint), state.settings.prediction,
            viewModel::stepPrediction, viewModel::typePrediction, "prediction", TrendSettings.WINDOW_RANGE,
        )
        SettingsDivider()
        WeightingSlider(
            percent = dragging ?: state.weighting,
            onDrag = {
                dragging = it
                viewModel.dragWeighting(it)
            },
            onDone = {
                viewModel.finishDragging()
                dragging = null
            },
        )
    }
}

/**
 * The weeks the calorie average covers, the daily target, whether it follows the estimated
 * burn, and how many weeks the burn averages (PLAN 5.6), in one card.
 */
@Composable
internal fun CalorieSettingsCard(state: StatisticsUiState, viewModel: StatisticsViewModel) {
    SettingsGroup(Modifier.testTag("calorie settings")) {
        Stepper(
            stringResource(R.string.weeks), stringResource(R.string.weeks_hint), state.calorieWeeks,
            viewModel::stepCalorieWeeks, viewModel::typeCalorieWeeks, "calorie weeks", CALORIE_WEEKS_RANGE,
        )
        SettingsDivider()
        CalorieTarget(state.calorieTarget, state.targetIsAuto, state.targetByReverseDiet, state.targetByDietBreak, viewModel::typeCalorieTarget)
        SettingsDivider()
        SwitchRow(
            title = stringResource(R.string.auto_adjust_target),
            hint = stringResource(
                when {
                    state.targetIsAuto -> R.string.auto_adjust_on_hint
                    state.autoAdjust -> R.string.auto_adjust_waiting_hint
                    else -> R.string.auto_adjust_off_hint
                },
            ),
            on = state.autoAdjust,
            onChange = viewModel::setAutoAdjust,
            modifier = Modifier.testTag("auto adjust"),
        )
        SettingsDivider()
        Stepper(
            stringResource(R.string.burn_weeks), stringResource(R.string.burn_weeks_hint), state.burnWeeks,
            viewModel::stepBurnWeeks, viewModel::typeBurnWeeks, "burn weeks", BURN_WEEKS_RANGE,
        )
    }
}

/**
 * The calories to eat per day, typed in; empty means no target. While auto-adjust, a reverse
 * diet or a diet break sets it, it shows that value and cannot be typed in.
 */
@Composable
private fun CalorieTarget(target: Int?, auto: Boolean, reverseDiet: Boolean, dietBreak: Boolean, onType: (Int?) -> Unit) {
    var text by remember(target) { mutableStateOf(target?.toString() ?: "") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        NumberBox(
            label = stringResource(R.string.daily_calorie_target),
            value = text,
            onValueChange = { new ->
                text = new.filter(Char::isDigit).take(CALORIE_TARGET_RANGE.last.toString().length)
                // Empty, or too small to be a target, removes it.
                onType(text.toIntOrNull()?.takeIf { it in CALORIE_TARGET_RANGE })
            },
            unit = stringResource(R.string.unit_kcal),
            enabled = !auto && !reverseDiet && !dietBreak,
            fieldModifier = Modifier.testTag("calorie target field"),
        )
        Text(
            stringResource(
                when {
                    dietBreak -> R.string.calorie_target_diet_break_hint
                    reverseDiet -> R.string.calorie_target_reverse_diet_hint
                    auto -> R.string.calorie_target_auto_hint
                    else -> R.string.calorie_target_hint
                },
            ),
            style = OceanType.LabelSmall,
            color = Ocean.Mist,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}
