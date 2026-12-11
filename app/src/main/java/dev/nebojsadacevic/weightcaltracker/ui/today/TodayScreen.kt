package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.ui.components.AppCard
import dev.nebojsadacevic.weightcaltracker.ui.components.Detail
import dev.nebojsadacevic.weightcaltracker.ui.components.TrendArrow
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.CalorieSummary
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.TrendChange
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.UiText
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.uiPlural
import java.time.LocalDate

@Composable
fun TodayScreen(
    state: TodayUiState,
    onAddWeight: () -> Unit,
    onShowWeighIns: () -> Unit,
    onAddCalories: () -> Unit,
    onShowCalories: () -> Unit,
    onShowGoal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(Formats.date(state.today), style = MaterialTheme.typography.headlineSmall)
        WeightCard(state.day, state.lastWeighed, state.trend, state.today, onAddWeight, onShowWeighIns)
        CaloriesCard(state.day, state.calories, onAddCalories, onShowCalories)
        state.goal?.let { GoalCard(it, onShowGoal) }
    }
}

@Composable
private fun WeightCard(
    day: DaySummary?,
    lastWeighed: DaySummary?,
    trend: TrendChange?,
    today: LocalDate,
    onAdd: () -> Unit,
    onShowWeighIns: () -> Unit,
) {
    val weighIns = day?.weighIns.orEmpty()
    val average = day?.averageGrams
    AppCard(
        title = stringResource(R.string.weight),
        // The first weigh-in of the day is added at once; after that the card opens the list.
        onClick = if (average != null) onShowWeighIns else onAdd,
        onClickLabel = stringResource(if (average != null) R.string.show_weigh_ins else R.string.add_weigh_in),
        modifier = Modifier.testTag("weight card"),
        summary = trend?.let { { TrendSummary(it) } },
    ) {
        if (average != null) {
            BigValue(Formats.kgText(average).resolve())
            EntryCount(uiPlural(R.plurals.weigh_ins, weighIns.size))
        } else {
            NotLogged()
            val previous = lastWeighed?.averageGrams
            if (previous != null) {
                Detail(Formats.lastWeight(previous, lastWeighed.date, today))
            }
            TapToLog()
        }
    }
}

/** Which way the trend weight is heading, and by how much. Sits on the card's title line. */
@Composable
private fun TrendSummary(trend: TrendChange) {
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrendArrow(trend)
        Detail(Formats.trend(trend))
    }
}

/** How many entries make up the day's value. The chevron shows that the card opens them. */
@Composable
private fun EntryCount(count: UiText) {
    Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            count.resolve(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun CaloriesCard(
    day: DaySummary?,
    calories: CalorieSummary,
    onAdd: () -> Unit,
    onShowDay: () -> Unit,
) {
    val total = day?.totalKcal
    val need = calories.need
    AppCard(
        title = stringResource(R.string.calories),
        // The first entry of the day is added at once; after that the card opens the list.
        onClick = if (total != null) onShowDay else onAdd,
        onClickLabel = stringResource(if (total != null) R.string.show_entries else R.string.add_entry),
        modifier = Modifier.testTag("calories card"),
        summary = Formats.averageKcal(calories.average, calories.withToday)?.let { { Detail(it) } },
    ) {
        if (total != null) BigValue(stringResource(R.string.kcal_value, total)) else NotLogged()
        // What to eat is on the same line as the entry count, or as "Tap to log".
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (total != null) EntryCount(uiPlural(R.plurals.entries, day?.calories.orEmpty().size)) else TapToLog()
            need?.let { Detail(Formats.calorieNeed(it), Modifier.testTag("calorie need")) }
        }
    }
}

@Composable
private fun TapToLog() {
    Text(
        stringResource(R.string.tap_to_log),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun BigValue(text: String) {
    Text(text, style = MaterialTheme.typography.displayMedium)
}

@Composable
private fun NotLogged() {
    Text(
        stringResource(R.string.not_logged_today),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

/** The active goal: how far to go, when it is reached, and how it is going. Opens the Goal screen. */
@Composable
private fun GoalCard(progress: GoalProgress, onShow: () -> Unit) {
    val (distance, target) = Formats.goalDistance(progress)
    AppCard(
        title = stringResource(R.string.goal),
        onClick = onShow,
        onClickLabel = stringResource(R.string.show_goal),
        modifier = Modifier.testTag("goal card"),
        summary = { Detail(Formats.goalSummary(progress)) },
    ) {
        // The target sits on the figure's baseline, smaller and in the quieter colour.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                distance.resolve(),
                style = MaterialTheme.typography.displayMedium,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                target.resolve(),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alignByBaseline(),
            )
        }
        Detail(Formats.goalStatus(progress), Modifier.padding(top = 8.dp))
    }
}
