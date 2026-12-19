package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.Expression
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.components.EntryBadge
import dev.nebojsadacevic.weightcaltracker.ui.components.EntryCard
import dev.nebojsadacevic.weightcaltracker.ui.components.EntryFigure
import dev.nebojsadacevic.weightcaltracker.ui.components.EntryList
import dev.nebojsadacevic.weightcaltracker.ui.components.NoEntries
import dev.nebojsadacevic.weightcaltracker.ui.components.SectionHeader
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.settings.SwitchRow
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

/**
 * One day's calorie entries, newest first, with their total, and a switch that marks all of
 * them as a guess. It is on while every entry is one.
 */
@Composable
fun CalorieDayScreen(
    state: DayUiState,
    onAdd: () -> Unit,
    onEdit: (CalorieEntry) -> Unit,
    onDayGuess: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val day = state.day
    val total = day?.totalKcal

    EntryList(stringResource(R.string.add_entry), onAdd, modifier) {
        item(key = "total") {
            SectionHeader(stringResource(R.string.total)) {
                total?.let { Text(Formats.kcal(it, day.guessed).resolve(), style = EntryFigure, color = Ocean.Ice) }
            }
        }
        if (total == null) {
            item { NoEntries(stringResource(R.string.no_calories_on_day)) }
        } else {
            item(key = "guess") {
                SwitchRow(
                    title = stringResource(R.string.day_is_a_guess),
                    hint = stringResource(R.string.day_is_a_guess_hint),
                    on = day.allGuessed,
                    onChange = onDayGuess,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp).testTag("day guess"),
                )
            }
        }
        items(day?.calories.orEmpty(), key = { it.id }) { entry ->
            CalorieCard(entry, onClick = { onEdit(entry) })
        }
    }
}

/** A calorie entry: a meal badge, the calories, and the meal and calculation below them. */
@Composable
private fun CalorieCard(entry: CalorieEntry, onClick: () -> Unit) {
    EntryCard(onClick, PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        EntryBadge(Modifier.size(40.dp)) {
            Icon(painterResource(R.drawable.ic_restaurant), contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(Formats.kcal(entry.kcal, entry.guess).resolve(), style = EntryFigure)
            entry.note?.let { Text(it, style = OceanType.LabelSmall, color = Ocean.Mist) }
            if (Expression.isCalculation(entry.expression)) {
                Text(entry.expression, style = OceanType.LabelSmall, color = Ocean.Mist)
            }
        }
    }
}
