package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.DEFAULT_BURN_WEEKS
import dev.nebojsadacevic.weightcaltracker.data.SettingsRepository
import dev.nebojsadacevic.weightcaltracker.domain.AutoBackupSettings
import dev.nebojsadacevic.weightcaltracker.domain.DietBreakSettings
import dev.nebojsadacevic.weightcaltracker.domain.ReverseDietPlan
import dev.nebojsadacevic.weightcaltracker.domain.TrendSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Keeps the settings in memory. */
class FakeSettingsRepository(initial: TrendSettings = TrendSettings()) : SettingsRepository {
    private val current = MutableStateFlow(initial)
    override val settings: Flow<TrendSettings> = current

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

    /** The diet break planner's values as stored; readable by tests. */
    val storedDietBreak = MutableStateFlow(DietBreakSettings())
    override val dietBreak: Flow<DietBreakSettings> = storedDietBreak

    override suspend fun updateDietBreak(change: (DietBreakSettings) -> DietBreakSettings) {
        storedDietBreak.value = change(storedDietBreak.value)
    }

    /** The started reverse diet; readable by tests. */
    val reverse = MutableStateFlow<ReverseDietPlan?>(null)
    override val reverseDiet: Flow<ReverseDietPlan?> = reverse

    override suspend fun setReverseDiet(plan: ReverseDietPlan?) {
        reverse.value = plan
    }

    /** The daily backup's values as stored; readable by tests. */
    val storedAutoBackup = MutableStateFlow(AutoBackupSettings())
    override val autoBackup: Flow<AutoBackupSettings> = storedAutoBackup

    override suspend fun updateAutoBackup(change: (AutoBackupSettings) -> AutoBackupSettings) {
        storedAutoBackup.value = change(storedAutoBackup.value)
    }

    override suspend fun setSmoothing(value: Int) {
        write()
        current.value = current.value.copy(smoothing = value)
    }

    override suspend fun setPrediction(value: Int) {
        current.value = current.value.copy(prediction = value)
    }

    override suspend fun setWeighting(value: Int) {
        write()
        current.value = current.value.copy(weighting = value)
    }
}
