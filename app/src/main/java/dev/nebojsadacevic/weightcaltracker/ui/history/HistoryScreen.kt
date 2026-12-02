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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.LogUiState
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
    state: LogUiState,
    pickingMonth: Boolean,
    onPickingMonthDone: () -> Unit,
    onAddWeight: (LocalDate) -> Unit,
    onEditWeight: (WeighIn) -> Unit,
    onAddCalories: (LocalDate) -> Unit,
    onShowCalories: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val days = state.days ?: return
    if (days.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Nothing logged yet")
        }
        return
    }
    val months = remember(days) { days.groupBy { YearMonth.from(it.date) } }
    val listState = rememberLazyListState()
    var jumpTo by remember { mutableStateOf<YearMonth?>(null) }
    // The day whose several weigh-ins are being listed.
    var openDate by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(jumpTo) {
        val target = jumpTo ?: return@LaunchedEffect
        // Each earlier month in the list takes one header plus one row per day.
        val index = months.entries
            .takeWhile { it.key != target }
            .sumOf { it.value.size + 1 }
        listState.scrollToItem(index)
        jumpTo = null
    }

    LazyColumn(modifier.fillMaxSize(), state = listState) {
        months.forEach { (month, monthDays) ->
            stickyHeader(key = month.toString()) {
                MonthHeader(month)
            }
            items(monthDays, key = { it.date.toEpochDay() }) { day ->
                DayRow(
                    day = day,
                    onWeight = {
                        when (day.weighIns.size) {
                            0 -> onAddWeight(day.date)
                            1 -> onEditWeight(day.weighIns.single())
                            else -> openDate = day.date.toString()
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

    days.firstOrNull { it.date.toString() == openDate }?.let { day ->
        AlertDialog(
            onDismissRequest = { openDate = null },
            title = { Text(Formats.date(day.date)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    day.weighIns.forEach { weighIn ->
                        WeighInRow(weighIn, onClick = { openDate = null; onEditWeight(weighIn) })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { openDate = null; onAddWeight(day.date) }) {
                    Text("Add another")
                }
            },
            dismissButton = { TextButton(onClick = { openDate = null }) { Text("Close") } },
        )
    }

    if (pickingMonth) {
        MonthPicker(
            months = months.keys.toList(),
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
                value = day.averageGrams?.let { "${Formats.kg(it)} kg" },
                placeholder = "+ weight",
                onClick = onWeight,
                modifier = Modifier.weight(1f),
            )
            ValueCell(
                value = day.totalKcal?.let { "$it kcal" },
                placeholder = "+ kcal",
                onClick = onCalories,
                modifier = Modifier.weight(1f),
            )
        }
        val details = buildList {
            if (day.weighIns.size > 1) add("${day.weighIns.size} weigh-ins")
            day.weighIns.mapNotNull { it.bodyFatTenths }.lastOrNull()
                ?.let { add("${Formats.tenths(it)} % fat") }
            day.weighIns.mapNotNull { it.note }.forEach { add(it) }
        }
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
                    .padding(start = DATE_WIDTH, end = 8.dp, bottom = 8.dp),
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
    months: List<YearMonth>,
    onPick: (YearMonth) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Jump to month") },
        text = {
            LazyColumn(Modifier.height(400.dp)) {
                items(months.groupBy { it.year }.entries.toList()) { (year, inYear) ->
                    Text(year.toString(), style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        Modifier.padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        inYear.sorted().forEach { month ->
                            AssistChip(
                                onClick = { onPick(month) },
                                label = { Text(Formats.shortMonth(month.atDay(1))) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
