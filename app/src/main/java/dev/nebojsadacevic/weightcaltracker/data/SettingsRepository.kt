package dev.nebojsadacevic.weightcaltracker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.nebojsadacevic.weightcaltracker.domain.CALORIE_TARGET_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.CALORIE_WEEKS_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.DEFAULT_BURN_WEEKS
import dev.nebojsadacevic.weightcaltracker.domain.BURN_WEEKS_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.DEFAULT_CALORIE_WEEKS
import dev.nebojsadacevic.weightcaltracker.domain.TrendSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/** The smoothing, prediction and weighting settings, remembered between runs. */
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
