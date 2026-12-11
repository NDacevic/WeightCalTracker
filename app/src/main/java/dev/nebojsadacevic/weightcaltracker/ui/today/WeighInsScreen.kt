package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.ui.components.Detail
import dev.nebojsadacevic.weightcaltracker.ui.components.EntryList
import dev.nebojsadacevic.weightcaltracker.ui.components.EntryRow
import dev.nebojsadacevic.weightcaltracker.ui.components.NoEntries
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.ui.Formats

/** Today's weigh-ins, each opening for editing, and a button to add another. */
@Composable
fun WeighInsScreen(
    state: DayUiState,
    onAdd: () -> Unit,
    onEdit: (WeighIn) -> Unit,
    modifier: Modifier = Modifier,
) {
    val weighIns = state.day?.weighIns.orEmpty()

    EntryList(stringResource(R.string.add_weigh_in), onAdd, modifier) {
        if (weighIns.isEmpty()) {
            item { NoEntries(stringResource(R.string.no_weigh_ins_today)) }
        }
        items(weighIns, key = { it.id }) { weighIn ->
            WeighInRow(weighIn, onClick = { onEdit(weighIn) }, horizontalPadding = 16.dp)
            HorizontalDivider()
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
    EntryRow(onClick, modifier, horizontalPadding) {
        val time = Formats.time(weighIn.measuredAt)
        val kg = Formats.kg(weighIn.grams)
        Text(
            weighIn.bodyFatTenths?.let { stringResource(R.string.weigh_in_row_with_fat, time, kg, Formats.tenths(it)) }
                ?: stringResource(R.string.weigh_in_row, time, kg),
            style = MaterialTheme.typography.bodyLarge,
        )
        weighIn.note?.let { Detail(it) }
    }
}
