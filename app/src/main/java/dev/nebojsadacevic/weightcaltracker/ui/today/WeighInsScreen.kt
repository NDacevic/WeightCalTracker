package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.components.EntryBadge
import dev.nebojsadacevic.weightcaltracker.ui.components.EntryCard
import dev.nebojsadacevic.weightcaltracker.ui.components.EntryFigure
import dev.nebojsadacevic.weightcaltracker.ui.components.EntryList
import dev.nebojsadacevic.weightcaltracker.ui.components.NoEntries
import dev.nebojsadacevic.weightcaltracker.ui.components.SectionHeader
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

/** Today's weigh-ins, newest first, each opening for editing, and a button to add another. */
@Composable
fun WeighInsScreen(
    state: DayUiState,
    onAdd: () -> Unit,
    onEdit: (WeighIn) -> Unit,
    modifier: Modifier = Modifier,
) {
    val day = state.day
    val weighIns = day?.weighIns.orEmpty().asReversed()

    EntryList(stringResource(R.string.add_weigh_in), onAdd, modifier) {
        item(key = "header") {
            SectionHeader(stringResource(R.string.logged_today)) {
                day?.averageGrams?.let {
                    Text(
                        stringResource(R.string.average_short, Formats.kgText(it).resolve()),
                        style = OceanType.LabelSmall,
                        color = Ocean.Mist,
                    )
                }
            }
        }
        if (weighIns.isEmpty()) {
            item { NoEntries(stringResource(R.string.no_weigh_ins_today)) }
        }
        items(weighIns, key = { it.id }) { weighIn ->
            WeighInCard(weighIn, onClick = { onEdit(weighIn) })
        }
    }
}

/** A weigh-in: the time on a badge, the weight and body fat, and the note below them. */
@Composable
fun WeighInCard(weighIn: WeighIn, onClick: () -> Unit, modifier: Modifier = Modifier) {
    EntryCard(onClick, PaddingValues(12.dp), modifier) {
        EntryBadge {
            Text(
                Formats.time(weighIn.measuredAt),
                style = OceanType.LabelSmall.copy(fontFamily = Headline),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(Formats.kgText(weighIn.grams).resolve(), style = EntryFigure, modifier = Modifier.alignByBaseline())
                weighIn.bodyFatTenths?.let {
                    Text(
                        stringResource(R.string.body_fat_value, Formats.tenths(it)),
                        style = OceanType.LabelSmall,
                        color = Ocean.Mist,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
            }
            weighIn.note?.let { Text(it, style = OceanType.LabelSmall, color = Ocean.Mist) }
        }
    }
}
