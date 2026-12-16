package dev.nebojsadacevic.weightcaltracker.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.data.GoalRepository
import dev.nebojsadacevic.weightcaltracker.data.SettingsRepository
import dev.nebojsadacevic.weightcaltracker.domain.BURN_MIN_WEEKS
import dev.nebojsadacevic.weightcaltracker.domain.Burn
import dev.nebojsadacevic.weightcaltracker.domain.ChartData
import dev.nebojsadacevic.weightcaltracker.domain.DEFAULT_BURN_WEEKS
import dev.nebojsadacevic.weightcaltracker.domain.estimatedBurn
import dev.nebojsadacevic.weightcaltracker.domain.CalorieSummary
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.TrendSettings
import dev.nebojsadacevic.weightcaltracker.domain.StatsSummary
import dev.nebojsadacevic.weightcaltracker.domain.calorieSummary
import dev.nebojsadacevic.weightcaltracker.domain.chartData
import dev.nebojsadacevic.weightcaltracker.domain.recentStart
import dev.nebojsadacevic.weightcaltracker.domain.statsSummary
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.AppMessages
import dev.nebojsadacevic.weightcaltracker.ui.LogStore
import dev.nebojsadacevic.weightcaltracker.ui.Today
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import dev.nebojsadacevic.weightcaltracker.ui.today.calorieSettings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Everything the Statistics screen shows. */
data class StatisticsUiState(
    /** The settings as stored. */
    val settings: TrendSettings,
    /** The weighting the slider shows: the one being dragged to, or else the stored one. */
    val weighting: Int,
    /** The trend, averages, changes and rate, with the weighting the slider shows. */
    val summary: StatsSummary,
    val calorieWeeks: Int,
    val calorieTarget: Int?,
    /** The Monday the calorie average starts on. */
    val calorieStart: LocalDate,
    val calories: CalorieSummary,
    /** What the weight chart draws, with the weighting the slider shows. */
    val chart: ChartData,
    val today: LocalDate,
    /** What the body burns per day (PLAN 5.6), or how many more weeks that needs. */
    val burn: Burn = Burn.NeedsWeeks(BURN_MIN_WEEKS),
    /** Whether the target is set to follow the estimated burn. */
    val autoAdjust: Boolean = false,
    /** Whether [calorieTarget] comes from the estimated burn now, rather than from Settings. */
    val targetIsAuto: Boolean = false,
    /** Whether [calorieTarget] is set by a running reverse diet (PLAN 8.4). */
    val targetByReverseDiet: Boolean = false,
    /** Whether [calorieTarget] is set by a diet break (PLAN 8.4). */
    val targetByDietBreak: Boolean = false,
    /** How many weeks the estimated burn averages. */
    val burnWeeks: Int = DEFAULT_BURN_WEEKS,
)

/** How long typing has to pause before a typed setting is saved. */
internal const val TYPING_PAUSE_MILLIS = 400L

