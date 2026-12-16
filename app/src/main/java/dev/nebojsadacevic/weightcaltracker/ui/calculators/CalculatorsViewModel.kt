package dev.nebojsadacevic.weightcaltracker.ui.calculators

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.data.GoalRepository
import dev.nebojsadacevic.weightcaltracker.data.SettingsRepository
import dev.nebojsadacevic.weightcaltracker.domain.DEFAULT_BREAK_WEEKS
import dev.nebojsadacevic.weightcaltracker.domain.Expression
import dev.nebojsadacevic.weightcaltracker.domain.ExpressionInput
import dev.nebojsadacevic.weightcaltracker.domain.FieldValue
import dev.nebojsadacevic.weightcaltracker.domain.FixedPart
import dev.nebojsadacevic.weightcaltracker.domain.ReverseDietPlan
import dev.nebojsadacevic.weightcaltracker.domain.ReverseSchedule
import dev.nebojsadacevic.weightcaltracker.domain.comingMonday
import dev.nebojsadacevic.weightcaltracker.domain.daysThroughSunday
import dev.nebojsadacevic.weightcaltracker.domain.dietBreak
import dev.nebojsadacevic.weightcaltracker.domain.estimatedBurn
import dev.nebojsadacevic.weightcaltracker.domain.schedule
import dev.nebojsadacevic.weightcaltracker.domain.targetAverage
import dev.nebojsadacevic.weightcaltracker.domain.targetOn
import dev.nebojsadacevic.weightcaltracker.domain.trainingSplit
import dev.nebojsadacevic.weightcaltracker.domain.weekSplit
import dev.nebojsadacevic.weightcaltracker.domain.whatIfAverage
import dev.nebojsadacevic.weightcaltracker.ui.AppMessages
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.LogStore
import dev.nebojsadacevic.weightcaltracker.ui.Today
import dev.nebojsadacevic.weightcaltracker.ui.today.calorieSettings
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.RoundingMode
import java.time.LocalDate

/** A reverse diet raises the target by this much per step, unless typed otherwise. */
private const val DEFAULT_REVERSE_STEP = 50

/** and steps this many weeks apart. */
private const val DEFAULT_REVERSE_EVERY = 2

/**
 * The calculators (PLAN 8.4). Their inputs start with what the app knows, and what is typed
 * over them stays while the app runs. The diet break's weeks are saved as they are typed; a
 * started reverse diet is saved and sets the daily target.
 */
