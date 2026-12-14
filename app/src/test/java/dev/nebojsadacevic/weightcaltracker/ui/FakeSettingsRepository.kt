package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.DEFAULT_BURN_WEEKS
import dev.nebojsadacevic.weightcaltracker.data.SettingsRepository
import dev.nebojsadacevic.weightcaltracker.domain.StatSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Keeps the settings in memory. */
class FakeSettingsRepository(initial: StatSettings = StatSettings()) : SettingsRepository {
    private val current = MutableStateFlow(initial)
    override val settings: Flow<StatSettings> = current

    /** While true, the trend settings cannot be written, as when the phone's storage is full. */
    var failWrites = false

    private fun write() {
        if (failWrites) throw java.io.IOException("disk full")
    }

    private val target = MutableStateFlow<Int?>(null)
    override val calorieTarget: Flow<Int?> = target

    override suspend fun setCalorieTarget(value: Int?) {
        target.value = value
    }

    private val weeks = MutableStateFlow(1)
    override val calorieWeeks: Flow<Int> = weeks

    override suspend fun setCalorieWeeks(value: Int) {
        weeks.value = value
    }

    private val autoAdjust = MutableStateFlow(false)
    override val autoAdjustTarget: Flow<Boolean> = autoAdjust

    override suspend fun setAutoAdjustTarget(value: Boolean) {
        autoAdjust.value = value
    }

    private val burn = MutableStateFlow(DEFAULT_BURN_WEEKS)
    override val burnWeeks: Flow<Int> = burn

    override suspend fun setBurnWeeks(value: Int) {
        burn.value = value
    }

    override suspend fun setSmoothing(value: Int) {
        write()
        current.value = current.value.copy(smoothing = value)
    }

    override suspend fun setPrediction(value: Int) {
        current.value = current.value.copy(prediction = value)
    }

    override suspend fun setRecentWeight(value: Int) {
        write()
        current.value = current.value.copy(recentWeight = value)
    }
}
