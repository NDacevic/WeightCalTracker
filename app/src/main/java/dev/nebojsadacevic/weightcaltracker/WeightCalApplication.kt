package dev.nebojsadacevic.weightcaltracker

import android.app.Application
import dev.nebojsadacevic.weightcaltracker.data.AppDatabase
import dev.nebojsadacevic.weightcaltracker.data.GoalRepository
import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.data.RoomGoalRepository
import dev.nebojsadacevic.weightcaltracker.data.RoomLogRepository
import dev.nebojsadacevic.weightcaltracker.data.SettingsRepository
import dev.nebojsadacevic.weightcaltracker.data.settingsRepository
import dev.nebojsadacevic.weightcaltracker.ui.LogStore
import dev.nebojsadacevic.weightcaltracker.ui.Today
import dev.nebojsadacevic.weightcaltracker.ui.UndoMessages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class WeightCalApplication : Application() {
    /** Work that belongs to the app rather than to one screen, such as finishing an undo. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database: AppDatabase by lazy { AppDatabase.open(this) }
    val repository: LogRepository by lazy { RoomLogRepository(database) }
    val goals: GoalRepository by lazy { RoomGoalRepository(database) }
    val settings: SettingsRepository by lazy { settingsRepository(this) }

    val today = Today()
    val logStore: LogStore by lazy { LogStore(repository, scope) }
    val undoMessages = UndoMessages(scope)
}
