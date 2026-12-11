package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.CalorieAverage
import dev.nebojsadacevic.weightcaltracker.domain.CalorieNeed
import dev.nebojsadacevic.weightcaltracker.domain.recentAverage
import dev.nebojsadacevic.weightcaltracker.domain.recentAverageWithToday
import dev.nebojsadacevic.weightcaltracker.domain.calorieNeed
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.StatSettings
import dev.nebojsadacevic.weightcaltracker.domain.goalProgress
import dev.nebojsadacevic.weightcaltracker.domain.TrendChange
import dev.nebojsadacevic.weightcaltracker.domain.trendChangeOver
import dev.nebojsadacevic.weightcaltracker.domain.weightValues
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.LogUiState

@Composable
fun TodayScreen(
    state: LogUiState,
    onAddWeight: () -> Unit,
    onShowWeighIns: () -> Unit,
    onAddCalories: () -> Unit,
    onShowCalories: () -> Unit,
    /** The smoothing and weighting settings; null while they are being read. */
    settings: StatSettings?,
    /** Every goal; null while they are being read. */
    goals: List<Goal>?,
    onShowGoal: () -> Unit,
    /** The daily calorie target from Settings; null when none is set. */
    calorieTarget: Int? = null,
    /** How many weeks before this one the calorie average starts; null while being read. */
    calorieWeeks: Int? = null,
    modifier: Modifier = Modifier,
) {
    val days = state.days ?: return
    val today = days.firstOrNull { it.date == state.today }
    val lastWeighed = days.firstOrNull { it.weighIns.isNotEmpty() && it.date <= state.today }
    // The trend moves over as many weighed days as the smoothing setting (PLAN 5.4).
    val trend = remember(days, state.today, settings) {
        settings?.let { trendChangeOver(weightValues(days, state.today), it, back = it.smoothing) }
    }
    val average = remember(days, state.today, calorieWeeks) {
        calorieWeeks?.let { recentAverage(days, state.today, it) }
    }
    val averageWithToday = remember(days, state.today, calorieWeeks) {
        calorieWeeks?.let { recentAverageWithToday(days, state.today, it) }
    }
    val need = remember(days, state.today, calorieTarget, calorieWeeks) {
        if (calorieTarget == null || calorieWeeks == null) null
        else calorieNeed(days, state.today, calorieTarget, calorieWeeks)
    }
    val progress = remember(days, state.today, settings, goals) {
        val goal = goals?.firstOrNull { it.active }
        if (goal == null || settings == null) null else goalProgress(goal, days, state.today, settings)
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(Formats.date(state.today), style = MaterialTheme.typography.headlineSmall)
        WeightCard(today, lastWeighed, trend, state, onAddWeight, onShowWeighIns)
        CaloriesCard(today, average, averageWithToday, need, onAddCalories, onShowCalories)
        if (progress != null) GoalCard(progress, onShowGoal)
    }
}

@Composable
private fun WeightCard(
    today: DaySummary?,
    lastWeighed: DaySummary?,
    trend: TrendChange?,
    state: LogUiState,
    onAdd: () -> Unit,
    onShowWeighIns: () -> Unit,
) {
    val weighIns = today?.weighIns.orEmpty()
    val average = today?.averageGrams
    EntryCard(
        title = "Weight",
        // The first weigh-in of the day is added at once; after that the card opens the list.
        onClick = if (average != null) onShowWeighIns else onAdd,
        onClickLabel = if (average != null) "Show weigh-ins" else "Add weigh-in",
        modifier = Modifier.testTag("weight card"),
        summary = trend?.let { { TrendSummary(it) } },
    ) {
        if (average != null) {
            BigValue("${Formats.kg(average)} kg")
            EntryCount(weighIns.size, "weigh-in", "weigh-ins")
        } else {
            NotLogged()
            val previous = lastWeighed?.averageGrams
            if (previous != null) {
                Detail(Formats.lastWeight(previous, lastWeighed.date, state.today))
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
private fun EntryCount(count: Int, one: String, many: String) {
    Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (count == 1) "1 $one" else "$count $many",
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
    today: DaySummary?,
    average: CalorieAverage?,
    averageWithToday: CalorieAverage?,
    need: CalorieNeed?,
    onAdd: () -> Unit,
    onShowDay: () -> Unit,
) {
    val total = today?.totalKcal
    EntryCard(
        title = "Calories",
        // The first entry of the day is added at once; after that the card opens the list.
        onClick = if (total != null) onShowDay else onAdd,
        onClickLabel = if (total != null) "Show entries" else "Add entry",
        modifier = Modifier.testTag("calories card"),
        summary = Formats.averageKcal(average, averageWithToday)?.let { { Detail(it) } },
    ) {
        // What to eat is on the same line as the entry count, or as "Tap to log".
        val toEat: @Composable () -> Unit = {
            need?.let { Detail(Formats.calorieNeed(it), Modifier.testTag("calorie need")) }
        }
        if (total != null) {
            BigValue("$total kcal")
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                EntryCount(today.calories.size, "entry", "entries")
                toEat()
            }
        } else {
            NotLogged()
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TapToLog()
                toEat()
            }
        }
    }
}

/** An arrow for the way the trend weight is heading: up, down, or right when steady. */
@Composable
internal fun TrendArrow(trend: TrendChange) {
    Icon(
        painterResource(R.drawable.ic_trend_up),
        contentDescription = when {
            trend.steady -> "Steady"
            trend.grams > 0 -> "Rising"
            else -> "Falling"
        },
        // The arrow points up-right; turn it right for steady and down-right for falling.
        modifier = Modifier.rotate(
            when {
                trend.steady -> 45f
                trend.grams > 0 -> 0f
                else -> 90f
            },
        ),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A card that can be tapped anywhere. */
@Composable
private fun EntryCard(
    title: String,
    onClick: () -> Unit,
    onClickLabel: String,
    modifier: Modifier = Modifier,
    /** Shown at the end of the title line. */
    summary: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ElevatedCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            // Names the tap for screen readers; the card supplies the action.
            .semantics { onClick(label = onClickLabel, action = null) },
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                summary?.invoke()
            }
            content()
        }
    }
}

@Composable
internal fun Chevron() {
    Icon(
        painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TapToLog() {
    Text(
        "Tap to log",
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
        "Not logged today",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
internal fun Detail(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The active goal: how far to go, when it is reached, and how it is going. Opens the Goal screen. */
@Composable
private fun GoalCard(progress: GoalProgress, onShow: () -> Unit) {
    val (distance, target) = Formats.goalDistance(progress)
    EntryCard(
        title = "Goal",
        onClick = onShow,
        onClickLabel = "Show goal",
        modifier = Modifier.testTag("goal card"),
        summary = { Detail(Formats.goalSummary(progress)) },
    ) {
        // The target sits on the figure's baseline, smaller and in the quieter colour.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                distance,
                style = MaterialTheme.typography.displayMedium,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                target,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alignByBaseline(),
            )
        }
        Detail(Formats.goalStatus(progress), Modifier.padding(top = 8.dp))
    }
}
