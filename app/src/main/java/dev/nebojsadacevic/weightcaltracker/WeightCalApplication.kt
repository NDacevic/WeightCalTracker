package dev.nebojsadacevic.weightcaltracker

import android.app.Application
import dev.nebojsadacevic.weightcaltracker.data.AppDatabase
import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.data.RoomLogRepository
import dev.nebojsadacevic.weightcaltracker.data.SettingsRepository
import dev.nebojsadacevic.weightcaltracker.data.settingsRepository

class WeightCalApplication : Application() {
    val repository: LogRepository by lazy { RoomLogRepository(AppDatabase.open(this)) }
    val settings: SettingsRepository by lazy { settingsRepository(this) }
}
