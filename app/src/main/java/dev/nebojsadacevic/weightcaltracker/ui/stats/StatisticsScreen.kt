package dev.nebojsadacevic.weightcaltracker.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.data.CALORIE_TARGET_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.CALORIE_WEEKS_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.CalorieAverage
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.calorieNeed
import dev.nebojsadacevic.weightcaltracker.domain.recentAverage
import dev.nebojsadacevic.weightcaltracker.domain.recentAverageWithToday
import dev.nebojsadacevic.weightcaltracker.domain.recentStart
import dev.nebojsadacevic.weightcaltracker.domain.StatSettings
import dev.nebojsadacevic.weightcaltracker.domain.StatsSummary
import dev.nebojsadacevic.weightcaltracker.domain.TrendChange
import dev.nebojsadacevic.weightcaltracker.domain.WeightAverage
import dev.nebojsadacevic.weightcaltracker.domain.statsSummary
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.LogUiState
import dev.nebojsadacevic.weightcaltracker.ui.today.Detail
import dev.nebojsadacevic.weightcaltracker.ui.today.TrendArrow
import java.time.LocalDate

/**
 * The trend weight and the settings behind it, averages, rate of change and projections.
 * Everything updates as the settings change, including while the slider is dragged.
 */
@Composable
fun StatisticsScreen(
    state: LogUiState,
    settings: StatSettings?,
    onSmoothing: (Int) -> Unit,
    onPrediction: (Int) -> Unit,
    onRecentWeight: (Int) -> Unit,
    /** The daily calorie target; null when none is set. */
    calorieTarget: Int?,
    onCalorieTarget: (Int?) -> Unit,
    /** How many weeks before this one the calorie average starts; null while being read. */
    calorieWeeks: Int?,
    onCalorieWeeks: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val days = state.days ?: return
    if (settings == null || calorieWeeks == null) return
    // The slider value while it is being dragged, before it is saved.
    var dragging by remember { mutableStateOf<Int?>(null) }
    val effective = dragging?.let { settings.copy(recentWeight = it) } ?: settings
    val summary = remember(days, state.today, effective) { statsSummary(days, state.today, effective) }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TrendCard(summary, effective)
        SettingsCard(
            settings = settings,
            weighting = effective.recentWeight,
            onSmoothing = onSmoothing,
            onPrediction = onPrediction,
            onDrag = { dragging = it },
            onDragDone = {
                dragging?.let(onRecentWeight)
                dragging = null
            },
            calorieTarget = calorieTarget,
            onCalorieTarget = onCalorieTarget,
            calorieWeeks = calorieWeeks,
            onCalorieWeeks = onCalorieWeeks,
        )
        CalorieCard(days, state.today, calorieWeeks, calorieTarget)
        AveragesCard(summary)
        ChangeCard(summary)
        RateCard(summary)
    }
}

@Composable
private fun StatCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun TrendCard(summary: StatsSummary, settings: StatSettings) {
    StatCard("Trend weight", Modifier.testTag("trend card")) {
        val trend = summary.trendGrams
        val basis = summary.basis
        if (trend == null || basis == null) {
            Text("No weigh-ins yet", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@StatCard
        }
        Text("${Formats.kg(trend)} kg", style = MaterialTheme.typography.displayMedium)
        val days = if (basis.values == 1) "1 weighed day" else "${basis.values} weighed days"
        Detail("Average of $days, ${Formats.shortDate(basis.from)} to ${Formats.shortDate(basis.to)}")
        if (basis.values < settings.smoothing) {
            Detail("Smoothing is set to ${settings.smoothing}, but only ${basis.values} are logged.")
        }
    }
}

@Composable
private fun SettingsCard(
    settings: StatSettings,
    weighting: Int,
    onSmoothing: (Int) -> Unit,
    onPrediction: (Int) -> Unit,
    onDrag: (Int) -> Unit,
    onDragDone: () -> Unit,
    calorieTarget: Int?,
    onCalorieTarget: (Int?) -> Unit,
    calorieWeeks: Int,
    onCalorieWeeks: (Int) -> Unit,
) {
    StatCard("Settings", Modifier.testTag("settings card")) {
        Stepper("Smoothing", "Weigh-in days in the trend weight", settings.smoothing, onSmoothing, "smoothing")
        Stepper("Prediction", "Weigh-in days back for the rate", settings.prediction, onPrediction, "prediction")
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Recent weighting", style = MaterialTheme.typography.bodyLarge)
                Detail("How much newer weigh-ins count in the trend weight")
            }
            Text("$weighting %", style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("weighting value"))
        }
        Slider(
            value = weighting.toFloat(),
            onValueChange = { onDrag(it.toInt()) },
            onValueChangeFinished = onDragDone,
            valueRange = 0f..100f,
            modifier = Modifier
                .testTag("weighting slider")
                .semantics { contentDescription = "Recent weighting" },
        )
        Text(
            "Calories",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 12.dp),
        )
        Stepper(
            "Weeks", "Weeks before this one in the calorie average",
            calorieWeeks, onCalorieWeeks, "calorie weeks", CALORIE_WEEKS_RANGE,
        )
        CalorieTargetField(calorieTarget, onCalorieTarget)
    }
}

