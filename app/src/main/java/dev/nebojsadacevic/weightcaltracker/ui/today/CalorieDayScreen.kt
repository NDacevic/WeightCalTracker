package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.components.Detail
import dev.nebojsadacevic.weightcaltracker.ui.components.EntryList
import dev.nebojsadacevic.weightcaltracker.ui.components.EntryRow
import dev.nebojsadacevic.weightcaltracker.ui.components.NoEntries
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.Expression

/** One day's calorie entries with their total. */
@Composable
fun CalorieDayScreen(
    state: DayUiState,
    onAdd: () -> Unit,
    onEdit: (CalorieEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val day = state.day
    val total = day?.totalKcal

    EntryList(stringResource(R.string.add_entry), onAdd, modifier) {
        if (total == null) {
            item { NoEntries(stringResource(R.string.no_calories_on_day)) }
        } else {
            item(key = "total") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.total), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.kcal_value, total), style = MaterialTheme.typography.headlineSmall)
                }
                HorizontalDivider()
            }
        }
        items(day?.calories.orEmpty(), key = { it.id }) { entry ->
            EntryRow(onClick = { onEdit(entry) }, horizontalPadding = 16.dp) {
                Text(stringResource(R.string.kcal_value, entry.kcal), style = MaterialTheme.typography.bodyLarge)
                if (Expression.isCalculation(entry.expression)) Detail(entry.expression)
                entry.note?.let { Detail(it) }
            }
            HorizontalDivider()
        }
    }
}
