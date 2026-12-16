package dev.nebojsadacevic.weightcaltracker.ui.calculators

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.MAX_REVERSE_STEPS
import dev.nebojsadacevic.weightcaltracker.domain.ReverseDietPlan
import dev.nebojsadacevic.weightcaltracker.domain.ReverseSchedule
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.components.ButtonLook
import dev.nebojsadacevic.weightcaltracker.ui.components.OceanButton
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

/** The reverse diet's answer: what the schedule reaches, or how the started one is going. */
@Composable
internal fun ReverseDietAnswer(state: CalculatorsUiState) {
    when (val reverse = state.reverseDiet) {
        is ReverseDietState.Planning -> when (val schedule = reverse.schedule) {
            null -> NeedsInput()
            ReverseSchedule.NothingToRaise -> MessageBanner(null, stringResource(R.string.nothing_to_raise), alert = true)
            ReverseSchedule.TooManySteps -> MessageBanner(null, stringResource(R.string.too_many_steps, MAX_REVERSE_STEPS), alert = true)
            is ReverseSchedule.Steps -> AnswerBanner(
                label = stringResource(R.string.schedule),
                value = pluralStringResource(R.plurals.steps_to, schedule.steps.size, schedule.steps.size, schedule.last.kcal),
                unit = null,
                detail = stringResource(R.string.reaches_on, schedule.last.kcal, Formats.date(schedule.last.date)),
            )
        }
        is ReverseDietState.Running -> {
            val steps = reverse.schedule.steps
            val current = reverse.current
            val next = steps.getOrNull((current ?: -1) + 1)
            AnswerBanner(
                label = stringResource(R.string.reverse_diet_running),
                value = (current?.let { steps[it].kcal } ?: reverse.plan.fromKcal).toString(),
                unit = stringResource(R.string.kcal_per_day_unit),
                detail = listOfNotNull(
                    if (current == null) {
                        stringResource(R.string.starts_on_at, Formats.date(reverse.plan.start), reverse.plan.fromKcal)
                    } else {
                        stringResource(R.string.step_of_since, current + 1, steps.size, steps[current].kcal, Formats.date(steps[current].date))
                    },
                    next?.let { stringResource(R.string.next_step_on, it.kcal, Formats.date(it.date)) },
                ).joinToString("\n"),
                container = Ocean.Cobalt,
            )
        }
        is ReverseDietState.Finished -> MessageBanner(
            stringResource(R.string.finished),
            stringResource(R.string.finished_on, Formats.date(reverse.schedule.last.date), reverse.plan.toKcal),
            alert = false,
        )
    }
}

/**
 * Under the inputs: the schedule, with the past and current steps set apart from the coming
 * ones while the diet runs, then the button that starts, stops or replaces it.
 */
@Composable
internal fun ReverseDietBody(state: CalculatorsUiState, viewModel: CalculatorsViewModel) {
    var confirmingStop by rememberSaveable { mutableStateOf(false) }
    val reverse = state.reverseDiet
    val schedule = when (reverse) {
        is ReverseDietState.Planning -> reverse.schedule as? ReverseSchedule.Steps
        is ReverseDietState.Running -> reverse.schedule
        is ReverseDietState.Finished -> reverse.schedule
    }
    schedule?.let { Schedule(it, (reverse as? ReverseDietState.Running)?.current ?: if (reverse is ReverseDietState.Finished) it.steps.lastIndex else null) }
    when (reverse) {
        is ReverseDietState.Planning -> if (schedule != null) {
            OceanButton(
                stringResource(R.string.start_reverse_diet),
                onClick = viewModel::startReverseDiet,
                modifier = Modifier.fillMaxWidth().testTag("start reverse diet"),
            )
        }
        is ReverseDietState.Running -> OceanButton(
            stringResource(R.string.stop_reverse_diet),
            onClick = { confirmingStop = true },
            modifier = Modifier.fillMaxWidth().testTag("stop reverse diet"),
            look = ButtonLook.DANGER,
        )
        is ReverseDietState.Finished -> OceanButton(
            stringResource(R.string.plan_new_reverse_diet),
            onClick = viewModel::planNewReverseDiet,
            modifier = Modifier.fillMaxWidth().testTag("plan new reverse diet"),
            look = ButtonLook.SECONDARY,
        )
    }
    if (confirmingStop && reverse is ReverseDietState.Running) {
        val kcal = reverse.current?.let { reverse.schedule.steps[it].kcal } ?: reverse.plan.fromKcal
        AlertDialog(
            onDismissRequest = { confirmingStop = false },
            title = { Text(stringResource(R.string.stop_reverse_diet_question)) },
            text = { Text(stringResource(R.string.stop_reverse_diet_text, kcal)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingStop = false
                        viewModel.stopReverseDiet()
                    },
                    modifier = Modifier.testTag("confirm stop"),
                ) { Text(stringResource(R.string.stop), color = Ocean.Rose) }
            },
            dismissButton = { TextButton(onClick = { confirmingStop = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** One row per step: its date and kcal. Steps up to [current] are done; [current] is lit. */
@Composable
private fun Schedule(schedule: ReverseSchedule.Steps, current: Int?) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Ocean.Abyss, RoundedCornerShape(16.dp))
            .border(1.dp, Ocean.Border, RoundedCornerShape(16.dp))
            .padding(vertical = 4.dp)
            .testTag("reverse schedule"),
    ) {
        schedule.steps.forEachIndexed { index, step ->
            val isCurrent = index == current
            val past = current != null && index < current
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .background(if (isCurrent) Ocean.CyanSoft else Ocean.Abyss, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .background(
                            when {
                                isCurrent -> Ocean.Sky
                                past -> Ocean.Mist
                                else -> Ocean.Border
                            },
                            CircleShape,
                        ),
                )
                Text(
                    Formats.date(step.date),
                    style = OceanType.LabelSmall,
                    color = if (past) Ocean.Mist else Ocean.Ice,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    step.kcal.toString(),
                    style = OceanType.LabelMedium.copy(fontFamily = Headline),
                    color = when {
                        isCurrent -> Ocean.Sky
                        past -> Ocean.Mist
                        else -> Ocean.Ice
                    },
                )
            }
        }
    }
}

/** A started plan's numbers, shown in place of the inputs, which cannot be changed then. */
internal fun ReverseDietPlan.values(): Map<CalcInput, Int> = mapOf(
    CalcInput.REVERSE_FROM to fromKcal,
    CalcInput.REVERSE_TO to toKcal,
    CalcInput.REVERSE_STEP to stepKcal,
    CalcInput.REVERSE_EVERY to everyWeeks,
)
