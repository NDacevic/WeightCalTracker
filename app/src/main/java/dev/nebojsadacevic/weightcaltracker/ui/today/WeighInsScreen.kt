package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.LogUiState

/** Today's weigh-ins, each opening for editing, and a button to add another. */
@Composable
fun WeighInsScreen(
    state: LogUiState,
    onAdd: () -> Unit,
    onEdit: (WeighIn) -> Unit,
    modifier: Modifier = Modifier,
) {
    val days = state.days ?: return
    val weighIns = days.firstOrNull { it.date == state.today }?.weighIns.orEmpty()

    Column(modifier.fillMaxSize()) {
        Button(
            onClick = onAdd,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(min = 56.dp),
        ) {
            Text("Add weigh-in", style = MaterialTheme.typography.titleMedium)
        }
        LazyColumn(Modifier.weight(1f)) {
            if (weighIns.isEmpty()) {
                item {
                    Text(
                        "No weigh-ins today",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            items(weighIns, key = { it.id }) { weighIn ->
                WeighInRow(
                    weighIn,
                    onClick = { onEdit(weighIn) },
                    horizontalPadding = 16.dp,
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun WeighInRow(
    weighIn: WeighIn,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 0.dp,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Edit", onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = horizontalPadding, vertical = 8.dp),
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
