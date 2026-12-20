package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailure
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailureReason
import dev.nebojsadacevic.weightcaltracker.domain.CalorieAverage
import dev.nebojsadacevic.weightcaltracker.domain.CalorieNeed
import dev.nebojsadacevic.weightcaltracker.domain.FieldProblem
import dev.nebojsadacevic.weightcaltracker.domain.MonthAverage
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.Projection
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.domain.RateStatus
import dev.nebojsadacevic.weightcaltracker.domain.TrendChange
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

/**
 * How values are written on screen. Numbers are plain strings; anything with words is
 * [UiText], looked up in strings.xml when shown.
 */
object Formats {
    /** The minus sign, which is wider than a hyphen and lines up with the plus sign. */
    private const val MINUS = '−'

    /** The decimal separator of every number the app shows. */
    const val DECIMAL_SEPARATOR = ','

    /** The date formats in one language. */
    private class DateFormats(val locale: Locale) {
        val longDate: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM yyyy", locale)
        val weekday: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", locale)
        val month: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
        val shortMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM", locale)
        val fullDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
        val shortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", locale)
        val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", locale)
    }

    /** British English until [useDateLocale] is called, which the app does as it starts. */
    @Volatile
    private var dates = DateFormats(Locale.UK)

    /**
     * Writes dates in [locale], the language of the app's text (R.string.date_locale), so that
     * month and weekday names match the words around them.
     */
    fun useDateLocale(locale: Locale) {
        if (dates.locale != locale) dates = DateFormats(locale)
    }

    /**
     * A number as the app shows it: a decimal comma and no thousands separator, such as
     * "95,4" or "1850". Typed numbers may use a comma or a point.
     */
    fun decimal(value: BigDecimal): String = value.toPlainString().replace('.', DECIMAL_SEPARATOR)

    /** Weight in kg with one decimal, without the unit, such as "95,4". */
    fun kg(grams: Int): String = decimal(BigDecimal(grams).movePointLeft(3).setScale(1, RoundingMode.HALF_UP))

    /** Weight in kg with one decimal and the unit, such as "95,4 kg". */
    fun kgText(grams: Int): UiText = uiText(R.string.kg_value, kg(grams))

    /**
     * A month's averages in History, such as "96,4 kg · 2812 kcal", with " avg" after them
     * when [avg]. Null for a month without weights or calories, which cannot happen.
     */
    fun monthAverage(average: MonthAverage, avg: Boolean): UiText? {
        val weight = average.grams?.let(::kgText)
        val kcal = average.kcal?.let { uiText(R.string.kcal_value, it) }
        val both = when {
            weight != null && kcal != null -> uiText(R.string.separated, weight, kcal)
            else -> weight ?: kcal ?: return null
        }
        return if (avg) uiText(R.string.month_average, both) else both
    }

    fun tenths(value: Int): String = decimal(BigDecimal(value).movePointLeft(1))

    fun date(date: LocalDate): String = date.format(dates.longDate)

    /** A date without the weekday, such as "11 Dec 2026", where space is short. */
    fun dateWithoutWeekday(date: LocalDate): String = date.format(dates.fullDate)

    /** Why a backup failed, and what to do. */
    fun backupFailure(reason: BackupFailureReason): UiText = when (reason) {
        BackupFailureReason.FOLDER_GONE -> uiText(R.string.backup_folder_gone)
        BackupFailureReason.NOT_SAVED -> uiText(R.string.backup_file_not_saved)
    }

    /** For example "Failed today at 04:00. The folder can't be reached…". */
    fun backupFailed(failure: BackupFailure, today: LocalDate): UiText = uiText(
        R.string.backup_failed_at, relativeDate(failure.at.toLocalDate(), today), time(failure.at), backupFailure(failure.reason),
    )

    /** For example "Last backup: Today at 04:00", or that there is none yet. */
    fun lastBackup(at: LocalDateTime?, today: LocalDate): UiText =
        if (at == null) uiText(R.string.no_backup_yet) else uiText(R.string.last_backup, relativeDate(at.toLocalDate(), today), time(at))

    fun relativeDate(date: LocalDate, today: LocalDate): UiText = when (date) {
        today -> uiText(R.string.today)
        today.minusDays(1) -> uiText(R.string.yesterday)
        else -> UiText.Raw(date(date))
    }

    fun lastWeight(grams: Int, date: LocalDate, today: LocalDate): UiText =
        uiText(R.string.last_weight, kg(grams), relativeDate(date, today))

    /** A change in weight with its sign, such as "+0,4 kg". */
    fun signedKg(grams: Int): UiText {
        val text = kg(grams)
        val signed = when {
            text.trimStart('-').all { it == '0' || it == DECIMAL_SEPARATOR } -> kg(0)
            grams > 0 -> "+$text"
            else -> "$MINUS${text.trimStart('-')}"
        }
        return uiText(R.string.kg_value, signed)
    }