/** A number within [range] (1 to 60 unless given) that can be stepped with the buttons or typed. */
@Composable
private fun Stepper(
    label: String,
    hint: String,
    value: Int,
    onChange: (Int) -> Unit,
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
            onClick = { onChange((value - 1).coerceIn(range)) },
            enabled = value > range.first,
            modifier = Modifier.testTag("$tag minus"),
        ) { Icon(painterResource(R.drawable.ic_remove), "Decrease $label") }
        OutlinedTextField(
            value = text,
            onValueChange = { new ->
                text = new.filter(Char::isDigit).take(range.last.toString().length)
                text.toIntOrNull()?.takeIf { it in range }?.let(onChange)
            },
            isError = !valid,
            supportingText = { if (!valid) Text("${range.first} to ${range.last}") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(76.dp).testTag("$tag value"),
        )
        IconButton(
            onClick = { onChange((value + 1).coerceIn(range)) },
            enabled = value < range.last,
            modifier = Modifier.testTag("$tag plus"),
        ) { Icon(painterResource(R.drawable.ic_add), "Increase $label") }
    }
}

/** The calories to eat per day, typed in; empty means no target. */
@Composable
private fun CalorieTargetField(target: Int?, onChange: (Int?) -> Unit) {
    var text by remember(target) { mutableStateOf(target?.toString() ?: "") }
    OutlinedTextField(
        value = text,
        onValueChange = { new ->
            text = new.filter(Char::isDigit).take(CALORIE_TARGET_RANGE.last.toString().length)
            // Empty, or too small to be a target, removes it.
            onChange(text.toIntOrNull()?.takeIf { it in CALORIE_TARGET_RANGE })
        },
        label = { Text("Daily calorie target") },
        suffix = { Text("kcal") },
        supportingText = { Text("What you intend to eat per day. Leave empty for none.") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("calorie target field"),
    )
}

/** The calorie average the Today card shows, so the effect of the settings above can be seen. */
@Composable
private fun CalorieCard(days: List<DaySummary>, today: LocalDate, weeks: Int, target: Int?) {
    val average = remember(days, today, weeks) { recentAverage(days, today, weeks) }
    val withToday = remember(days, today, weeks) { recentAverageWithToday(days, today, weeks) }
    val need = remember(days, today, weeks, target) { target?.let { calorieNeed(days, today, it, weeks) } }
    StatCard("Calorie average", Modifier.testTag("calorie average card")) {
        val text = Formats.averageKcal(average, withToday)
        if (text == null) {
            Text("No calories logged yet", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(text, style = MaterialTheme.typography.displaySmall)
        }
        need?.let { Text(Formats.calorieNeed(it), style = MaterialTheme.typography.titleMedium) }
        val covered = (withToday ?: average)?.days
        Detail(
            "From Monday ${Formats.shortDate(recentStart(today, weeks))}" +
                (covered?.let { ", ${if (it == 1) "1 logged day" else "$it logged days"}" } ?: "") +
                ". The first figure leaves today out, the second has it in. Days without an entry are skipped.",
        )
    }
}

@Composable
private fun AveragesCard(summary: StatsSummary) {
    StatCard("Averages", Modifier.testTag("averages card")) {
        Row(Modifier.fillMaxWidth()) {
            Detail("Last", Modifier.weight(0.6f))
            Detail("Weight", Modifier.weight(1f))
            Detail("Calories", Modifier.weight(1f))
        }
        summary.weightAverages.zip(summary.calorieAverages).forEach { (weight, calories) ->
            val window = weight.first
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text("$window", Modifier.weight(0.6f), style = MaterialTheme.typography.bodyLarge)
                Text(weightText(weight.second, window), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(calorieText(calories.second, window), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Detail("Days without an entry are skipped. Calories leave out today. Where fewer days are logged than asked for, their number is in brackets.")
    }
}

private fun weightText(average: WeightAverage?, window: Int): String = when {
    average == null -> "–"
    average.values < window -> "${Formats.kg(average.grams)} kg (${average.values})"
    else -> "${Formats.kg(average.grams)} kg"
}

private fun calorieText(average: CalorieAverage?, window: Int): String = when {
    average == null -> "–"
    average.days < window -> "${average.kcal} kcal (${average.days})"
    else -> "${average.kcal} kcal"
}

@Composable
private fun ChangeCard(summary: StatsSummary) {
    StatCard("Change in trend weight", Modifier.testTag("change card")) {
        summary.changes.forEach { (window, change) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Over $window values", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                if (change != null) {
                    TrendArrow(change)
                    Text(changeText(change, window), style = MaterialTheme.typography.bodyLarge)
                } else {
                    Text("–", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

private fun changeText(change: TrendChange, window: Int): String {
    val amount = if (change.steady) "Steady" else Formats.signedKg(change.grams)
    return if (change.values < window) "$amount (${change.values})" else amount
}

@Composable
private fun RateCard(summary: StatsSummary) {
    StatCard("Rate and projection", Modifier.testTag("rate card")) {
        val rate = summary.rate
        if (rate == null) {
            Detail("Needs at least 2 weighed days.")
            return@StatCard
        }
        Text(Formats.weeklyRate(rate.gramsPerWeek), style = MaterialTheme.typography.displaySmall)
        Detail("Trend over ${rate.values} weighed days, ${Formats.shortDate(rate.from)} to ${Formats.shortDate(rate.to)}")
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            summary.projections.forEach { projection ->
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        "In ${projection.weeks} weeks (${Formats.shortDate(projection.date)})",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text("${Formats.kg(projection.grams)} kg", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        Detail("A straight line from the latest weigh-in, less reliable the further ahead. Low settings react to daily ups and downs and can give extreme numbers.")
    }
}
