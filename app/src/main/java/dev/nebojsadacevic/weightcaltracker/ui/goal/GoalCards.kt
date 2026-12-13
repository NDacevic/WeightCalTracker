package dev.nebojsadacevic.weightcaltracker.ui.goal

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalFormResult
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.buildGoal
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.components.AppCard
import dev.nebojsadacevic.weightcaltracker.ui.components.Detail
import dev.nebojsadacevic.weightcaltracker.ui.components.Line
import java.time.LocalDate

/**
 * The goal at the top of Settings: what it is, with Change goal and End goal, or Set goal
 * without one. Setting or changing it opens the form in the card, which closes again once
 * the goal is saved or the change is cancelled. How the goal is going is on Details
 * ([GoalProgressCard]).
 */
@Composable
fun GoalSettings(
    state: GoalUiState,
    onSetGoal: (Goal) -> Unit,
    onEndGoal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = state.active
    var editing by rememberSaveable { mutableStateOf(false) }
    val title = when {
        !editing -> R.string.goal
        active == null -> R.string.set_a_goal
        else -> R.string.change_goal
    }
    AppCard(stringResource(title), modifier.animateContentSize().testTag("goal settings"), spacing = 8.dp) {
        if (editing) {
            GoalForm(
                current = active,
                today = state.today,
                onSave = {
                    onSetGoal(it)
                    editing = false
                },
                onCancel = { editing = false },
            )
        } else if (active == null) {
            Detail(stringResource(R.string.no_goal_set))
            Button(onClick = { editing = true }, modifier = Modifier.testTag("set goal")) {
                Text(stringResource(R.string.set_goal))
            }
        } else {
            Text(Formats.goal(active).resolve(), style = MaterialTheme.typography.titleMedium)
            Detail(stringResource(R.string.since, Formats.date(active.startDate)))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                OutlinedButton(onClick = { editing = true }, modifier = Modifier.testTag("change goal")) {
                    Text(stringResource(R.string.change_goal))
                }
                OutlinedButton(onClick = onEndGoal, modifier = Modifier.testTag("end goal")) {
                    Text(stringResource(R.string.end_goal))
                }
            }
        }
    }
}

/** The fields of a new goal, inside [GoalSettings]. */
@Composable
private fun GoalForm(current: Goal?, today: LocalDate, onSave: (Goal) -> Unit, onCancel: () -> Unit) {
    var type by rememberSaveable { mutableStateOf(current?.type ?: GoalType.LOSE) }
    var target by rememberSaveable { mutableStateOf(current?.let { Formats.kg(it.targetGrams) } ?: "") }
    var amount by rememberSaveable { mutableStateOf(current?.let { amountOf(it) } ?: defaultAmount(GoalType.LOSE)) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val result = buildGoal(type, target, amount, today)
    val invalid = result as? GoalFormResult.Invalid

    Column(Modifier.testTag("goal form"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(if (current == null) R.string.goal_form_intro_new else R.string.goal_form_intro_change),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoalType.entries.forEach { option ->
                FilterChip(
                    selected = type == option,
                    onClick = {
                        if (option != type) {
                            type = option
                            amount = defaultAmount(option)
                        }
                    },
                    label = { Text(Formats.goalType(option).resolve()) },
                    modifier = Modifier.testTag("type ${option.name.lowercase()}"),
                )
            }
        }
        OutlinedTextField(
            value = target,
            onValueChange = { target = it },
            label = { Text(stringResource(R.string.target_weight_label)) },
            isError = submitted && invalid?.targetError != null,
            supportingText = { if (submitted) invalid?.targetError?.let { Text(Formats.problem(it).resolve()) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("goal target"),
        )
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            label = {
                Text(stringResource(if (type == GoalType.MAINTAIN) R.string.allowed_range_label else R.string.planned_rate_label))
            },
            isError = submitted && invalid?.amountError != null,
            supportingText = { if (submitted) invalid?.amountError?.let { Text(Formats.problem(it).resolve()) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("goal amount"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    submitted = true
                    (result as? GoalFormResult.Valid)?.let { onSave(it.goal) }
                },
                modifier = Modifier.testTag("save goal"),
            ) { Text(stringResource(R.string.save_goal)) }
            OutlinedButton(onClick = onCancel, modifier = Modifier.testTag("cancel goal")) {
                Text(stringResource(R.string.cancel))
            }
        }
    }
}

private fun defaultAmount(type: GoalType) =
    Formats.kg(if (type == GoalType.MAINTAIN) Goal.DEFAULT_RANGE_GRAMS else Goal.DEFAULT_RATE_GRAMS)

private fun amountOf(goal: Goal) =
    Formats.kg(if (goal.type == GoalType.MAINTAIN) goal.rangeGrams else goal.weeklyRateGrams)

/** How the active goal is going, on Details. It is set, changed and ended in Settings. */
@Composable
fun GoalProgressCard(goal: Goal, progress: GoalProgress?, modifier: Modifier = Modifier) {
    AppCard(stringResource(R.string.goal), modifier.testTag("goal progress"), spacing = 8.dp) {
        Text(Formats.goal(goal).resolve(), style = MaterialTheme.typography.headlineSmall)
        Detail(stringResource(R.string.since, Formats.date(goal.startDate)))
        when (progress) {
            null -> Detail(stringResource(R.string.log_a_weigh_in))
            is GoalProgress.Directional -> DirectionalDetails(progress)
            is GoalProgress.Maintain -> MaintainDetails(progress)
        }
    }
}

@Composable
private fun DirectionalDetails(progress: GoalProgress.Directional) {
    val goal = progress.goal
    val p = progress.progress
    StatusHeadline(progress)
    val noEstimate = stringResource(R.string.no_estimate)
    Line(stringResource(R.string.started_at), Formats.kgText(p.startGrams).resolve())
    Line(stringResource(R.string.trend_weight_now), Formats.kgText(p.trendGrams).resolve())
    Line(stringResource(R.string.planned_for_today), Formats.kgText(p.plannedGrams).resolve())
    Line(stringResource(R.string.done), Formats.signedKg(p.doneGrams).resolve().removePrefix("+"))
    Line(stringResource(R.string.remaining), Formats.kgText(p.remainingGrams).resolve())
    Formats.displayedRate(progress)?.let {
        Line(stringResource(R.string.current_rate), Formats.weeklyRate(it).resolve())
    }
    Line(stringResource(R.string.planned_rate), stringResource(R.string.kg_per_week, Formats.kg(goal.weeklyRateGrams)))
    if (!p.reached) {
        Line(stringResource(R.string.reached_at_current_rate), p.dateAtCurrentRate?.let(Formats::date) ?: noEstimate)
        Line(stringResource(R.string.reached_as_planned), p.dateAsPlanned?.let(Formats::date) ?: noEstimate)
    }
}

@Composable
private fun MaintainDetails(progress: GoalProgress.Maintain) {
    val p = progress.progress
    StatusHeadline(progress)
    Line(stringResource(R.string.trend_weight_now), Formats.kgText(p.trendGrams).resolve())
    Line(stringResource(R.string.from_the_target), Formats.signedKg(p.offTargetGrams).resolve())
    if (p.headingOut) Detail(stringResource(R.string.heading_out))
}

/** How the goal is going, in the same words as Home's goal card. */
@Composable
private fun StatusHeadline(progress: GoalProgress) {
    Text(
        Formats.goalStatusText(progress).resolve(),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.testTag("goal status"),
    )
}