    /** The trend weight change with the number of weighed days it covers. */
    fun trend(change: TrendChange): UiText {
        val days = uiPlural(R.plurals.days, change.values)
        return if (change.steady) {
            uiText(R.string.trend_steady, days)
        } else {
            uiText(R.string.trend_change, signedKg(change.grams), days)
        }
    }

    /** A weekly rate with two decimals, such as "−0,35 kg/week". */
    fun weeklyRate(gramsPerWeek: Double): UiText {
        val kg = BigDecimal(gramsPerWeek).movePointLeft(3).setScale(2, RoundingMode.HALF_UP)
        val signed = when {
            kg.signum() == 0 -> decimal(kg.abs())
            kg.signum() > 0 -> "+${decimal(kg)}"
            else -> "$MINUS${decimal(kg.abs())}"
        }
        return uiText(R.string.kg_per_week, signed)
    }

    /** Calories with a sign, such as "+2710" or "−700"; zero has none. */
    fun signedKcal(kcal: Int): String = when {
        kcal > 0 -> "+$kcal"
        kcal < 0 -> "$MINUS${-kcal}"
        else -> "0"
    }

    /** Where the projections put the weight, such as "2w: 96,2 · 4w: 96,3 · 12w: 96,5 kg". [projections] must not be empty. */
    fun projections(projections: List<Projection>): UiText {
        val parts = projections.map { uiText(R.string.projection_item, it.weeks, kg(it.grams)) }
        return uiText(R.string.kg_value, parts.reduce { line, part -> uiText(R.string.separated, line, part) })
    }

    /** A day and month, such as "28 Nov". */
    fun shortDate(date: LocalDate): String = date.format(dates.shortDate)

    /**
     * The calorie averages for the title line: "Avg 1850 → 1900", the average of the
     * earlier days and then with today. Only one of them is shown when the other is missing.
     */
    fun averageKcal(average: CalorieAverage?, withToday: CalorieAverage?): UiText? = when {
        average != null && withToday != null -> uiText(R.string.average_kcal_both, average.kcal, withToday.kcal)
        average != null -> uiText(R.string.average_kcal, average.kcal)
        withToday != null -> uiText(R.string.average_kcal_with_today, withToday.kcal)
        else -> null
    }

    /** What to eat today to reach the target average, and what is left of it. */
    fun calorieNeed(need: CalorieNeed): UiText = when {
        need.overKcal > 0 -> uiText(R.string.need_over_target, need.overKcal)
        need.eatenKcal == 0 -> uiText(R.string.need_eat, need.neededKcal)
        need.leftKcal == 0 -> uiText(R.string.need_reached, need.neededKcal)
        else -> uiText(R.string.need_eat_left, need.neededKcal, need.leftKcal)
    }

    /** Calories, such as "2500 kcal", with a ~ in front when they are a guess (PLAN 3.3). */
    fun kcal(kcal: Int, guess: Boolean = false): UiText = uiText(if (guess) R.string.kcal_guess else R.string.kcal_value, kcal)

    /** How today's calories compare with the average of the days before, such as "1875 kcal below avg". */
    fun kcalFromAverage(eaten: Int, average: CalorieAverage): UiText {
        val difference = eaten - average.kcal
        return when {
            difference < 0 -> uiText(R.string.kcal_below_average, -difference)
            difference > 0 -> uiText(R.string.kcal_above_average, difference)
            else -> uiText(R.string.kcal_at_average)
        }
    }

    /** About how many weeks until [date], such as "~16 wks"; at least one. */
    fun weeksUntil(date: LocalDate, today: LocalDate): UiText {
        val days = ChronoUnit.DAYS.between(today, date).coerceAtLeast(1)
        return uiPlural(R.plurals.weeks_estimate, ((days + 6) / 7).toInt())
    }

    /** When a lose or gain goal is reached at the current rate; null when there is no such date. */
    fun goalEstimate(progress: GoalProgress): LocalDate? =
        (progress as? GoalProgress.Directional)?.progress?.takeUnless { it.reached }?.dateAtCurrentRate

    /**
     * The top line of the goal card's pace badge: about how many weeks to go, or else why
     * there are none ("Wrong way", "Stalled", "Target reached"; "In range" for maintain).
     * Null while there are too few weigh-ins to tell.
     */
    fun paceHeadline(progress: GoalProgress, today: LocalDate): UiText? = when (progress) {
        is GoalProgress.Maintain ->
            uiText(if (progress.progress.inRange) R.string.goal_in_range else R.string.goal_out_of_range)
        is GoalProgress.Directional -> {
            val p = progress.progress
            val date = goalEstimate(progress)
            val rate = p.actualGramsPerWeek
            when {
                p.reached -> uiText(R.string.goal_target_reached)
                date != null -> weeksUntil(date, today)
                rate == null -> null
                // The rate counts towards the target, so below zero the weight moves away from it.
                rate < 0 -> uiText(R.string.pace_wrong_way)
                else -> uiText(R.string.pace_stalled)
            }
        }
    }

    /** What a goal is: its kind, a dot and the target, such as "Lose · 80.0 kg" or "Maintain · 90.0 kg". */
    fun goal(goal: Goal): UiText = uiText(R.string.goal_type_and_target, goalType(goal.type), kg(goal.targetGrams))