class CalculatorsViewModel(
    logStore: LogStore,
    today: Today,
    private val settings: SettingsRepository,
    goals: GoalRepository,
    private val messages: AppMessages,
    computation: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    /** What is open and typed; everything else comes from the app. */
    private data class Editing(
        val open: Calculator? = null,
        val active: CalcInput? = null,
        val typed: Map<CalcInput, ExpressionInput> = emptyMap(),
        val fixedPart: FixedPart = FixedPart.WEEKDAYS,
        val reverseStart: LocalDate? = null,
    )

    private val editing = MutableStateFlow(Editing())

    private val appValues = combine(
        logStore.days.filterNotNull(),
        today.date,
        settings.calorieSettings(),
        goals.goals,
        settings.dietBreak,
    ) { days, date, calorieSettings, allGoals, dietBreak ->
        val goal = allGoals.firstOrNull { it.active }
        val burn = estimatedBurn(days, date, calorieSettings.burnWeeks)
        val target = calorieSettings.targetWith(burn, goal, date)
        AppValues(
            today = date,
            periodAverage = calorieSettings.summary(days, date, burn, goal).average,
            daysThroughSunday = daysThroughSunday(date),
            target = target,
            burn = burn,
            goalStart = goal?.startDate,
            dietBreak = dietBreak,
            reverseDiet = calorieSettings.reverseDiet,
        )
    }

    /** Null until everything has been read. */
    val state: StateFlow<CalculatorsUiState?> = combine(appValues, editing, ::uiState)
        .flowOn(computation)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Opens [calculator] in the sheet, ready to type into its first input. */
    fun open(calculator: Calculator) = editing.update { editing ->
        val first = CalcInput.entries.first { it.calculator == calculator }
        // A started reverse diet cannot be changed, so nothing is typed into it.
        val locked = calculator == Calculator.REVERSE_DIET && state.value?.reverseDiet !is ReverseDietState.Planning
        editing.copy(open = calculator, active = first.takeUnless { locked })
    }

    fun close() = editing.update { it.copy(open = null, active = null) }

    fun select(input: CalcInput) = editing.update { it.copy(active = input) }

    fun type(key: Char) = change { it.type(key) }

    fun backspace() = change { it.backspace() }

    fun clearInput() = change { ExpressionInput() }

    /** The = key: a finished calculation becomes its result, rounded as the input keeps it. */
    fun evaluate() {
        val field = editing.value.active?.field ?: return
        change { input ->
            if (!Expression.isCalculation(input.text)) return@change input
            val value = Expression.evaluate(input.text) ?: return@change input
            ExpressionInput(Formats.decimal(value.setScale(field.decimals, RoundingMode.HALF_UP)))
        }
    }

    fun setFixedPart(part: FixedPart) = editing.update { it.copy(fixedPart = part) }

    /** The diet's start, saved for the diet break. */
    fun setDietStart(date: LocalDate) = save { settings.updateDietBreak { it.copy(start = date) } }

    /** Whether the break's calories are the estimated burn, when there is one. */
    fun setBreakUseBurn(on: Boolean) = save { settings.updateDietBreak { it.copy(useBurn = on) } }

    /** Whether the break's calories become the daily target while it runs. */
    fun setBreakSetsTarget(on: Boolean) = save { settings.updateDietBreak { it.copy(setsTarget = on) } }

    fun setReverseStart(date: LocalDate) = editing.update { it.copy(reverseStart = date) }

    /** Goes back to what the app fills in for [calculator]. */
    fun reset(calculator: Calculator) {
        // The diet counts from the goal's start again.
        if (calculator == Calculator.DIET_BREAK) save { settings.updateDietBreak { it.copy(start = null) } }
        resetTyped(calculator)
    }

    private fun resetTyped(calculator: Calculator) = editing.update { editing ->
        editing.copy(
            typed = editing.typed.filterKeys { it.calculator != calculator },
            reverseStart = editing.reverseStart.takeUnless { calculator == Calculator.REVERSE_DIET },
            fixedPart = if (calculator == Calculator.WEEK_SPLIT) FixedPart.WEEKDAYS else editing.fixedPart,
        )
    }

    /** Starts the reverse diet as planned: from now on it sets the daily target. */
    fun startReverseDiet() {
        val planning = state.value?.reverseDiet as? ReverseDietState.Planning ?: return
        val plan = planning.plan ?: return
        if (planning.schedule !is ReverseSchedule.Steps) return
        editing.update { it.copy(active = null) }
        save {
            // Where the target stays once the last step has come.
            settings.setCalorieTarget(plan.toKcal)
            settings.setReverseDiet(plan)
        }
    }

    /** Stops the running reverse diet; the target stays at the step it had reached. */
    fun stopReverseDiet() {
        val running = state.value?.reverseDiet as? ReverseDietState.Running ?: return
        val today = state.value?.app?.today ?: return
        save {
            settings.setCalorieTarget(running.plan.targetOn(today) ?: running.plan.toKcal)
            settings.setReverseDiet(null)
        }
    }

    /** Forgets a finished reverse diet, so that a new one can be planned. */
    fun planNewReverseDiet() = save { settings.setReverseDiet(null) }

    private fun change(edit: (ExpressionInput) -> ExpressionInput) {
        val current = state.value ?: return
        val input = editing.value.active ?: return
        val shown = current.inputs.getValue(input)
        // A value the app filled in is replaced by what is typed, as in the entry editor.
        val base = editing.value.typed[input] ?: shown.text.copy(selected = shown.text.text.isNotEmpty())
        val changed = edit(base)
        editing.update { it.copy(typed = it.typed + (input to changed)) }
        // The diet break's values are remembered between uses, once they can be used or are emptied.
        if (input.calculator == Calculator.DIET_BREAK) {
            val value = input.field.parse(changed.text)
            if (value is FieldValue.Invalid) return
            val number = (value as? FieldValue.Valid)?.steps
            save {
                settings.updateDietBreak {
                    when (input) {
                        CalcInput.BREAK_WEEKS -> it.copy(weeks = number)
                        CalcInput.BREAK_LENGTH -> it.copy(breakWeeks = number)
                        else -> it.copy(kcal = number?.takeIf { kcal -> kcal > 0 })
                    }
                }
            }
        }
    }

    private fun save(write: suspend () -> Unit) {
        viewModelScope.launch { messages.attempt(uiText(R.string.change_not_saved), write) }
    }

    private fun uiState(app: AppValues, editing: Editing): CalculatorsUiState {
        val inputs = CalcInput.entries.associateWith { input ->
            val appValue = appValue(input, app)
            val typed = editing.typed[input]
            val text = typed ?: ExpressionInput(appValue?.toString().orEmpty())
            val source = when {
                // The diet break's values are the user's own, remembered between uses.
                input.calculator == Calculator.DIET_BREAK || appValue == null -> InputSource.TYPED
                typed == null -> InputSource.APP
                else -> InputSource.EDITED
            }
            InputState(input, text, source, input.field.parse(text.text))
        }
        fun number(input: CalcInput) = inputs.getValue(input).number

        // With no logged days, an empty average counts as nothing eaten.
        fun averageSoFar(average: CalcInput, days: CalcInput): Pair<Int, Int>? {
            val count = number(days) ?: return null
            val kcal = number(average) ?: if (count == 0 && inputs.getValue(average).text.text.isBlank()) 0 else return null
            return kcal to count
        }

        val targetAverage = averageSoFar(CalcInput.TARGET_AVERAGE_SO_FAR, CalcInput.TARGET_DAYS_SO_FAR)?.let { (kcal, days) ->
            val left = number(CalcInput.TARGET_DAYS_LEFT) ?: return@let null
            val target = number(CalcInput.TARGET_TARGET) ?: return@let null
            targetAverage(kcal, days, left, target)
        }
        val whatIf = averageSoFar(CalcInput.WHAT_IF_AVERAGE, CalcInput.WHAT_IF_DAYS_SO_FAR)?.let { (kcal, days) ->
            val ahead = number(CalcInput.WHAT_IF_DAYS_AHEAD) ?: return@let null
            val kcalAhead = number(CalcInput.WHAT_IF_KCAL) ?: return@let null
            whatIfAverage(kcal, days, ahead, kcalAhead)
        }
        val weekSplit = number(CalcInput.SPLIT_AVERAGE)?.let { average ->
            number(CalcInput.SPLIT_FIXED)?.let { weekSplit(average, it, editing.fixedPart) }
        }
        val training = number(CalcInput.TRAINING_AVERAGE)?.let { average ->
            val days = number(CalcInput.TRAINING_DAYS) ?: return@let null
            number(CalcInput.TRAINING_EXTRA)?.let { trainingSplit(average, days, it) }
        }

        val saved = app.dietBreak
        val dietStart = saved.start?.let { DateInput(it, if (app.goalStart != null) InputSource.EDITED else InputSource.TYPED) }
            ?: app.goalStart?.let { DateInput(it, InputSource.APP) }
            ?: DateInput(null, InputSource.TYPED)
        val dietBreak = dietStart.date?.let { start ->
            number(CalcInput.BREAK_WEEKS)?.let { dietBreak(start, it, app.today, number(CalcInput.BREAK_LENGTH) ?: DEFAULT_BREAK_WEEKS) }
        }

        val reverseStartDate = editing.reverseStart ?: comingMonday(app.today)
        val reverseStart = DateInput(reverseStartDate, if (editing.reverseStart == null) InputSource.APP else InputSource.EDITED)
        return CalculatorsUiState(
            app = app,
            inputs = inputs,
            open = editing.open,
            active = editing.active,
            targetAverage = targetAverage,
            whatIf = whatIf,
            fixedPart = editing.fixedPart,
            weekSplit = weekSplit,
            training = training,
            dietStart = dietStart,
            dietBreak = dietBreak,
            breakKcal = saved.breakKcal(app.burnKcal),
            onBreak = saved.targetOn(app.today, app.goalStart, app.burnKcal) != null,
            reverseStart = reverseStart,
            reverseDiet = reverseDietState(app, reverseStartDate, ::number),
        )
    }

    private fun reverseDietState(app: AppValues, start: LocalDate, number: (CalcInput) -> Int?): ReverseDietState {
        app.reverseDiet?.let { plan ->
            val schedule = plan.schedule() as? ReverseSchedule.Steps
            if (schedule != null) {
                return if (schedule.finishedOn(app.today)) {
                    ReverseDietState.Finished(plan, schedule)
                } else {
                    ReverseDietState.Running(plan, schedule, schedule.stepOn(app.today))
                }
            }
        }
        val from = number(CalcInput.REVERSE_FROM)
        val to = number(CalcInput.REVERSE_TO)
        val step = number(CalcInput.REVERSE_STEP)
        val every = number(CalcInput.REVERSE_EVERY)
        if (from == null || to == null || step == null || every == null) return ReverseDietState.Planning(null, null)
        val plan = ReverseDietPlan(from, to, step, every, start)
        return ReverseDietState.Planning(plan, plan.schedule())
    }

    /** What the app fills [input] with; null where it has nothing. */
    private fun appValue(input: CalcInput, app: AppValues): Int? = when (input) {
        CalcInput.TARGET_AVERAGE_SO_FAR, CalcInput.WHAT_IF_AVERAGE -> app.periodAverage?.kcal
        CalcInput.TARGET_DAYS_SO_FAR, CalcInput.WHAT_IF_DAYS_SO_FAR -> app.periodAverage?.days ?: 0
        CalcInput.TARGET_DAYS_LEFT, CalcInput.WHAT_IF_DAYS_AHEAD -> app.daysThroughSunday
        CalcInput.TARGET_TARGET, CalcInput.WHAT_IF_KCAL, CalcInput.SPLIT_AVERAGE,
        CalcInput.TRAINING_AVERAGE, CalcInput.REVERSE_FROM -> app.target
        CalcInput.SPLIT_FIXED, CalcInput.TRAINING_DAYS, CalcInput.TRAINING_EXTRA -> null
        CalcInput.BREAK_WEEKS -> app.dietBreak.weeks
        CalcInput.BREAK_LENGTH -> app.dietBreak.breakWeeks ?: DEFAULT_BREAK_WEEKS
        CalcInput.BREAK_KCAL -> app.dietBreak.kcal
        CalcInput.REVERSE_TO -> app.burnKcal
        CalcInput.REVERSE_STEP -> DEFAULT_REVERSE_STEP
        CalcInput.REVERSE_EVERY -> DEFAULT_REVERSE_EVERY
    }
}
