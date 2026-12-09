package dev.nebojsadacevic.weightcaltracker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.nebojsadacevic.weightcaltracker.domain.StatSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The smoothing, prediction and weighting settings, remembered between runs. */
interface SettingsRepository {
    /** The current settings. Emits again whenever one changes. */
    val settings: Flow<StatSettings>

    suspend fun setSmoothing(value: Int)

    suspend fun setPrediction(value: Int)

    suspend fun setRecentWeight(value: Int)

    /** The calories the user intends to eat per day; null while none is set. */
    val calorieTarget: Flow<Int?>

    /** Sets the daily calorie target, or removes it with null. */
    suspend fun setCalorieTarget(value: Int?)
}

/** The range a daily calorie target can have. */
val CALORIE_TARGET_RANGE = 1..20_000

/** Keeps the settings in a DataStore. */
class DataStoreSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository {
    override val settings: Flow<StatSettings> = store.data.map { preferences ->
        // A stored value outside its range (never written by this app) is brought into it.
        StatSettings.clamped(
            smoothing = preferences[SMOOTHING] ?: StatSettings.DEFAULT_SMOOTHING,
            prediction = preferences[PREDICTION] ?: StatSettings.DEFAULT_PREDICTION,
            recentWeight = preferences[RECENT_WEIGHT] ?: StatSettings.DEFAULT_RECENT_WEIGHT,
        )
    }

    override suspend fun setSmoothing(value: Int) = write(SMOOTHING, value.coerceIn(StatSettings.WINDOW_RANGE))

    override suspend fun setPrediction(value: Int) = write(PREDICTION, value.coerceIn(StatSettings.WINDOW_RANGE))

    override suspend fun setRecentWeight(value: Int) =
        write(RECENT_WEIGHT, value.coerceIn(StatSettings.WEIGHTING_RANGE))

    override val calorieTarget: Flow<Int?> = store.data.map { preferences ->
        preferences[CALORIE_TARGET]?.takeIf { it in CALORIE_TARGET_RANGE }
    }

    override suspend fun setCalorieTarget(value: Int?) {
        store.edit {
            if (value == null) it.remove(CALORIE_TARGET) else it[CALORIE_TARGET] = value.coerceIn(CALORIE_TARGET_RANGE)
        }
    }

    private suspend fun write(key: Preferences.Key<Int>, value: Int) {
        store.edit { it[key] = value }
    }

    private companion object {
        val SMOOTHING = intPreferencesKey("smoothing")
        val PREDICTION = intPreferencesKey("prediction")
        val RECENT_WEIGHT = intPreferencesKey("recent_weight")
        val CALORIE_TARGET = intPreferencesKey("calorie_target")
    }
}

/** The app's settings file, in its private storage. */
private val Context.statSettingsStore: DataStore<Preferences> by preferencesDataStore(name = "stat_settings")

fun settingsRepository(context: Context): SettingsRepository =
    DataStoreSettingsRepository(context.applicationContext.statSettingsStore)
