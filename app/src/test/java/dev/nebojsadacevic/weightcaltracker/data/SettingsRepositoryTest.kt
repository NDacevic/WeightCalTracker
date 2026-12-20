package dev.nebojsadacevic.weightcaltracker.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import dev.nebojsadacevic.weightcaltracker.domain.AutoBackupSettings
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailure
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailureReason
import dev.nebojsadacevic.weightcaltracker.domain.DietBreakSettings
import dev.nebojsadacevic.weightcaltracker.domain.ReverseDietPlan
import dev.nebojsadacevic.weightcaltracker.domain.TrendSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class SettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var file: File

    @Before
    fun create() {
        file = File(folder.root, "settings.preferences_pb")
    }

    @After
    fun close() = scope.cancel()

    private fun store() = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })

    @Test
    fun startsWithTheDefaults() = runBlocking {
        assertEquals(TrendSettings(7, 14, 0), DataStoreSettingsRepository(store()).settings.first())
    }

    @Test
    fun rememberedAfterTheAppIsReopened() = runBlocking {
        val firstRun = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        DataStoreSettingsRepository(PreferenceDataStoreFactory.create(scope = firstRun, produceFile = { file })).run {
            setSmoothing(30)
            setPrediction(5)
            setWeighting(60)
        }
        // Closing the first store, and waiting for it, stands in for the app being closed.
        firstRun.coroutineContext[Job]!!.cancelAndJoin()
        assertEquals(TrendSettings(30, 5, 60), DataStoreSettingsRepository(store()).settings.first())
    }

    @Test
    fun valuesOutOfRangeAreBroughtIntoRange() = runBlocking {
        val repository = DataStoreSettingsRepository(store())
        repository.setSmoothing(500)
        repository.setPrediction(0)
        repository.setWeighting(-3)
        assertEquals(TrendSettings(60, 1, 0), repository.settings.first())
    }

    @Test
    fun aBadStoredValueIsClampedWhenRead() = runBlocking {
        val store = store()
        store.edit {
            it[intPreferencesKey("smoothing")] = 99
            it[intPreferencesKey("recent_weight")] = -1
        }
        assertEquals(TrendSettings(60, 14, 0), DataStoreSettingsRepository(store).settings.first())
    }

    @Test
    fun changingOneSettingKeepsTheOthers() = runBlocking {
        val repository = DataStoreSettingsRepository(store())
        repository.setSmoothing(10)
        repository.setWeighting(40)
        repository.setSmoothing(12)
        assertEquals(TrendSettings(12, 14, 40), repository.settings.first())
    }

    @Test
    fun calorieTargetStartsEmptyAndIsRememberedUntilCleared() = runBlocking {
        val repository = DataStoreSettingsRepository(store())
        assertEquals(null, repository.calorieTarget.first())
        repository.setCalorieTarget(2000)
        assertEquals(2000, repository.calorieTarget.first())
        repository.setCalorieTarget(null)
        assertEquals(null, repository.calorieTarget.first())
    }

    @Test
    fun calorieTargetOutOfRangeIsBroughtIntoRange() = runBlocking {
        val repository = DataStoreSettingsRepository(store())
        repository.setCalorieTarget(99_999)
        assertEquals(20_000, repository.calorieTarget.first())
    }

    @Test
    fun calorieWeeksStartAtOneAndAreKeptInRange() = runBlocking {
        val repository = DataStoreSettingsRepository(store())
        assertEquals(1, repository.calorieWeeks.first())
        repository.setCalorieWeeks(8)
        assertEquals(8, repository.calorieWeeks.first())
        repository.setCalorieWeeks(500)
        assertEquals(52, repository.calorieWeeks.first())
        repository.setCalorieWeeks(0)
        assertEquals(1, repository.calorieWeeks.first())
    }

    @Test
    fun anUnreadableFileGivesTheDefaults() = runBlocking {
        val unreadable = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow { throw IOException("cannot read") }
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences) = throw IOException("cannot write")
        }
        val repository = DataStoreSettingsRepository(unreadable)

        assertEquals(TrendSettings(7, 14, 0), repository.settings.first())
        assertEquals(null, repository.calorieTarget.first())
        assertEquals(false, repository.autoAdjustTarget.first())
    }

    @Test
    fun aDamagedFileIsReplacedByTheDefaults() = runBlocking {
        file.writeBytes(byteArrayOf(0x0a, 0x7f, 0x12, 0x00, 0x7f, 0x7f, 0x7f))
        val store = PreferenceDataStoreFactory.create(corruptionHandler = resetDamagedSettings, scope = scope, produceFile = { file })

        assertEquals(TrendSettings(7, 14, 0), DataStoreSettingsRepository(store).settings.first())
    }

    @Test
    fun theCalculatorsValuesAreRemembered() = runBlocking {
        val repository = DataStoreSettingsRepository(store())
        assertEquals(DietBreakSettings(), repository.dietBreak.first())
        assertEquals(null, repository.reverseDiet.first())

        val dietBreak = DietBreakSettings(LocalDate.parse("2026-10-19"), 16, 2, 2550, useBurn = true, setsTarget = true)
        repository.updateDietBreak { dietBreak }
        repository.updateDietBreak { it.copy(kcal = 2600) }
        val plan = ReverseDietPlan(2000, 2300, 50, 2, LocalDate.parse("2026-12-21"))
        repository.setReverseDiet(plan)
        assertEquals(dietBreak.copy(kcal = 2600), repository.dietBreak.first())
        assertEquals(plan, repository.reverseDiet.first())

        repository.setReverseDiet(null)
        assertEquals(null, repository.reverseDiet.first())
    }

    @Test
    fun theDailyBackupIsRememberedAndTurnsOffWithoutAFolder() = runBlocking {
        val repository = DataStoreSettingsRepository(store())
        assertEquals(AutoBackupSettings(), repository.autoBackup.first())

        val failure = BackupFailure(LocalDateTime.parse("2026-12-19T04:00:01"), BackupFailureReason.FOLDER_GONE)
        val set = AutoBackupSettings(
            folder = "content://tree/backups", folderName = "Backups", time = LocalTime.of(3, 30), keep = 14,
            lastBackup = LocalDateTime.parse("2026-12-18T03:30:02"), failure = failure,
        )
        repository.updateAutoBackup { set }
        assertEquals(set, repository.autoBackup.first())

        repository.updateAutoBackup { it.copy(folder = null, folderName = null, failure = null) }
        assertEquals(set.copy(folder = null, folderName = null, failure = null), repository.autoBackup.first())
    }
}
