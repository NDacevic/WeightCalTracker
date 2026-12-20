package dev.nebojsadacevic.weightcaltracker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.nebojsadacevic.weightcaltracker.domain.AutoBackupSettings
import dev.nebojsadacevic.weightcaltracker.domain.BACKUPS_KEPT_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailure
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailureReason
import dev.nebojsadacevic.weightcaltracker.domain.CALORIE_TARGET_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.DEFAULT_BACKUPS_KEPT
import dev.nebojsadacevic.weightcaltracker.domain.DEFAULT_BACKUP_TIME
import dev.nebojsadacevic.weightcaltracker.domain.CALORIE_WEEKS_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.DEFAULT_BURN_WEEKS
import dev.nebojsadacevic.weightcaltracker.domain.BURN_WEEKS_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.DEFAULT_CALORIE_WEEKS
import dev.nebojsadacevic.weightcaltracker.domain.DietBreakSettings
import dev.nebojsadacevic.weightcaltracker.domain.ReverseDietPlan
import dev.nebojsadacevic.weightcaltracker.domain.TrendSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** The settings, remembered between runs: the trend's, the calories', and the calculators' saved values. */
interface SettingsRepository {
    /** The current settings. Emits again whenever one changes. */
    val settings: Flow<TrendSettings>

    suspend fun setSmoothing(value: Int)

    suspend fun setPrediction(value: Int)

    suspend fun setWeighting(value: Int)

    /** The calories the user intends to eat per day; null while none is set. */
    val calorieTarget: Flow<Int?>

    /** Sets the daily calorie target, or removes it with null. */
    suspend fun setCalorieTarget(value: Int?)

    /** How many weeks before this one the calorie average starts. */
    val calorieWeeks: Flow<Int>

    suspend fun setCalorieWeeks(value: Int)

    /** Whether the daily calorie target follows the estimated burn (PLAN 5.6). Off at first. */
    val autoAdjustTarget: Flow<Boolean>

    suspend fun setAutoAdjustTarget(value: Boolean)

    /** How many weeks the estimated burn averages. */
    val burnWeeks: Flow<Int>

    suspend fun setBurnWeeks(value: Int)

    /** The diet break planner's saved values (PLAN 8.4). */
    val dietBreak: Flow<DietBreakSettings>

    /** Changes the diet break planner's saved values, reading and writing them in one step. */
    suspend fun updateDietBreak(change: (DietBreakSettings) -> DietBreakSettings)

    /** The reverse diet that was started (PLAN 8.4); null when none is. */
    val reverseDiet: Flow<ReverseDietPlan?>

    /** Saves a started reverse diet, or forgets it with null. */
    suspend fun setReverseDiet(plan: ReverseDietPlan?)

    /** The daily backup's folder, time and number kept, and how the last one went (PLAN 7.3). */
    val autoBackup: Flow<AutoBackupSettings>

    /** Changes the daily backup's values, reading and writing them in one step. */
    suspend fun updateAutoBackup(change: (AutoBackupSettings) -> AutoBackupSettings)
}

/** Keeps the settings in a DataStore. */
class DataStoreSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository {
    /**
     * The stored settings. A file that cannot be read counts as one with nothing set, so
     * every setting has its default and the screens still open; nothing is written over it.
     */
    private val stored: Flow<Preferences> = store.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    override val settings: Flow<TrendSettings> = stored.map { preferences ->
        // A stored value outside its range (never written by this app) is brought into it.
        TrendSettings.clamped(
            smoothing = preferences[SMOOTHING] ?: TrendSettings.DEFAULT_SMOOTHING,
            prediction = preferences[PREDICTION] ?: TrendSettings.DEFAULT_PREDICTION,
            weighting = preferences[WEIGHTING] ?: TrendSettings.DEFAULT_WEIGHTING,
        )
    }

    override suspend fun setSmoothing(value: Int) = write(SMOOTHING, value.coerceIn(TrendSettings.WINDOW_RANGE))

    override suspend fun setPrediction(value: Int) = write(PREDICTION, value.coerceIn(TrendSettings.WINDOW_RANGE))

    override suspend fun setWeighting(value: Int) =
        write(WEIGHTING, value.coerceIn(TrendSettings.WEIGHTING_RANGE))

    override val calorieTarget: Flow<Int?> = stored.map { preferences ->
        preferences[CALORIE_TARGET]?.takeIf { it in CALORIE_TARGET_RANGE }
    }

    override suspend fun setCalorieTarget(value: Int?) {
        store.edit {
            if (value == null) it.remove(CALORIE_TARGET) else it[CALORIE_TARGET] = value.coerceIn(CALORIE_TARGET_RANGE)
        }
    }

