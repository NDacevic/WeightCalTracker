package dev.nebojsadacevic.weightcaltracker.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.data.GoalRepository
import dev.nebojsadacevic.weightcaltracker.data.SettingsRepository
import dev.nebojsadacevic.weightcaltracker.domain.CalorieSummary
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.TrendChange
import dev.nebojsadacevic.weightcaltracker.domain.BURN_MIN_WEEKS
import dev.nebojsadacevic.weightcaltracker.domain.Burn
import dev.nebojsadacevic.weightcaltracker.domain.calorieSummary
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.ReverseDietPlan
import dev.nebojsadacevic.weightcaltracker.domain.targetOn
import dev.nebojsadacevic.weightcaltracker.domain.calorieTarget
import dev.nebojsadacevic.weightcaltracker.domain.estimatedBurn
import dev.nebojsadacevic.weightcaltracker.domain.goalProgress
import dev.nebojsadacevic.weightcaltracker.domain.on
import dev.nebojsadacevic.weightcaltracker.domain.trendChangeOver
import dev.nebojsadacevic.weightcaltracker.domain.weightValues
import dev.nebojsadacevic.weightcaltracker.ui.LogStore
import dev.nebojsadacevic.weightcaltracker.ui.Today
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

/** Everything the Today screen shows. */
data class TodayUiState(
    val today: LocalDate,
    /** What is logged today; null if nothing is. */
    val day: DaySummary?,
    /** The latest day up to today with a weigh-in. */
    val lastWeighed: DaySummary?,
    /** How the trend weight moved over as many weighed days as the smoothing setting (PLAN 5.4). */
    val trend: TrendChange?,
    val calories: CalorieSummary,
    /** How the active goal is going; null without an active goal or a weigh-in. */
    val goal: GoalProgress?,
    /** The last weighed days' weights in grams, oldest first, for the sparkline. */
    val recentWeights: List<Int> = emptyList(),
    /** What the body burns per day (PLAN 5.6), or how many more weeks that needs. */
    val burn: Burn = Burn.NeedsWeeks(BURN_MIN_WEEKS),
)

/** How many weighed days the sparkline on the Weight card covers. */
const val SPARKLINE_DAYS = 7

class TodayViewModel(
    logStore: LogStore,
    today: Today,
    settings: SettingsRepository,
    goals: GoalRepository,
    computation: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    /** Null until everything has been read. */
    val state: StateFlow<TodayUiState?> = combine(
        logStore.days.filterNotNull(),
        today.date,
        settings.settings,
        settings.calorieSettings(),
        goals.goals,
    ) { days, date, trendSettings, calorieSettings, allGoals ->
        val goal = allGoals.firstOrNull { it.active }
        val burn = estimatedBurn(days, date, calorieSettings.burnWeeks)
        val target = calorieSettings.targetWith(burn, goal, date)
        TodayUiState(
            today = date,
            day = days.on(date),
            lastWeighed = days.firstOrNull { it.weighIns.isNotEmpty() && it.date <= date },
            trend = trendChangeOver(weightValues(days, date), trendSettings, back = trendSettings.smoothing),
            calories = calorieSummary(days, date, calorieSettings.weeks, target),
            goal = goal?.let { goalProgress(it, days, date, trendSettings) },
            recentWeights = weightValues(days, date).take(SPARKLINE_DAYS).map { it.grams }.reversed(),
            burn = burn,
        )
    }.flowOn(computation).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/**
 * The weeks the calorie average reaches back over, the daily target set by hand if any,
 * whether the target follows the estimated burn, how many weeks the burn averages, and the
 * reverse diet if one was started.
 */
internal data class CalorieSettings(
    val weeks: Int,
    val target: Int?,
    val autoAdjust: Boolean,
    val burnWeeks: Int,
    val reverseDiet: ReverseDietPlan? = null,
) {
    /**
     * The target in use on [date]: a running reverse diet's step, else the one set by hand,
     * or with auto-adjust the one from [burn] (PLAN 5.6).
     */
    fun targetWith(burn: Burn, goal: Goal?, date: LocalDate): Int? =
        calorieTarget(target, autoAdjust, burn, goal, reverseDietOn(date))

    /** The target a running reverse diet sets on [date]; null when none runs. */
    fun reverseDietOn(date: LocalDate): Int? = reverseDiet?.targetOn(date)
}

internal fun SettingsRepository.calorieSettings() =
    combine(calorieWeeks, calorieTarget, autoAdjustTarget, burnWeeks, reverseDiet, ::CalorieSettings)
