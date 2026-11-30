package dev.nebojsadacevic.weightcaltracker.ui

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How values are written on screen. */
object Formats {
    private val locale = Locale.UK
    private val longDate = DateTimeFormatter.ofPattern("EEE d MMM yyyy", locale)
    private val dayOfMonth = DateTimeFormatter.ofPattern("EEE d", locale)
    private val month = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    private val shortMonth = DateTimeFormatter.ofPattern("MMM", locale)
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

    fun dayOfMonth(date: LocalDate): String = date.format(dayOfMonth)

    fun month(date: LocalDate): String = date.format(month)

    fun shortMonth(date: LocalDate): String = date.format(shortMonth)

    fun time(time: LocalTime): String = time.format(clock)

    fun time(dateTime: LocalDateTime): String = dateTime.format(clock)

    /** True if the typed text is a calculation rather than a single number. */
    fun isCalculation(text: String): Boolean = text.any { it in "+−×÷*/-(" }
}
