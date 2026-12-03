package dev.nebojsadacevic.weightcaltracker.ui.goal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.domain.DirectionalProgress
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalFormResult
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.MaintainProgress
import dev.nebojsadacevic.weightcaltracker.domain.StatSettings
import dev.nebojsadacevic.weightcaltracker.domain.buildGoal
import dev.nebojsadacevic.weightcaltracker.domain.goalProgress
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.LogUiState
import dev.nebojsadacevic.weightcaltracker.ui.today.Detail

/** The active goal with how it is going, a form to set or change it, and the earlier goals. */
@Composable
fun GoalScreen(
    state: LogUiState,
    goals: List<Goal>?,
    settings: StatSettings?,
    onSetGoal: (Goal) -> Unit,
    onEndGoal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val days = state.days ?: return
    if (goals == null || settings == null) return
    val active = goals.firstOrNull { it.active }
    var editing by rememberSaveable { mutableStateOf(false) }
    val progress = remember(active, days, state.today, settings) {
        active?.let { goalProgress(it, days, state.today, settings) }
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (active == null || editing) {
            GoalForm(
                current = active,
                today = state.today,
                onSave = {
                    onSetGoal(it)
                    editing = false
                },
                onCancel = if (active != null) ({ editing = false }) else null,
            )
        } else {
            GoalCard(active, progress, onChange = { editing = true }, onEnd = onEndGoal)
        }
        val earlier = goals.filter { !it.active }.asReversed()
        if (earlier.isNotEmpty()) EarlierGoals(earlier)
    }
}

@Composable
private fun Card(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    ElevatedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun GoalForm(current: Goal?, today: java.time.LocalDate, onSave: (Goal) -> Unit, onCancel: (() -> Unit)?) {
    var type by rememberSaveable { mutableStateOf(current?.type ?: GoalType.LOSE) }
    var target by rememberSaveable { mutableStateOf(current?.let { Formats.kg(it.targetGrams) } ?: "") }
    var amount by rememberSaveable { mutableStateOf(current?.let { amountOf(it) } ?: defaultAmount(GoalType.LOSE)) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val result = buildGoal(type, target, amount, today)
    val invalid = result as? GoalFormResult.Invalid

    Card(if (current == null) "Set a goal" else "Change goal", Modifier.testTag("goal form")) {
        Text(
            if (current == null) "Choose what you are working towards." else "Saving starts a new goal today and keeps the old one in the history.",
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
                    label = { Text(option.label()) },
                    modifier = Modifier.testTag("type ${option.name.lowercase()}"),
                )
            }
        }
        OutlinedTextField(
            value = target,
            onValueChange = { target = it },
            label = { Text("Target weight (kg)") },
            isError = submitted && invalid?.targetError != null,
            supportingText = { if (submitted) invalid?.targetError?.let { Text(it) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("goal target"),
        )
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            label = { Text(if (type == GoalType.MAINTAIN) "Allowed range ± (kg)" else "Planned rate (kg per week)") },
            isError = submitted && invalid?.amountError != null,
            supportingText = { if (submitted) invalid?.amountError?.let { Text(it) } },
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
            ) { Text("Save goal") }
            if (onCancel != null) OutlinedButton(onClick = onCancel) { Text("Cancel") }
        }
    }
}

private fun GoalType.label() = when (this) {
    GoalType.LOSE -> "Lose"
    GoalType.MAINTAIN -> "Maintain"
    GoalType.GAIN -> "Gain"
}

private fun defaultAmount(type: GoalType) =
    Formats.kg(if (type == GoalType.MAINTAIN) Goal.DEFAULT_RANGE_GRAMS else Goal.DEFAULT_RATE_GRAMS)

private fun amountOf(goal: Goal) =
    Formats.kg(if (goal.type == GoalType.MAINTAIN) goal.rangeGrams else goal.weeklyRateGrams)

@Composable
private fun GoalCard(goal: Goal, progress: GoalProgress?, onChange: () -> Unit, onEnd: () -> Unit) {
    Card("Goal", Modifier.testTag("goal progress")) {
        Text(Formats.goal(goal), style = MaterialTheme.typography.headlineSmall)
        Detail("Since ${Formats.date(goal.startDate)}")
        when (progress) {
            null -> Detail("Log a weigh-in to see how it is going.")
            is GoalProgress.Directional -> DirectionalDetails(goal, progress.progress)
            is GoalProgress.Maintain -> MaintainDetails(progress.progress)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            OutlinedButton(onClick = onChange, modifier = Modifier.testTag("change goal")) { Text("Change goal") }
            OutlinedButton(onClick = onEnd, modifier = Modifier.testTag("end goal")) { Text("End goal") }
        }
    }
}

@Composable
private fun DirectionalDetails(goal: Goal, p: DirectionalProgress) {
    Text(
        when {
            p.reached -> "Target reached"
            else -> p.status?.let(Formats::rateStatus) ?: "Needs more weigh-ins"
        },
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.testTag("goal status"),
    )
    Line("Started at", "${Formats.kg(p.startGrams)} kg")
    Line("Trend weight now", "${Formats.kg(p.trendGrams)} kg")
    Line("Planned for today", "${Formats.kg(p.plannedGrams)} kg")
    Line("Done", Formats.signedKg(p.doneGrams).removePrefix("+"))
    Line("Remaining", "${Formats.kg(p.remainingGrams)} kg")
    p.actualGramsPerWeek?.let {
        val signed = if (goal.type == GoalType.LOSE) -it else it
        Line("Current rate", Formats.weeklyRate(signed))
    }
    Line("Planned rate", "${Formats.kg(goal.weeklyRateGrams)} kg/week")
    if (!p.reached) {
        Line("Reached at current rate", p.dateAtCurrentRate?.let(Formats::date) ?: "No estimate")
        Line("Reached as planned", p.dateAsPlanned?.let(Formats::date) ?: "No estimate")
    }
}

@Composable
private fun MaintainDetails(p: MaintainProgress) {
    Text(
        if (p.inRange) "Inside the range" else "Outside the range",
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.testTag("goal status"),
    )
    Line("Trend weight now", "${Formats.kg(p.trendGrams)} kg")
    Line("From the target", Formats.signedKg(p.offTargetGrams))
    if (p.headingOut) Detail("At the current rate the weight is heading further out of the range.")
}

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun EarlierGoals(goals: List<Goal>) {
    Card("Earlier goals", Modifier.testTag("earlier goals")) {
        goals.forEach { goal ->
            val end = goal.endDate?.let(Formats::shortDate) ?: ""
            Line(Formats.goal(goal), "${Formats.shortDate(goal.startDate)} – $end")
        }
    }
}
