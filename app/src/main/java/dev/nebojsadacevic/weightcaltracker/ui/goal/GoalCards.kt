package dev.nebojsadacevic.weightcaltracker.ui.goal

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalFormResult
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.buildGoal
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.components.BoxFigure
import dev.nebojsadacevic.weightcaltracker.ui.components.ButtonLook
import dev.nebojsadacevic.weightcaltracker.ui.components.NumberBox
import dev.nebojsadacevic.weightcaltracker.ui.components.OceanButton
import dev.nebojsadacevic.weightcaltracker.ui.components.OceanCard
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import java.time.LocalDate

/**
 * The goal at the top of Settings: what it is and since when, with Change goal and End goal,
 * or Set goal without one. Setting or changing it opens the form in the card, which closes
 * again once the goal is saved or the change is cancelled. How the goal is going is on Details.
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
    OceanCard(
        modifier.animateContentSize().testTag("goal settings"),
        color = Ocean.Elevated,
        padding = 16.dp,
        spacing = 14.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(painterResource(R.drawable.ic_flag), contentDescription = null, tint = Ocean.Sky, modifier = Modifier.size(16.dp))
            Text(stringResource(title), style = OceanType.LabelMedium, color = Ocean.Sky, modifier = Modifier.weight(1f))
            if (!editing && active != null) {
                Text(stringResource(R.string.since, Formats.date(active.startDate)), style = OceanType.LabelSmall, color = Ocean.Mist)
            }
        }
        when {
            editing -> GoalForm(
                current = active,
                today = state.today,
                onSave = {
                    onSetGoal(it)
                    editing = false
                },
                onCancel = { editing = false },
            )
            active == null -> {
                Text(stringResource(R.string.no_goal_set), style = OceanType.LabelSmall, color = Ocean.Mist)
                OceanButton(
                    stringResource(R.string.set_goal),
                    onClick = { editing = true },
                    modifier = Modifier.fillMaxWidth().testTag("set goal"),
                )
            }
            else -> {
                Text(Formats.goal(active).resolve(), style = BoxFigure, color = Ocean.Ice)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OceanButton(
                        stringResource(R.string.change_goal),
                        onClick = { editing = true },
                        modifier = Modifier.weight(1f).testTag("change goal"),
                    )
                    OceanButton(
                        stringResource(R.string.end_goal),
                        onClick = onEndGoal,
                        modifier = Modifier.weight(1f).testTag("end goal"),
                        look = ButtonLook.DANGER,
                    )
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
    val invalid = (result as? GoalFormResult.Invalid)?.takeIf { submitted }

    Column(Modifier.testTag("goal form"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(if (current == null) R.string.goal_form_intro_new else R.string.goal_form_intro_change),
            style = OceanType.LabelSmall,
            color = Ocean.Mist,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GoalType.entries.forEach { option ->
                TypeChoice(
                    text = Formats.goalType(option).resolve(),
                    selected = type == option,
                    onClick = {
                        if (option != type) {
                            type = option
                            amount = defaultAmount(option)
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("type ${option.name.lowercase()}"),
                )
            }
        }
        NumberBox(
            label = stringResource(R.string.target_weight_label),
            value = target,
            onValueChange = { target = it },
            unit = stringResource(R.string.unit_kg),
            fieldModifier = Modifier.testTag("goal target"),
            container = Ocean.Abyss,
            error = invalid?.targetError?.let { Formats.problem(it).resolve() },
            keyboardType = KeyboardType.Decimal,
        )
        val maintain = type == GoalType.MAINTAIN
        NumberBox(
            label = stringResource(if (maintain) R.string.allowed_range_label else R.string.planned_rate_label),
            value = amount,
            onValueChange = { amount = it },
            unit = stringResource(if (maintain) R.string.unit_kg else R.string.unit_kg_per_week),
            fieldModifier = Modifier.testTag("goal amount"),
            container = Ocean.Abyss,
            error = invalid?.amountError?.let { Formats.problem(it).resolve() },
            keyboardType = KeyboardType.Decimal,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OceanButton(
                stringResource(R.string.save_goal),
                onClick = {
                    submitted = true
                    (result as? GoalFormResult.Valid)?.let { onSave(it.goal) }
                },
                modifier = Modifier.weight(1f).testTag("save goal"),
            )
            OceanButton(
                stringResource(R.string.cancel),
                onClick = onCancel,
                modifier = Modifier.weight(1f).testTag("cancel goal"),
                look = ButtonLook.SECONDARY,
            )
        }
    }
}

/** One of Lose, Maintain and Gain; the chosen one is lit in sky blue. */
@Composable
private fun TypeChoice(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.height(36.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Ocean.CyanSoft else Ocean.Abyss,
        contentColor = if (selected) Ocean.Sky else Ocean.Mist,
        border = BorderStroke(1.dp, if (selected) Ocean.Sky else Ocean.Border),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text, style = OceanType.LabelSmall)
        }
    }
}

private fun defaultAmount(type: GoalType) =
    Formats.kg(if (type == GoalType.MAINTAIN) Goal.DEFAULT_RANGE_GRAMS else Goal.DEFAULT_RATE_GRAMS)

private fun amountOf(goal: Goal) =
    Formats.kg(if (goal.type == GoalType.MAINTAIN) goal.rangeGrams else goal.weeklyRateGrams)
