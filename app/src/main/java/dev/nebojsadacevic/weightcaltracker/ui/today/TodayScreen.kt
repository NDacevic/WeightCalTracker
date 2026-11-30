package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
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
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.LogUiState

@Composable
fun TodayScreen(
    state: LogUiState,
    onAddWeight: () -> Unit,
    onEditWeight: (WeighIn) -> Unit,
    onEditCalories: () -> Unit,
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
        WeightCard(today, lastWeighed, state, onAddWeight, onEditWeight)
        CaloriesCard(today, onEditCalories)
    }
}

@Composable
private fun WeightCard(
    today: DaySummary?,
    lastWeighed: DaySummary?,
    state: LogUiState,
    onAdd: () -> Unit,
    onEdit: (WeighIn) -> Unit,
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
            if (weighIns.size > 1) {
                Detail("Average of ${weighIns.size} weigh-ins")
            }
            HorizontalDivider(Modifier.padding(top = 8.dp))
            weighIns.forEach { weighIn -> WeighInRow(weighIn, onClick = { onEdit(weighIn) }) }
            TextButton(
                onClick = onAdd,
                contentPadding = ButtonDefaults.TextButtonWithIconContentPadding,
            ) {
                Icon(
                    painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text("Add weigh-in")
            }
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

@Composable
fun WeighInRow(weighIn: WeighIn, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Edit", onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val bodyFat = weighIn.bodyFatTenths?.let { "   ${Formats.tenths(it)} % fat" }.orEmpty()
            Text(
                "${Formats.time(weighIn.measuredAt)}   ${Formats.kg(weighIn.grams)} kg$bodyFat",
                style = MaterialTheme.typography.bodyLarge,
            )
            weighIn.note?.let { Detail(it) }
        }
        Chevron()
    }
}

@Composable
private fun CaloriesCard(today: DaySummary?, onClick: () -> Unit) {
    val calories = today?.calories
    EntryCard(
        title = "Calories",
        onClick = onClick,
        onClickLabel = if (calories != null) "Edit calories" else "Log calories",
        modifier = Modifier.testTag("calories card"),
        opensExisting = calories != null,
    ) {
        if (calories != null) {
            BigValue("${calories.kcal} kcal")
            if (Formats.isCalculation(calories.expression)) Detail(calories.expression)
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
private fun Chevron() {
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
private fun Detail(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