    override val calorieWeeks: Flow<Int> = stored.map { preferences ->
        (preferences[CALORIE_WEEKS] ?: DEFAULT_CALORIE_WEEKS).coerceIn(CALORIE_WEEKS_RANGE)
    }

    override suspend fun setCalorieWeeks(value: Int) = write(CALORIE_WEEKS, value.coerceIn(CALORIE_WEEKS_RANGE))

    override val autoAdjustTarget: Flow<Boolean> = stored.map { it[AUTO_ADJUST_TARGET] ?: false }

    override suspend fun setAutoAdjustTarget(value: Boolean) {
        store.edit { it[AUTO_ADJUST_TARGET] = value }
    }

    override val burnWeeks: Flow<Int> = stored.map { preferences ->
        (preferences[BURN_WEEKS] ?: DEFAULT_BURN_WEEKS).coerceIn(BURN_WEEKS_RANGE)
    }

    override suspend fun setBurnWeeks(value: Int) = write(BURN_WEEKS, value.coerceIn(BURN_WEEKS_RANGE))

    override val dietBreak: Flow<DietBreakSettings> = stored.map { it.dietBreak() }

    private fun Preferences.dietBreak(): DietBreakSettings {
        val preferences = this
        return DietBreakSettings(
            start = preferences[DIET_BREAK_START]?.let(LocalDate::ofEpochDay),
            weeks = preferences[DIET_BREAK_WEEKS]?.coerceIn(DIET_BREAK_WEEKS_RANGE),
            breakWeeks = preferences[DIET_BREAK_LENGTH]?.coerceIn(DIET_BREAK_WEEKS_RANGE),
            kcal = preferences[DIET_BREAK_KCAL]?.takeIf { it in CALORIE_TARGET_RANGE },
            useBurn = preferences[DIET_BREAK_USE_BURN] ?: false,
            setsTarget = preferences[DIET_BREAK_SETS_TARGET] ?: false,
        )
    }

    override suspend fun updateDietBreak(change: (DietBreakSettings) -> DietBreakSettings) {
        store.edit {
            val value = change(it.dietBreak())
            fun <T> put(key: Preferences.Key<T>, value: T?) {
                if (value == null) it.remove(key) else it[key] = value
            }
            put(DIET_BREAK_START, value.start?.toEpochDay())
            put(DIET_BREAK_WEEKS, value.weeks?.coerceIn(DIET_BREAK_WEEKS_RANGE))
            put(DIET_BREAK_LENGTH, value.breakWeeks?.coerceIn(DIET_BREAK_WEEKS_RANGE))
            put(DIET_BREAK_KCAL, value.kcal?.coerceIn(CALORIE_TARGET_RANGE))
            it[DIET_BREAK_USE_BURN] = value.useBurn
            it[DIET_BREAK_SETS_TARGET] = value.setsTarget
        }
    }

    override val reverseDiet: Flow<ReverseDietPlan?> = stored.map { preferences ->
        val from = preferences[REVERSE_FROM] ?: return@map null
        val to = preferences[REVERSE_TO] ?: return@map null
        val step = preferences[REVERSE_STEP] ?: return@map null
        val every = preferences[REVERSE_EVERY] ?: return@map null
        val start = preferences[REVERSE_START] ?: return@map null
        ReverseDietPlan(from, to, step, every, LocalDate.ofEpochDay(start))
    }

    override suspend fun setReverseDiet(plan: ReverseDietPlan?) {
        store.edit {
            if (plan == null) {
                listOf(REVERSE_FROM, REVERSE_TO, REVERSE_STEP, REVERSE_EVERY).forEach(it::remove)
                it.remove(REVERSE_START)
            } else {
                it[REVERSE_FROM] = plan.fromKcal
                it[REVERSE_TO] = plan.toKcal
                it[REVERSE_STEP] = plan.stepKcal
                it[REVERSE_EVERY] = plan.everyWeeks
                it[REVERSE_START] = plan.start.toEpochDay()
            }
        }
    }

    override val autoBackup: Flow<AutoBackupSettings> = stored.map { it.autoBackup() }

