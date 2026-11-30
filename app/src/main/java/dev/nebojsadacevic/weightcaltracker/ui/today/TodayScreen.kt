package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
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
    EntryCard("Weight", logged = average != null, onClick = onAdd) {
        if (average != null) {
            BigValue("${Formats.kg(average)} kg")
            if (weighIns.size > 1) {
                Detail("Average of ${weighIns.size} weigh-ins")
            }
            HorizontalDivider(Modifier.padding(top = 8.dp))
            weighIns.forEach { weighIn -> WeighInRow(weighIn, onClick = { onEdit(weighIn) }) }
        } else {
            NotLogged()
            val previous = lastWeighed?.averageGrams
            if (previous != null) {
                Detail(
                    "Last: ${Formats.kg(previous)} kg, " +
                        Formats.relativeDate(lastWeighed.date, state.today)
                )
            }
        }
    }
}

@Composable
fun WeighInRow(weighIn: WeighIn, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Edit", onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        val bodyFat = weighIn.bodyFatTenths?.let { "   ${Formats.tenths(it)} % fat" }.orEmpty()
        Text(
            "${Formats.time(weighIn.measuredAt)}   ${Formats.kg(weighIn.grams)} kg$bodyFat",
            style = MaterialTheme.typography.bodyLarge,
        )
        weighIn.note?.let { Detail(it) }
    }
}

@Composable
private fun CaloriesCard(today: DaySummary?, onClick: () -> Unit) {
    val calories = today?.calories
    EntryCard("Calories", logged = calories != null, onClick = onClick) {
        if (calories != null) {
            BigValue("${calories.kcal} kcal")
            if (Formats.isCalculation(calories.expression)) Detail(calories.expression)
        } else {
            NotLogged()
        }
    }
}

@Composable
private fun EntryCard(
    title: String,
    logged: Boolean,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    painterResource(R.drawable.ic_add),
                    contentDescription = if (logged) "Add to $title" else "Log $title",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            content()
        }
    }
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