    /** The kind of goal on its own, such as "Lose". */
    fun goalType(type: GoalType): UiText = when (type) {
        GoalType.LOSE -> uiText(R.string.goal_type_lose)
        GoalType.MAINTAIN -> uiText(R.string.goal_type_maintain)
        GoalType.GAIN -> uiText(R.string.goal_type_gain)
    }

    fun rateStatus(status: RateStatus): UiText = when (status) {
        RateStatus.ON_TRACK -> uiText(R.string.rate_on_track)
        RateStatus.FASTER -> uiText(R.string.rate_faster)
        RateStatus.SLOWER -> uiText(R.string.rate_slower)
        RateStatus.WRONG_DIRECTION -> uiText(R.string.rate_wrong_direction)
    }

    /** The title line of Today's goal card: the kind of goal and when it is reached. */
    fun goalSummary(progress: GoalProgress): UiText = when (progress) {
        is GoalProgress.Maintain -> goalType(GoalType.MAINTAIN)
        is GoalProgress.Directional -> {
            val kind = goalType(progress.goal.type)
            val p = progress.progress
            val date = p.dateAtCurrentRate
            when {
                p.reached -> uiText(R.string.goal_summary_reached, kind)
                date != null -> uiText(R.string.goal_summary_by, kind, date.format(dates.fullDate))
                else -> uiText(R.string.goal_summary_no_estimate, kind)
            }
        }
    }

    /**
     * The big figure on the Goal card: what is left to the target for lose and gain, and for
     * maintain how far the trend is from the target, with a sign that says which side.
     */
    fun goalDistance(progress: GoalProgress): UiText = when (progress) {
        is GoalProgress.Directional -> kgText(progress.progress.remainingGrams)
        is GoalProgress.Maintain -> signedKg(progress.progress.offTargetGrams)
    }

    /** How the goal is going, such as "On track", "Target reached" or "In range". */
    fun goalStatusText(progress: GoalProgress): UiText = when (progress) {
        is GoalProgress.Maintain ->
            uiText(if (progress.progress.inRange) R.string.goal_in_range else R.string.goal_out_of_range)
        is GoalProgress.Directional -> {
            val p = progress.progress
            if (p.reached) {
                uiText(R.string.goal_target_reached)
            } else {
                p.status?.let(::rateStatus) ?: uiText(R.string.goal_needs_weigh_ins)
            }
        }
    }

    /**
     * The weekly rate of the trend weight as shown with a goal: positive when the weight goes
     * up. Null with too few weigh-ins.
     */
    fun displayedRate(progress: GoalProgress): Double? = when (progress) {
        is GoalProgress.Maintain -> progress.progress.gramsPerWeek
        // The rate is kept as progress towards the target; show it as the weight moves.
        is GoalProgress.Directional -> progress.progress.actualGramsPerWeek
            ?.let { if (progress.goal.type == GoalType.LOSE) -it else it }
    }

    /** Why a typed value cannot be used. */
    fun problem(problem: FieldProblem): UiText = when (problem) {
        FieldProblem.Required -> uiText(R.string.problem_required)
        FieldProblem.Incomplete -> uiText(R.string.problem_incomplete)
        FieldProblem.Negative -> uiText(R.string.problem_negative)
        is FieldProblem.OutOfRange ->
            uiText(R.string.problem_out_of_range, problem.min, problem.max, unit(problem.field))
        FieldProblem.BelowOneTenthKg -> uiText(R.string.problem_below_one_tenth_kg)
        is FieldProblem.AboveKg -> uiText(R.string.problem_above_kg, problem.kg)
    }

    /** The unit a number field is typed in, such as "kg". */
    fun unit(field: NumberField): UiText = when (field) {
        NumberField.WEIGHT -> uiText(R.string.unit_kg)
        NumberField.BODY_FAT -> uiText(R.string.unit_percent)
        NumberField.CALORIES -> uiText(R.string.unit_kcal)
        NumberField.DAYS, NumberField.DAYS_AHEAD, NumberField.TRAINING_DAYS -> uiText(R.string.unit_days)
        NumberField.WEEKS -> uiText(R.string.unit_weeks)
        NumberField.FOOD_KCAL -> uiText(R.string.unit_kcal)
        // The unit of an amount depends on the food, and is shown beside it.
        NumberField.FOOD_AMOUNT -> UiText.Raw("")
    }

    /** The day of the month without a leading zero. */
    fun dayNumber(date: LocalDate): String = date.dayOfMonth.toString()

    /** Short weekday, such as "Tue". */
    fun weekday(date: LocalDate): String = date.format(dates.weekday)

    fun month(date: LocalDate): String = date.format(dates.month)

    fun shortMonth(date: LocalDate): String = date.format(dates.shortMonth)

    fun time(time: LocalTime): String = time.format(dates.clock)

    fun time(dateTime: LocalDateTime): String = dateTime.format(dates.clock)
}
