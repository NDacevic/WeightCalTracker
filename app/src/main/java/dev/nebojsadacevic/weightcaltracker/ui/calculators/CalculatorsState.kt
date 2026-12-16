package dev.nebojsadacevic.weightcaltracker.ui.calculators

import dev.nebojsadacevic.weightcaltracker.domain.Burn
import dev.nebojsadacevic.weightcaltracker.domain.CalorieAverage
import dev.nebojsadacevic.weightcaltracker.domain.DietBreak
import dev.nebojsadacevic.weightcaltracker.domain.DietBreakSettings
import dev.nebojsadacevic.weightcaltracker.domain.ExpressionInput
import dev.nebojsadacevic.weightcaltracker.domain.FieldValue
import dev.nebojsadacevic.weightcaltracker.domain.FixedPart
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.domain.ReverseDietPlan
import dev.nebojsadacevic.weightcaltracker.domain.ReverseSchedule
import dev.nebojsadacevic.weightcaltracker.domain.TargetAverage
import dev.nebojsadacevic.weightcaltracker.domain.TrainingSplit
import java.time.LocalDate

/** The calculators of PLAN 8.4, in the order the view shows them. */
enum class Calculator {
    TARGET_AVERAGE,
    WHAT_IF,
    WEEK_SPLIT,
    TRAINING,
    DIET_BREAK,
    REVERSE_DIET,
}

/** One number typed into a calculator, and the kind of number it is. */
enum class CalcInput(val calculator: Calculator, val field: NumberField) {
    TARGET_AVERAGE_SO_FAR(Calculator.TARGET_AVERAGE, NumberField.CALORIES),
    TARGET_DAYS_SO_FAR(Calculator.TARGET_AVERAGE, NumberField.DAYS),
    TARGET_DAYS_LEFT(Calculator.TARGET_AVERAGE, NumberField.DAYS_AHEAD),
    TARGET_TARGET(Calculator.TARGET_AVERAGE, NumberField.CALORIES),
    WHAT_IF_AVERAGE(Calculator.WHAT_IF, NumberField.CALORIES),
    WHAT_IF_DAYS_SO_FAR(Calculator.WHAT_IF, NumberField.DAYS),
    WHAT_IF_DAYS_AHEAD(Calculator.WHAT_IF, NumberField.DAYS_AHEAD),
    WHAT_IF_KCAL(Calculator.WHAT_IF, NumberField.CALORIES),
    SPLIT_AVERAGE(Calculator.WEEK_SPLIT, NumberField.CALORIES),
    SPLIT_FIXED(Calculator.WEEK_SPLIT, NumberField.CALORIES),
    TRAINING_AVERAGE(Calculator.TRAINING, NumberField.CALORIES),
    TRAINING_DAYS(Calculator.TRAINING, NumberField.TRAINING_DAYS),
    TRAINING_EXTRA(Calculator.TRAINING, NumberField.CALORIES),
    BREAK_WEEKS(Calculator.DIET_BREAK, NumberField.WEEKS),
    BREAK_LENGTH(Calculator.DIET_BREAK, NumberField.WEEKS),
    BREAK_KCAL(Calculator.DIET_BREAK, NumberField.CALORIES),
    REVERSE_FROM(Calculator.REVERSE_DIET, NumberField.CALORIES),
    REVERSE_TO(Calculator.REVERSE_DIET, NumberField.CALORIES),
    REVERSE_STEP(Calculator.REVERSE_DIET, NumberField.CALORIES),
    REVERSE_EVERY(Calculator.REVERSE_DIET, NumberField.WEEKS),
}

/** Where the number in an input came from. */
enum class InputSource {
    /** Filled in by the app, from the log or the settings. */
    APP,

    /** Typed over a value the app filled in. */
    EDITED,

    /** Typed, or remembered from an earlier use, where the app has nothing to fill in. */
    TYPED,
}

/** One input as the sheet shows it. */
data class InputState(
    val input: CalcInput,
    val text: ExpressionInput,
    val source: InputSource,
    val value: FieldValue,
) {
    /** The value as a whole number, or null while it is empty or cannot be used. */
    val number: Int? get() = (value as? FieldValue.Valid)?.steps
}

/** A date input, such as the diet's start. */
data class DateInput(val date: LocalDate?, val source: InputSource)

/** Values the app has that some calculators fill in; null where there are none yet. */
data class AppValues(
    val today: LocalDate,
    /** The logged days of Home's interval before today. */
    val periodAverage: CalorieAverage?,
    val daysThroughSunday: Int,
    /** The daily target in use. */
    val target: Int?,
    val burn: Burn,
    /** The active goal's start date. */
    val goalStart: LocalDate?,
    /** The diet break planner's saved values. */
    val dietBreak: DietBreakSettings,
    /** The reverse diet that was started, if any. */
    val reverseDiet: ReverseDietPlan?,
) {
    val burnKcal: Int? get() = (burn as? Burn.Estimated)?.estimate?.kcal
}

/** The reverse diet calculator: planning one, or one that was started. */
sealed interface ReverseDietState {
    /** Not started: the schedule of what is typed, or null while an input is missing. */
    data class Planning(val plan: ReverseDietPlan?, val schedule: ReverseSchedule?) : ReverseDietState

    /** Started and setting the target. [current] is the step in force; null before the first. */
    data class Running(val plan: ReverseDietPlan, val schedule: ReverseSchedule.Steps, val current: Int?) : ReverseDietState

    /** Started, and its last step has come. */
    data class Finished(val plan: ReverseDietPlan, val schedule: ReverseSchedule.Steps) : ReverseDietState
}

/** Everything the Calculators view and its sheet show. */
data class CalculatorsUiState(
    val app: AppValues,
    val inputs: Map<CalcInput, InputState>,
    /** The calculator open in the sheet; null while the launcher is shown alone. */
    val open: Calculator? = null,
    /** The input the keypad types into. */
    val active: CalcInput? = null,
    /** Null until its inputs give an answer. */
    val targetAverage: TargetAverage? = null,
    val whatIf: Int? = null,
    val fixedPart: FixedPart = FixedPart.WEEKDAYS,
    /** The other part's kcal per day; null until there is one, or when it is not possible. */
    val weekSplit: Int? = null,
    val training: TrainingSplit? = null,
    val dietStart: DateInput = DateInput(null, InputSource.TYPED),
    val dietBreak: DietBreak? = null,
    /** The break's calories: the estimated burn when chosen and known, else those typed. */
    val breakKcal: Int? = null,
    /** Whether the break sets today's daily target. */
    val onBreak: Boolean = false,
    val reverseStart: DateInput = DateInput(null, InputSource.TYPED),
    val reverseDiet: ReverseDietState = ReverseDietState.Planning(null, null),
) {
    fun input(input: CalcInput): InputState = inputs.getValue(input)

    /** Whether every number of [calculator] can be used. */
    fun complete(calculator: Calculator): Boolean =
        inputs.values.filter { it.input.calculator == calculator }.all { it.number != null }
}
