package dev.nebojsadacevic.weightcaltracker

import android.app.Application
import dev.nebojsadacevic.weightcaltracker.data.AppDatabase
import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.data.RoomLogRepository

class WeightCalApplication : Application() {
    val repository: LogRepository by lazy { RoomLogRepository(AppDatabase.open(this)) }
}
