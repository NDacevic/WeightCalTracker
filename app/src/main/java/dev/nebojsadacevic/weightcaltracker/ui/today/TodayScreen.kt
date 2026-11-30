package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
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

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(Formats.date(state.today), style = MaterialTheme.typography.headlineSmall)
        WeightCard(today, lastWeighed, state, onAddWeight, onShowWeighIns)
        CaloriesCard(today, onAddCalories, onShowCalories)
    }
}

@Composable
private fun WeightCard(
    today: DaySummary?,
    lastWeighed: DaySummary?,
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
            WeighInCount(weighIns.size, onShowWeighIns)
        } else {
            NotLogged()
            val previous = lastWeighed?.averageGrams
            if (previous != null) {
                Detail(Formats.lastWeight(previous, lastWeighed.date, state.today))
            }
            TapToLog()
        }
    }
}

/** How many weigh-ins make up the average. Opens the list of them. */
@Composable
private fun WeighInCount(count: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(vertical = 8.dp)) {
        Text(
            if (count == 1) "1 weigh-in" else "$count weigh-ins",
            style = MaterialTheme.typography.titleMedium,
        )
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
    }
}

@Composable
private fun CaloriesCard(today: DaySummary?, onAdd: () -> Unit, onShowDay: () -> Unit) {
    val total = today?.totalKcal
    // An empty day goes straight to entering a number, a logged one to its entries.
    EntryCard(
        title = "Calories",
        onClick = if (total == null) onAdd else onShowDay,
        onClickLabel = if (total == null) "Log calories" else "Show entries",
        modifier = Modifier.testTag("calories card"),
        opensExisting = total != null,
    ) {
        if (total != null) {
            BigValue("$total kcal")
        } else {
            NotLogged()
            TapToLog()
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
    /** Shows a chevron: tapping opens what is already there. */
    opensExisting: Boolean = false,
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (opensExisting) Chevron()
            }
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
internal fun Detail(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
