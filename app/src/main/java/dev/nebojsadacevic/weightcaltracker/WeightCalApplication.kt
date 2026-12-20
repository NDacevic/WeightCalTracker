package dev.nebojsadacevic.weightcaltracker

import android.app.Application
import android.content.res.Configuration
import dev.nebojsadacevic.weightcaltracker.data.AppDatabase
import dev.nebojsadacevic.weightcaltracker.data.AutoBackup
import dev.nebojsadacevic.weightcaltracker.data.DocumentTreeFolders
import dev.nebojsadacevic.weightcaltracker.data.FolderAutoBackup
import dev.nebojsadacevic.weightcaltracker.data.GoalRepository
import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.data.RoomGoalRepository
import dev.nebojsadacevic.weightcaltracker.data.RoomLogRepository
import dev.nebojsadacevic.weightcaltracker.data.SettingsRepository
import dev.nebojsadacevic.weightcaltracker.data.settingsRepository
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.LogStore
import dev.nebojsadacevic.weightcaltracker.ui.Today
import dev.nebojsadacevic.weightcaltracker.ui.AppMessages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.Locale

class WeightCalApplication : Application() {
    /**
     * Work that belongs to the app rather than to one screen, such as finishing an undo or
     * saving a setting typed just before its screen was left.
     */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database: AppDatabase by lazy { AppDatabase.open(this) }
    val entries: LogRepository by lazy { RoomLogRepository(database) }
    val goals: GoalRepository by lazy { RoomGoalRepository(database) }
    val settings: SettingsRepository by lazy { settingsRepository(this) }

    val today = Today()
    val logStore: LogStore by lazy { LogStore(entries, scope) }
    val appMessages = AppMessages(scope)
    val autoBackup: AutoBackup by lazy {
        FolderAutoBackup(entries, settings, DocumentTreeFolders(this), SystemBackupAlarm(this), today::now)
    }

    override fun onCreate() {
        super.onCreate()
        useDateLocale()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The language may have changed.
        useDateLocale()
    }

    /** Dates are written in the language of the app's text. */
    private fun useDateLocale() {
        Formats.useDateLocale(Locale.forLanguageTag(getString(R.string.date_locale)))
    }
}
