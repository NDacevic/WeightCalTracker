package dev.nebojsadacevic.weightcaltracker.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The app's clock. The date it treats as today changes only when [refresh] is called, so that
 * every screen and the editor agree on it. Nothing else in the app reads the date or the time.
 */
class Today(private val clock: () -> LocalDateTime = LocalDateTime::now) {
    private val current = MutableStateFlow(clock().toLocalDate())

    val date: StateFlow<LocalDate> = current.asStateFlow()

    /** The time of day now. Unlike [date], it is read afresh each time. */
    fun time(): LocalTime = clock().toLocalTime()

    /** The date and time now, read afresh each time, for the daily backup. */
    fun now(): LocalDateTime = clock()

    /** Call when the app comes to the foreground, as the date may have changed. */
    fun refresh() {
        current.value = clock().toLocalDate()
    }
}