    private fun Preferences.autoBackup(): AutoBackupSettings {
        val preferences = this
        val failureAt = preferences[BACKUP_FAILURE_AT]?.let(::dateTimeOrNull)
        val failureReason = preferences[BACKUP_FAILURE_REASON]?.let { name ->
            BackupFailureReason.entries.firstOrNull { it.name == name }
        }
        return AutoBackupSettings(
            folder = preferences[BACKUP_FOLDER],
            folderName = preferences[BACKUP_FOLDER_NAME],
            time = preferences[BACKUP_MINUTE]?.takeIf { it in 0 until MINUTES_PER_DAY }
                ?.let { LocalTime.of(it / 60, it % 60) } ?: DEFAULT_BACKUP_TIME,
            keep = (preferences[BACKUP_KEEP] ?: DEFAULT_BACKUPS_KEPT).coerceIn(BACKUPS_KEPT_RANGE),
            lastBackup = preferences[BACKUP_LAST]?.let(::dateTimeOrNull),
            failure = if (failureAt != null && failureReason != null) BackupFailure(failureAt, failureReason) else null,
        )
    }

    override suspend fun updateAutoBackup(change: (AutoBackupSettings) -> AutoBackupSettings) {
        store.edit {
            val value = change(it.autoBackup())
            fun <T> put(key: Preferences.Key<T>, value: T?) {
                if (value == null) it.remove(key) else it[key] = value
            }
            put(BACKUP_FOLDER, value.folder)
            put(BACKUP_FOLDER_NAME, value.folderName)
            it[BACKUP_MINUTE] = value.time.hour * 60 + value.time.minute
            it[BACKUP_KEEP] = value.keep.coerceIn(BACKUPS_KEPT_RANGE)
            put(BACKUP_LAST, value.lastBackup?.toString())
            put(BACKUP_FAILURE_AT, value.failure?.at?.toString())
            put(BACKUP_FAILURE_REASON, value.failure?.reason?.name)
        }
    }

    private fun dateTimeOrNull(text: String): LocalDateTime? = runCatching { LocalDateTime.parse(text) }.getOrNull()

    private suspend fun write(key: Preferences.Key<Int>, value: Int) {
        store.edit { it[key] = value }
    }

    private companion object {
        val SMOOTHING = intPreferencesKey("smoothing")
        val PREDICTION = intPreferencesKey("prediction")
        // Keeps the setting's first name, so that what is already stored is still read.
        val WEIGHTING = intPreferencesKey("recent_weight")
        val CALORIE_TARGET = intPreferencesKey("calorie_target")
        val CALORIE_WEEKS = intPreferencesKey("calorie_weeks")
        val AUTO_ADJUST_TARGET = booleanPreferencesKey("auto_adjust_target")
        val BURN_WEEKS = intPreferencesKey("burn_weeks")
        val DIET_BREAK_WEEKS = intPreferencesKey("diet_break_weeks")
        val DIET_BREAK_START = longPreferencesKey("diet_break_start")
        val DIET_BREAK_LENGTH = intPreferencesKey("diet_break_length")
        val DIET_BREAK_KCAL = intPreferencesKey("diet_break_kcal")
        val DIET_BREAK_USE_BURN = booleanPreferencesKey("diet_break_use_burn")
        val DIET_BREAK_SETS_TARGET = booleanPreferencesKey("diet_break_sets_target")
        val REVERSE_FROM = intPreferencesKey("reverse_diet_from")
        val REVERSE_TO = intPreferencesKey("reverse_diet_to")
        val REVERSE_STEP = intPreferencesKey("reverse_diet_step")
        val REVERSE_EVERY = intPreferencesKey("reverse_diet_every")
        val REVERSE_START = longPreferencesKey("reverse_diet_start")
        val BACKUP_FOLDER = stringPreferencesKey("backup_folder")
        val BACKUP_FOLDER_NAME = stringPreferencesKey("backup_folder_name")
        val BACKUP_MINUTE = intPreferencesKey("backup_minute_of_day")
        val BACKUP_KEEP = intPreferencesKey("backup_keep")
        val BACKUP_LAST = stringPreferencesKey("backup_last")
        val BACKUP_FAILURE_AT = stringPreferencesKey("backup_failure_at")
        val BACKUP_FAILURE_REASON = stringPreferencesKey("backup_failure_reason")
        const val MINUTES_PER_DAY = 24 * 60
        val DIET_BREAK_WEEKS_RANGE = 1..104
    }
}

/**
 * What happens to a settings file that is damaged: it is replaced by an empty one, so the
 * settings go back to their defaults. Without it, every read would fail.
 */
internal val resetDamagedSettings = ReplaceFileCorruptionHandler { emptyPreferences() }

/** The app's settings file, in its private storage. */
private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(
    // The file's first name, which it keeps so that the stored settings are still found.
    name = "stat_settings",
    corruptionHandler = resetDamagedSettings,
)

fun settingsRepository(context: Context): SettingsRepository =
    DataStoreSettingsRepository(context.applicationContext.settingsStore)
