package dev.nebojsadacevic.weightcaltracker.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.today.WeighInRow
import java.time.LocalDate
import java.time.YearMonth

private val DATE_WIDTH = 76.dp

/** Wide enough for two digits. */
private val DAY_NUMBER_WIDTH = 20.dp

/**
 * Logged days, newest first, grouped by month.
 *
 * @param pickingMonth whether the "jump to month" dialog is open.
 */
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    pickingMonth: Boolean,
    onPickingMonthDone: () -> Unit,
    onAddWeight: (LocalDate) -> Unit,
    onEditWeight: (WeighIn) -> Unit,
    onAddCalories: (LocalDate) -> Unit,
    onShowCalories: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.isEmpty) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.nothing_logged_yet))
        }
        return
    }
    val listState = rememberLazyListState()
    var jumpTo by remember { mutableStateOf<YearMonth?>(null) }
    // The day whose several weigh-ins are being listed, as an epoch day.
    var openDay by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(jumpTo) {
        val target = jumpTo ?: return@LaunchedEffect
        // The rows are the list's items, so the header's row is its place in the list.
        val index = state.indexOf(target)
        if (index >= 0) listState.scrollToItem(index)
        jumpTo = null
    }

    LazyColumn(modifier.fillMaxSize(), state = listState) {
        state.rows.forEach { row ->
            when (row) {
                is HistoryRow.Month -> stickyHeader(key = row.month.toString()) {
                    MonthHeader(row.month)
                }
                is HistoryRow.Day -> item(key = row.day.date.toEpochDay()) {
                    val day = row.day
                    DayRow(
                        day = day,
                        onWeight = {
                            when (day.weighIns.size) {
                                0 -> onAddWeight(day.date)
                                1 -> onEditWeight(day.weighIns.single())
                                else -> openDay = day.date.toEpochDay()
                            }
                        },
                        onCalories = {
                            if (day.calories.isEmpty()) onAddCalories(day.date)
                            else onShowCalories(day.date)
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    openDay?.let { state.day(LocalDate.ofEpochDay(it)) }?.let { day ->
        AlertDialog(
            onDismissRequest = { openDay = null },
            title = { Text(Formats.date(day.date)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    day.weighIns.forEach { weighIn ->
                        WeighInRow(weighIn, onClick = { openDay = null; onEditWeight(weighIn) })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { openDay = null; onAddWeight(day.date) }) {
                    Text(stringResource(R.string.add_another))
                }
            },
            dismissButton = { TextButton(onClick = { openDay = null }) { Text(stringResource(R.string.close)) } },
        )
    }

    if (pickingMonth) {
        MonthPicker(
            years = state.years,
            onPick = { jumpTo = it; onPickingMonthDone() },
            onDismiss = onPickingMonthDone,
        )
    }
}

@Composable
private fun MonthHeader(month: YearMonth) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                Formats.month(month.atDay(1)),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun DayRow(day: DaySummary, onWeight: () -> Unit, onCalories: () -> Unit) {
    Column(Modifier.padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DayLabel(day.date)
            ValueCell(
                value = day.averageGrams?.let { Formats.kgText(it).resolve() },
                placeholder = stringResource(R.string.add_weight_placeholder),
                onClick = onWeight,
                modifier = Modifier.weight(1f),
            )
            ValueCell(
                value = day.totalKcal?.let { stringResource(R.string.kcal_value, it) },
                placeholder = stringResource(R.string.add_kcal_placeholder),
                onClick = onCalories,
                modifier = Modifier.weight(1f),
            )
        }
        val weighIns = pluralStringResource(R.plurals.weigh_ins, day.weighIns.size, day.weighIns.size)
        val bodyFat = day.weighIns.mapNotNull { it.bodyFatTenths }.lastOrNull()
            ?.let { stringResource(R.string.body_fat_percent, Formats.tenths(it)) }
        val details = buildList {
            if (day.weighIns.size > 1) add(weighIns)
            bodyFat?.let(::add)
            day.weighIns.mapNotNull { it.note }.forEach { add(it) }
        }
        // Under the whole row, from the left edge of the date, so it has the most room.
        if (details.isNotEmpty()) {
            Text(
                details.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clickable(onClick = onWeight)
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            )
        }
    }
}

/**
 * The day number, then the weekday. The numbers are right-aligned in a column of their
 * own, so a one-digit day is as far from the weekday as a two-digit one, and the weekdays
 * all start at the same place.
 */
@Composable
private fun DayLabel(date: LocalDate) {
    Row(
        Modifier
            .width(DATE_WIDTH)
            .padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            Formats.dayNumber(date),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.width(DAY_NUMBER_WIDTH),
        )
        Spacer(Modifier.width(8.dp))
        Text(Formats.weekday(date), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ValueCell(
    value: String?,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(
            value ?: placeholder,
            style = if (value != null) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = if (value != null) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.outline
            },
            textAlign = TextAlign.End,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

/** Lists every month that has data, one year per block. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthPicker(
    years: List<PickerYear>,
    onPick: (YearMonth) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.jump_to_month)) },
        text = {
            LazyColumn(Modifier.height(400.dp)) {
                items(years) { (year, inYear) ->
                    Text(year.toString(), style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        Modifier.padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        inYear.forEach { month ->
                            AssistChip(
                                onClick = { onPick(month) },
                                label = { Text(Formats.shortMonth(month.atDay(1))) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
