package dev.nebojsadacevic.weightcaltracker.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import dev.nebojsadacevic.weightcaltracker.ui.today.WeighInCard
import java.time.LocalDate
import java.time.YearMonth

/**
 * Logged days, newest first, grouped by month (redesign_docs/history.md). Each day is a date
 * tile and a card; this month and the last are open, older months are one row each until
 * tapped.
 *
 * @param pickingMonth whether the "jump to month" dialog is open.
 * @param onToggleMonth a month's row was tapped, to open or close it.
 * @param onOpenMonth a month was picked to jump to, so it should be open.
 */
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    pickingMonth: Boolean,
    onPickingMonthDone: () -> Unit,
    onToggleMonth: (YearMonth) -> Unit,
    onOpenMonth: (YearMonth) -> Unit,
    onAddWeight: (LocalDate) -> Unit,
    onEditWeight: (WeighIn) -> Unit,
    onAddCalories: (LocalDate) -> Unit,
    onShowCalories: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.isEmpty) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.nothing_logged_yet), style = OceanType.LabelMedium, color = Ocean.Mist)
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

    LazyColumn(
        modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        state = listState,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.rows.forEachIndexed { index, row ->
            when (row) {
                is HistoryRow.Month -> if (row.open) {
                    stickyHeader(key = row.month.toString()) {
                        MonthHeader(row, first = index == 0) { onToggleMonth(row.month) }
                    }
                } else {
                    item(key = row.month.toString()) {
                        ClosedMonth(row, first = index == 0) { onToggleMonth(row.month) }
                    }
                }
                is HistoryRow.Day -> item(key = row.day.date.toEpochDay()) {
                    val day = row.day
                    DayRow(
                        row = row,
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
                }
            }
        }
    }

    openDay?.let { state.day(LocalDate.ofEpochDay(it)) }?.let { day ->
        AlertDialog(
            onDismissRequest = { openDay = null },
            title = { Text(Formats.date(day.date)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    day.weighIns.forEach { weighIn ->
                        WeighInCard(weighIn, onClick = { openDay = null; onEditWeight(weighIn) })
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
            onPick = { onOpenMonth(it); jumpTo = it; onPickingMonthDone() },
            onDismiss = onPickingMonthDone,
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
