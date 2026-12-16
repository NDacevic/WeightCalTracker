package dev.nebojsadacevic.weightcaltracker.ui.calculators

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.Burn
import dev.nebojsadacevic.weightcaltracker.domain.FixedPart
import dev.nebojsadacevic.weightcaltracker.ui.UiText
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.uiPlural
import dev.nebojsadacevic.weightcaltracker.ui.uiText

/** The calculator's name in its sheet. */
@get:StringRes
internal val Calculator.title: Int
    get() = when (this) {
        Calculator.TARGET_AVERAGE -> R.string.calc_target_average
        Calculator.WHAT_IF -> R.string.calc_what_if
        Calculator.WEEK_SPLIT -> R.string.calc_week_split
        Calculator.TRAINING -> R.string.calc_training
        Calculator.DIET_BREAK -> R.string.calc_diet_break
        Calculator.REVERSE_DIET -> R.string.calc_reverse_diet
    }

/** The calculator's name on its tile, where space is short. */
@get:StringRes
internal val Calculator.shortTitle: Int
    get() = when (this) {
        Calculator.DIET_BREAK -> R.string.calc_diet_break_short
        Calculator.REVERSE_DIET -> R.string.calc_reverse_diet_short
        else -> title
    }

/** The header button that goes back to the app's values; for the diet break, Stop/Clear. */
@get:StringRes
internal val Calculator.resetLabel: Int
    get() = if (this == Calculator.DIET_BREAK) R.string.stop_clear else R.string.app_values

@get:DrawableRes
internal val Calculator.resetIcon: Int
    get() = if (this == Calculator.DIET_BREAK) R.drawable.ic_close else R.drawable.ic_restart

@get:DrawableRes
internal val Calculator.icon: Int
    get() = when (this) {
        Calculator.TARGET_AVERAGE -> R.drawable.ic_track_changes
        Calculator.WHAT_IF -> R.drawable.ic_science
        Calculator.WEEK_SPLIT -> R.drawable.ic_date_range
        Calculator.TRAINING -> R.drawable.ic_fitness_center
        Calculator.DIET_BREAK -> R.drawable.ic_event
        Calculator.REVERSE_DIET -> R.drawable.ic_trending_up
    }

/** The colour of the calculator's icon: emerald for the reverse diet, sky blue otherwise. */
internal val Calculator.iconColor: Color
    get() = if (this == Calculator.REVERSE_DIET) Ocean.Emerald else Ocean.Sky

/** The name of an input; the weekdays and weekends input is named by the part that is fixed. */
@StringRes
internal fun CalcInput.label(fixedPart: FixedPart): Int = when (this) {
    CalcInput.TARGET_AVERAGE_SO_FAR, CalcInput.WHAT_IF_AVERAGE -> R.string.in_average_so_far
    CalcInput.TARGET_DAYS_SO_FAR, CalcInput.WHAT_IF_DAYS_SO_FAR -> R.string.in_days_so_far
    CalcInput.TARGET_DAYS_LEFT -> R.string.in_days_left
    CalcInput.TARGET_TARGET -> R.string.in_target_average
    CalcInput.WHAT_IF_DAYS_AHEAD -> R.string.in_days_ahead
    CalcInput.WHAT_IF_KCAL -> R.string.in_kcal_ahead
    CalcInput.SPLIT_AVERAGE, CalcInput.TRAINING_AVERAGE -> R.string.in_average_per_day
    CalcInput.SPLIT_FIXED -> if (fixedPart == FixedPart.WEEKDAYS) R.string.in_weekday_kcal else R.string.in_weekend_kcal
    CalcInput.TRAINING_DAYS -> R.string.in_training_days
    CalcInput.TRAINING_EXTRA -> R.string.in_training_extra
    CalcInput.BREAK_WEEKS -> R.string.in_break_weeks
    CalcInput.BREAK_LENGTH -> R.string.in_break_length
    CalcInput.BREAK_KCAL -> R.string.in_break_kcal
    CalcInput.REVERSE_FROM -> R.string.in_from
    CalcInput.REVERSE_TO -> R.string.in_to
    CalcInput.REVERSE_STEP -> R.string.in_step
    CalcInput.REVERSE_EVERY -> R.string.in_every
}

/** Notes on what the app could not fill in for [calculator]. */
internal fun missingNotes(calculator: Calculator, state: CalculatorsUiState): List<UiText> {
    val app = state.app
    val notes = mutableListOf<UiText>()
    if (calculator in listOf(Calculator.TARGET_AVERAGE, Calculator.WHAT_IF) && app.periodAverage == null) {
        notes += uiText(R.string.note_no_logged_days)
    }
    if (calculator != Calculator.DIET_BREAK && app.target == null) notes += uiText(R.string.note_no_target)
    val burn = app.burn
    if (calculator in listOf(Calculator.DIET_BREAK, Calculator.REVERSE_DIET) && burn is Burn.NeedsWeeks) {
        notes += uiPlural(R.plurals.note_burn_needs_weeks, burn.weeks)
    }
    if (calculator == Calculator.DIET_BREAK && state.dietStart.date == null) {
        notes += uiText(R.string.note_no_diet_start)
    }
    return notes
}
