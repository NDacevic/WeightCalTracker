package dev.nebojsadacevic.weightcaltracker

import android.app.Application
import dev.nebojsadacevic.weightcaltracker.data.AppDatabase
import dev.nebojsadacevic.weightcaltracker.data.GoalRepository
import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.data.RoomGoalRepository
import dev.nebojsadacevic.weightcaltracker.data.RoomLogRepository
import dev.nebojsadacevic.weightcaltracker.data.SettingsRepository
import dev.nebojsadacevic.weightcaltracker.data.settingsRepository

class WeightCalApplication : Application() {
    private val database: AppDatabase by lazy { AppDatabase.open(this) }
    val repository: LogRepository by lazy { RoomLogRepository(database) }
    val goals: GoalRepository by lazy { RoomGoalRepository(database) }
    val settings: SettingsRepository by lazy { settingsRepository(this) }
}
