package dev.nebojsadacevic.weightcaltracker.ui.history

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.components.Pill
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import java.time.LocalDate

private val TileShape = RoundedCornerShape(16.dp)

/** A day's weight and calories. */
private val DayFigure = OceanType.LabelMedium.copy(
    fontFamily = Headline, fontWeight = FontWeight.SemiBold, fontSize = 18.sp,
    lineHeight = 21.sp, letterSpacing = (-0.01).em,
)

/**
 * An open month: its name in sky blue, a hairline, its averages and a chevron. Tapping it
 * closes the month. The background hides the days that scroll under it while it sticks.
 */
@Composable
internal fun MonthHeader(row: HistoryRow.Month, first: Boolean, onToggle: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Ocean.Abyss)
            .padding(top = if (first) 0.dp else 12.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clickable(onClickLabel = stringResource(R.string.hide_days), onClick = onToggle)
                .padding(horizontal = 4.dp)
                .testTag("month ${row.month}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MonthSummary(row, avg = true)
        }
    }
}

/** A closed month, raised as one row; tapping it shows its days. */
@Composable
internal fun ClosedMonth(row: HistoryRow.Month, first: Boolean, onToggle: () -> Unit) {
    Surface(
        Modifier
            .fillMaxWidth()
            .padding(top = if (first) 0.dp else 12.dp),
        shape = TileShape,
        color = Ocean.Elevated,
        border = Hairline,
    ) {
        Row(
            Modifier
                .clickable(onClickLabel = stringResource(R.string.show_days), onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("month ${row.month}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MonthSummary(row, avg = false)
        }
    }
}

/** "December 2026 —— 96,4 kg · 2812 kcal avg ⌄", the chevron up when the month is open. */
@Composable
private fun RowScope.MonthSummary(row: HistoryRow.Month, avg: Boolean) {
    Text(
        Formats.month(row.month.atDay(1)),
        style = OceanType.LabelMedium,
        color = Ocean.Sky,
        modifier = Modifier.semantics { heading() },
    )
    Box(
        Modifier
            .weight(1f)
            .height(1.dp)
            .background(Ocean.Border),
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Formats.monthAverage(row.average, avg)?.let {
            Text(it.resolve(), style = OceanType.LabelSmall, color = Ocean.Mist)
        }
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = Ocean.Mist,
            modifier = Modifier
                .size(16.dp)
                .rotate(if (row.open) -90f else 90f),
        )
    }
}

/**
 * A logged day: its date on a tile to the left, and a card with the weight, the body fat and
 * the calories, and the notes below them. The weight's half of the card opens the weight,
 * the calories' half the calories.
 */
@Composable
internal fun DayRow(row: HistoryRow.Day, onWeight: () -> Unit, onCalories: () -> Unit) {
    val day = row.day
    val date = Formats.date(day.date)
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DateTile(day.date, row.isToday)
        Surface(Modifier.weight(1f), shape = TileShape, color = Ocean.Surface, border = Hairline) {
            Column {
                val notes = row.notes.isNotEmpty()
                // Less room under the figures when a note follows them.
                val cell = Modifier.padding(top = 10.dp, bottom = if (notes) 2.dp else 10.dp)
                // The body fat sits on the same baseline as the weight and calories.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .alignByBaseline()
                            .clickable(onClick = onWeight)
                            .then(cell)
                            .padding(start = 14.dp, end = 4.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Figure(day.averageGrams?.let { Formats.kgText(it).resolve() }, R.string.add_weight_placeholder, R.string.add_weight_for, date)
                    }
                    row.bodyFatTenths?.let {
                        Text(
                            stringResource(R.string.body_fat_value, Formats.tenths(it)),
                            style = OceanType.LabelSmall,
                            color = Ocean.Mist,
                            modifier = Modifier
                                .alignByBaseline()
                                .clickable(onClick = onWeight)
                                .padding(vertical = 4.dp),
                        )
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .alignByBaseline()
                            .clickable(onClick = onCalories)
                            .then(cell)
                            .padding(start = 4.dp, end = 14.dp),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Figure(
                            day.totalKcal?.let { stringResource(R.string.kcal_value, it) },
                            R.string.add_kcal_placeholder,
                            R.string.add_calories_for,
                            date,
                        )
                    }
                }
                if (notes) {
                    Text(
                        row.notes.joinToString(" · "),
                        style = OceanType.LabelSmall,
                        color = Ocean.Mist,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onWeight)
                            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                    )
                }
            }
        }
    }
}

/** The day number over the weekday; cobalt for today. */
@Composable
private fun DateTile(date: LocalDate, today: Boolean) {
    Column(
        Modifier
            .width(44.dp)
            .fillMaxHeight()
            .background(if (today) Ocean.Cobalt else Ocean.Elevated, TileShape)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(Formats.dayNumber(date), style = OceanType.LabelMedium.copy(fontFamily = Headline), color = Ocean.Ice)
        Text(Formats.weekday(date), style = OceanType.LabelSmall, color = if (today) Ocean.Ice else Ocean.Mist)
    }
}

/**
 * A day's figure; or, when there is none, a pill to add it, which TalkBack reads as
 * "Add calories for Tue 15 Dec 2026".
 */
@Composable
private fun Figure(value: String?, @StringRes placeholder: Int, @StringRes addFor: Int, date: String) {
    if (value != null) {
        Text(value, style = DayFigure, color = Ocean.Ice)
    } else {
        val description = stringResource(addFor, date)
        Pill(
            stringResource(placeholder),
            container = Ocean.CyanSoft,
            content = Ocean.Sky,
            horizontalPadding = 10.dp,
            verticalPadding = 2.dp,
            modifier = Modifier.semantics { contentDescription = description },
        )
    }
}
