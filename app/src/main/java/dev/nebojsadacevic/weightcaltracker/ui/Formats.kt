package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.CalorieAverage
import dev.nebojsadacevic.weightcaltracker.domain.CalorieNeed
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalProgress
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.RateStatus
import dev.nebojsadacevic.weightcaltracker.domain.TrendChange
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** How values are written on screen. */
object Formats {
    /** The minus sign, which is wider than a hyphen and lines up with the plus sign. */
    private const val MINUS = '\u2212'

    private val locale = Locale.UK
    private val longDate = DateTimeFormatter.ofPattern("EEE d MMM yyyy", locale)
    private val weekday = DateTimeFormatter.ofPattern("EEE", locale)
    private val month = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    private val shortMonth = DateTimeFormatter.ofPattern("MMM", locale)
    private val fullDate = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
    private val shortDate = DateTimeFormatter.ofPattern("d MMM", locale)
    private val clock = DateTimeFormatter.ofPattern("HH:mm", locale)

    /** Weight in kg with one decimal, without the unit. */
    fun kg(grams: Int): String =
        BigDecimal(grams).movePointLeft(3).setScale(1, RoundingMode.HALF_UP).toPlainString()

    fun tenths(value: Int): String = BigDecimal(value).movePointLeft(1).toPlainString()

    fun date(date: LocalDate): String = date.format(longDate)

    fun relativeDate(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date(date)
    }

    fun lastWeight(grams: Int, date: LocalDate, today: LocalDate): String =
        "Last: ${kg(grams)} kg, ${relativeDate(date, today)}"

    /** A change in weight with its sign, such as "+0.4 kg". */
    fun signedKg(grams: Int): String {
        val text = kg(grams)
        return when {
            text.trimStart('-').all { it == '0' || it == '.' } -> "0.0 kg"
            grams > 0 -> "+$text kg"
            else -> "$MINUS${text.trimStart('-')} kg"
        }
    }

    /** The trend weight change with the number of weighed days it covers. */
    fun trend(change: TrendChange): String {
        val days = if (change.values == 1) "1 day" else "${change.values} days"
        return if (change.steady) "Steady ($days)" else "${signedKg(change.grams)} ($days)"
    }

    /** A weekly rate with two decimals, such as "−0.35 kg/week". */
    fun weeklyRate(gramsPerWeek: Double): String {
        val kg = BigDecimal(gramsPerWeek).movePointLeft(3).setScale(2, RoundingMode.HALF_UP)
        return when {
            kg.signum() == 0 -> "0.00 kg/week"
            kg.signum() > 0 -> "+$kg kg/week"
            else -> "$MINUS${kg.abs()} kg/week"
        }
    }

    /** A day and month, such as "28 Nov". */
    fun shortDate(date: LocalDate): String = date.format(shortDate)

    /**
     * The calorie averages for the title line: "Avg 1850 \u2192 1900", the average of the
     * earlier days and then with today. Only one of them is shown when the other is missing.
     */
    fun averageKcal(average: CalorieAverage?, withToday: CalorieAverage?): String? = when {
        average != null && withToday != null -> "Avg ${average.kcal} \u2192 ${withToday.kcal}"
        average != null -> "Avg ${average.kcal}"
        withToday != null -> "Avg ${withToday.kcal} incl. today"
        else -> null
    }

    /** What to eat today to reach the target average, and what is left of it. */
    fun calorieNeed(need: CalorieNeed): String = when {
        need.alreadyOver -> "Over target"
        need.eatenKcal == 0 -> "Eat ${need.neededKcal}"
        need.leftKcal == 0 -> "${need.neededKcal} reached"
        else -> "Eat ${need.neededKcal} \u00b7 ${need.leftKcal} left"
    }

    /** What a goal is, such as "Lose to 80.0 kg" or "Maintain 90.0 kg ±1.0 kg". */
    fun goal(goal: Goal): String = when (goal.type) {
        GoalType.LOSE -> "Lose to ${kg(goal.targetGrams)} kg"
        GoalType.GAIN -> "Gain to ${kg(goal.targetGrams)} kg"
        GoalType.MAINTAIN -> "Maintain ${kg(goal.targetGrams)} kg ±${kg(goal.rangeGrams)} kg"
    }

    fun rateStatus(status: RateStatus): String = when (status) {
        RateStatus.ON_TRACK -> "On track"
        RateStatus.FASTER -> "Faster than planned"
        RateStatus.SLOWER -> "Slower than planned"
        RateStatus.WRONG_DIRECTION -> "Wrong direction"
    }

    /** The title line of Today's goal card: the kind of goal and when it is reached. */
    fun goalSummary(progress: GoalProgress): String = when (progress) {
        is GoalProgress.Maintain -> "Maintain"
        is GoalProgress.Directional -> {
            val kind = if (progress.goal.type == GoalType.LOSE) "Lose" else "Gain"
            val p = progress.progress
            val date = p.dateAtCurrentRate
            when {
                p.reached -> "$kind · reached"
                date != null -> "$kind · by ${date.format(fullDate)}"
                else -> "$kind · no estimate"
            }
        }
    }

    /** The big figure of the goal card with the words under it, such as "8.6 kg" and "to 80.0 kg". */
    fun goalDistance(progress: GoalProgress): Pair<String, String> = when (progress) {
        is GoalProgress.Directional ->
            "${kg(progress.progress.remainingGrams)} kg" to "to ${kg(progress.goal.targetGrams)} kg"
        is GoalProgress.Maintain -> {
            val off = progress.progress.offTargetGrams
            val target = kg(progress.goal.targetGrams)
            val distance = kg(abs(off))
            "$distance kg" to when {
                distance == "0.0" -> "from $target kg"
                off > 0 -> "above $target kg"
                else -> "below $target kg"
            }
        }
    }

    /** How the goal is going, such as "On track", "Target reached" or "In range". */
    fun goalStatusText(progress: GoalProgress): String = when (progress) {
        is GoalProgress.Maintain -> if (progress.progress.inRange) "In range" else "Out of range"
        is GoalProgress.Directional -> {
            val p = progress.progress
            if (p.reached) "Target reached" else p.status?.let(::rateStatus) ?: "Needs more weigh-ins"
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

    /** How the goal is going and the current rate, such as "On track · −0.70 kg/week". */
    fun goalStatus(progress: GoalProgress): String {
        val status = goalStatusText(progress)
        val perWeek = displayedRate(progress) ?: return status
        return "$status · ${weeklyRate(perWeek)}"
    }

    /** The day of the month without a leading zero. */
    fun dayNumber(date: LocalDate): String = date.dayOfMonth.toString()

    /** Short weekday, such as "Tue". */
    fun weekday(date: LocalDate): String = date.format(weekday)

    fun month(date: LocalDate): String = date.format(month)

    fun shortMonth(date: LocalDate): String = date.format(shortMonth)

    fun time(time: LocalTime): String = time.format(clock)

    fun time(dateTime: LocalDateTime): String = dateTime.format(clock)
}
