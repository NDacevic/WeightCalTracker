package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.domain.DaySummary
import dev.nebojsadacevic.weightcaltracker.domain.summariseDays
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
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

    /** Call when the app comes to the foreground, as the date may have changed. */
    fun refresh() {
        current.value = clock().toLocalDate()
    }
}

/**
 * The logged entries grouped into days, worked out once for every screen and the editor
 * each time the entries change.
 */
class LogStore(
    repository: LogRepository,
    scope: CoroutineScope,
    computation: CoroutineDispatcher = Dispatchers.Default,
) {
    /** Every day with data, newest first. Null until the entries have been read. */
    val days: StateFlow<List<DaySummary>?> =
        combine(repository.weighIns, repository.calorieEntries, ::summariseDays)
            .flowOn(computation)
            .stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    /** The days, waiting for them if they are still being read. */
    suspend fun current(): List<DaySummary> = days.filterNotNull().first()
}
