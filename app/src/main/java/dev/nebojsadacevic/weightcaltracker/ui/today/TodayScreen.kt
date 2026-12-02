package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.CalorieAverage
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.TrendChange
import dev.nebojsadacevic.weightcaltracker.domain.calorieAverage
import dev.nebojsadacevic.weightcaltracker.domain.trendChange
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.LogUiState

@Composable
fun TodayScreen(
    state: LogUiState,
    onAddWeight: () -> Unit,
    onShowWeighIns: () -> Unit,
    onAddCalories: () -> Unit,
    onShowCalories: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val days = state.days ?: return
    val today = days.firstOrNull { it.date == state.today }
    val lastWeighed = days.firstOrNull { it.weighIns.isNotEmpty() && it.date <= state.today }
    val trend = remember(days, state.today) {
        trendChange(days.filter { it.date <= state.today })
    }
    val average = remember(days, state.today) { calorieAverage(days, state.today) }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(Formats.date(state.today), style = MaterialTheme.typography.headlineSmall)
        WeightCard(today, lastWeighed, trend, state, onAddWeight, onShowWeighIns)
        CaloriesCard(today, average, onAddCalories, onShowCalories)
    }
}

@Composable
private fun WeightCard(
    today: DaySummary?,
    lastWeighed: DaySummary?,
    trend: TrendChange?,
    state: LogUiState,
    onAdd: () -> Unit,
    onShowWeighIns: () -> Unit,
) {
    val weighIns = today?.weighIns.orEmpty()
    val average = today?.averageGrams
    EntryCard(
        title = "Weight",
        onClick = onAdd,
        onClickLabel = "Add weigh-in",
        modifier = Modifier.testTag("weight card"),
    ) {
        if (average != null) {
            BigValue("${Formats.kg(average)} kg")
            EntryCount(weighIns.size, "weigh-in", "weigh-ins", onShowWeighIns)
        } else {
            NotLogged()
            val previous = lastWeighed?.averageGrams
            if (previous != null) {
                Detail(Formats.lastWeight(previous, lastWeighed.date, state.today))
            }
            TapToLog()
        }
        if (trend != null) TrendRow(trend)
    }
}

/** Which way the trend weight is heading, and by how much. */
@Composable
private fun TrendRow(trend: TrendChange) {
    val steady = kotlin.math.abs(trend.grams) < STEADY_GRAMS
    val label = if (steady) "Trend steady" else "Trend ${Formats.signedKg(trend.grams)}"
    val text = "$label over ${Formats.weighedDays(trend.values)}"
    Row(
        Modifier
            .padding(top = 4.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_trend_up),
            contentDescription = when {
                steady -> "Steady"
                trend.grams > 0 -> "Rising"
                else -> "Falling"
            },
            // The arrow points up-right; turn it right for steady and down-right for falling.
            modifier = Modifier.rotate(
                when {
                    steady -> 45f
                    trend.grams > 0 -> 0f
                    else -> 90f
                },
            ),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Detail(text)
    }
}

/** A trend change smaller than this (0.05 kg, what shows as 0.0 or 0.1) counts as steady. */
private const val STEADY_GRAMS = 50

/** How many entries make up the day's value. Opens the list of them. */
@Composable
private fun EntryCount(count: Int, one: String, many: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(vertical = 8.dp)) {
        Text(
            if (count == 1) "1 $one" else "$count $many",
            style = MaterialTheme.typography.titleMedium,
        )
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
    }
}

@Composable
private fun CaloriesCard(
    today: DaySummary?,
    average: CalorieAverage?,
    onAdd: () -> Unit,
    onShowDay: () -> Unit,
) {
    val total = today?.totalKcal
    EntryCard(
        title = "Calories",
        onClick = onAdd,
        onClickLabel = "Add entry",
        modifier = Modifier.testTag("calories card"),
    ) {
        if (total != null) {
            BigValue("$total kcal")
            EntryCount(today.calories.size, "entry", "entries", onShowDay)
        } else {
            NotLogged()
            TapToLog()
        }
        if (average != null) {
            Detail(Formats.averageKcal(average), Modifier.padding(top = 4.dp))
        }
    }
}

/** A card that can be tapped anywhere. */
@Composable
private fun EntryCard(
    title: String,
    onClick: () -> Unit,
    onClickLabel: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ElevatedCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            // Names the tap for screen readers; the card supplies the action.
            .semantics { onClick(label = onClickLabel, action = null) },
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
internal fun Chevron() {
    Icon(
        painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TapToLog() {
    Text(
        "Tap to log",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun BigValue(text: String) {
    Text(text, style = MaterialTheme.typography.displayMedium)
}

@Composable
private fun NotLogged() {
    Text(
        "Not logged today",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
internal fun Detail(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
