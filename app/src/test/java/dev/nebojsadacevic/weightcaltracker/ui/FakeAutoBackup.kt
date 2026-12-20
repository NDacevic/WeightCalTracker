package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.data.AutoBackup
import dev.nebojsadacevic.weightcaltracker.domain.AutoBackupSettings
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailureReason
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalTime

/** Keeps the daily backup's settings in memory and counts the backups instead of saving them. */
class FakeAutoBackup : AutoBackup {
    override val settings = MutableStateFlow(AutoBackupSettings())

    /** Why the next backups fail; null while they work. */
    var failure: BackupFailureReason? = null
    var backups = 0

    override suspend fun useFolder(folder: String): BackupFailureReason? {
        settings.value = settings.value.copy(folder = folder, folderName = "Backups")
        return backUpNow()
    }

    override suspend fun turnOff() {
        settings.value = settings.value.copy(folder = null, folderName = null, failure = null)
    }

    override suspend fun setTime(time: LocalTime) {
        settings.value = settings.value.copy(time = time)
    }

    override suspend fun setKeep(keep: Int) {
        settings.value = settings.value.copy(keep = keep)
    }

    override suspend fun backUpNow(): BackupFailureReason? {
        if (failure == null) backups++
        return failure
    }

    override suspend fun catchUp() = Unit
}