/**
 * The figures, charts and settings of Statistics, Details and Settings.
 *
 * @param saves where settings are saved: the app's scope, so that a value typed just before
 *   the screen is left is still saved once the typing pause is over. The screen's own when null.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModel(
    logStore: LogStore,
    today: Today,
    private val settings: SettingsRepository,
    goals: GoalRepository,
    private val messages: AppMessages,
    computation: CoroutineDispatcher = Dispatchers.Default,
    saves: CoroutineScope? = null,
) : ViewModel() {
    private val saves: CoroutineScope = saves ?: viewModelScope

    /** The weighting while the slider is dragged, before it is saved; null otherwise. */
    private val draggedWeighting = MutableStateFlow<Int?>(null)

    private val days = logStore.days.filterNotNull()

    /** The part that follows the slider. Only the latest position is worked out. */
    private val trend = combine(
        days, today.date, settings.settings, draggedWeighting, goals.goals,
    ) { days, date, stored, dragged, allGoals ->
        TrendInput(days, date, dragged?.let { stored.copy(weighting = it) } ?: stored, allGoals.firstOrNull { it.active })
    }.mapLatest { (days, date, shown, goal) ->
        TrendPart(shown, statsSummary(days, date, shown), chartData(days, date, shown, goal), date)
    }

    /** The calorie part, which the slider does not affect. */
    private val calories = combine(
        days, today.date, settings.calorieSettings(), goals.goals,
    ) { days, date, calorieSettings, allGoals ->
        val weeks = calorieSettings.weeks
        val burn = estimatedBurn(days, date, calorieSettings.burnWeeks)
        val goal = allGoals.firstOrNull { it.active }
        val target = calorieSettings.targetWith(burn, goal, date)
        val dietBreak = calorieSettings.dietBreakOn(date, burn, goal) != null
        val reverseDiet = !dietBreak && calorieSettings.reverseDietOn(date) != null
        CaloriePart(
            weeks, target, recentStart(date, weeks), calorieSettings.summary(days, date, burn, goal), burn,
            autoAdjust = calorieSettings.autoAdjust,
            targetIsAuto = !dietBreak && !reverseDiet && calorieSettings.autoAdjust && burn is Burn.Estimated,
            targetByReverseDiet = reverseDiet,
            targetByDietBreak = dietBreak,
            burnWeeks = calorieSettings.burnWeeks,
        )
    }

    /** Null until everything has been read. */
    val state: StateFlow<StatisticsUiState?> =
        combine(settings.settings, trend, calories) { stored, trend, calories ->
            StatisticsUiState(
                settings = stored,
                weighting = trend.shown.weighting,
                summary = trend.summary,
                calorieWeeks = calories.weeks,
                calorieTarget = calories.target,
                calorieStart = calories.start,
                calories = calories.summary,
                chart = trend.chart.copy(calorieTargetKcal = calories.target, calorieAverageFrom = calories.start),
                today = trend.date,
                burn = calories.burn,
                autoAdjust = calories.autoAdjust,
                targetIsAuto = calories.targetIsAuto,
                targetByReverseDiet = calories.targetByReverseDiet,
                targetByDietBreak = calories.targetByDietBreak,
                burnWeeks = calories.burnWeeks,
            )
        }.flowOn(computation).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Writes waiting for typing to pause, one per setting. */
    private val typing = mutableMapOf<String, Job>()

    fun stepSmoothing(value: Int) = writeNow(SMOOTHING) { settings.setSmoothing(value) }

    /** A typed smoothing value; null while what is typed is not one, which drops a waiting write. */
    fun typeSmoothing(value: Int?) = writeWhenTypingPauses(SMOOTHING, value?.let { { settings.setSmoothing(it) } })

    fun stepPrediction(value: Int) = writeNow(PREDICTION) { settings.setPrediction(value) }

    fun typePrediction(value: Int?) = writeWhenTypingPauses(PREDICTION, value?.let { { settings.setPrediction(it) } })

    fun stepCalorieWeeks(value: Int) = writeNow(WEEKS) { settings.setCalorieWeeks(value) }

    fun typeCalorieWeeks(value: Int?) = writeWhenTypingPauses(WEEKS, value?.let { { settings.setCalorieWeeks(it) } })

    /** A typed daily target; null, from an empty field, removes the target. */
    fun typeCalorieTarget(value: Int?) = writeWhenTypingPauses(TARGET) { settings.setCalorieTarget(value) }

    /**
     * Turns auto-adjust on or off (PLAN 5.6). Turned off while it sets the target, the
     * target it set stays, as if typed in, so nothing jumps back to an older value.
     */
    fun setAutoAdjust(on: Boolean) {
        typing.remove(TARGET)?.cancel()
        val shown = state.value
        saves.launch {
            save {
                if (!on && shown != null && shown.targetIsAuto) settings.setCalorieTarget(shown.calorieTarget)
                settings.setAutoAdjustTarget(on)
            }
        }
    }

    fun stepBurnWeeks(value: Int) = writeNow(BURN_WEEKS) { settings.setBurnWeeks(value) }

    fun typeBurnWeeks(value: Int?) = writeWhenTypingPauses(BURN_WEEKS, value?.let { { settings.setBurnWeeks(it) } })

    /** Shows the statistics with [value] while the slider is dragged, without saving it. */
    fun dragWeighting(value: Int) {
        draggedWeighting.value = value
    }

    /**
     * Saves the weighting the slider was let go at. It stays shown until it is saved, so that
     * the slider does not jump back to the old value for a moment.
     */
    fun finishDragging() {
        val value = draggedWeighting.value ?: return
        saves.launch {
            save { settings.setWeighting(value) }
            // Saved or not, the slider goes back to what is stored.
            draggedWeighting.compareAndSet(value, null)
        }
    }

    private fun writeNow(key: String, write: suspend () -> Unit) {
        typing.remove(key)?.cancel()
        saves.launch { save(write) }
    }

    private fun writeWhenTypingPauses(key: String, write: (suspend () -> Unit)?) {
        typing.remove(key)?.cancel()
        if (write == null) return
        typing[key] = saves.launch {
            delay(TYPING_PAUSE_MILLIS)
            save(write)
        }
    }

    /** Writes a setting; if it fails, a message says so instead of the app crashing. */
    private suspend fun save(write: suspend () -> Unit) {
        messages.attempt(uiText(R.string.change_not_saved), write)
    }

    private data class TrendInput(val days: List<DaySummary>, val date: LocalDate, val shown: TrendSettings, val goal: Goal?)

    private class TrendPart(val shown: TrendSettings, val summary: StatsSummary, val chart: ChartData, val date: LocalDate)

    private class CaloriePart(
        val weeks: Int,
        val target: Int?,
        val start: LocalDate,
        val summary: CalorieSummary,
        val burn: Burn,
        val autoAdjust: Boolean,
        val targetIsAuto: Boolean,
        val targetByReverseDiet: Boolean,
        val targetByDietBreak: Boolean,
        val burnWeeks: Int,
    )

    private companion object {
        const val SMOOTHING = "smoothing"
        const val PREDICTION = "prediction"
        const val WEEKS = "weeks"
        const val TARGET = "target"
        const val BURN_WEEKS = "burn weeks"
    }
}
