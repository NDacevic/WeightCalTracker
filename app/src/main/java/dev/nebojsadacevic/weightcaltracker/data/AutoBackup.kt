package dev.nebojsadacevic.weightcaltracker.data

import dev.nebojsadacevic.weightcaltracker.domain.AutoBackupSettings
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailure
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailureReason
import dev.nebojsadacevic.weightcaltracker.domain.backupDue
import dev.nebojsadacevic.weightcaltracker.domain.backupFileName
import dev.nebojsadacevic.weightcaltracker.domain.backupsToDelete
import dev.nebojsadacevic.weightcaltracker.domain.nextBackupTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.LocalTime

/** Wakes the app at a time to make the daily backup, even while the phone sleeps. */
interface BackupAlarm {
    /** Replaces the alarm set before, if any. */
    fun set(at: LocalDateTime)

    fun cancel()
}

/** The daily backup to a folder on the phone (PLAN 7.3). */
interface AutoBackup {
    val settings: Flow<AutoBackupSettings>

    /** Backs up to [folder] from now on, starting with a backup at once; null if that worked. */
    suspend fun useFolder(folder: String): BackupFailureReason?

    /** Stops the daily backup. The backups already saved stay in the folder. */
    suspend fun turnOff()

    suspend fun setTime(time: LocalTime)

    suspend fun setKeep(keep: Int)

    /** Backs up now, whether one is due or not; null if that worked. */
    suspend fun backUpNow(): BackupFailureReason?

    /**
     * Makes the backup if its time passed without one, as when the phone was off then, and
     * sets the alarm for the next. Called by the alarm, after the phone starts, and when the
     * app is opened.
     */
    suspend fun catchUp()
}

/**
 * Saves the backup in the folder picked by the user, the same file as Export backup makes,
 * named by the date and time; then deletes the oldest backups there beyond the number kept. Nothing is
 * deleted when the backup could not be saved.
 */
class FolderAutoBackup(
    private val logs: LogRepository,
    private val store: SettingsRepository,
    private val folders: BackupFolders,
    private val alarm: BackupAlarm,
    private val now: () -> LocalDateTime,
    private val background: CoroutineDispatcher = Dispatchers.IO,
) : AutoBackup {
    override val settings: Flow<AutoBackupSettings> = store.autoBackup

    /** One backup at a time, as the alarm and opening the app can come together. */
    private val running = Mutex()

    override suspend fun useFolder(folder: String): BackupFailureReason? {
        val name = withContext(background) { folders.keep(folder) }
        val previous = store.autoBackup.first().folder
        if (previous != null && previous != folder) withContext(background) { folders.release(previous) }
        store.updateAutoBackup { it.copy(folder = folder, folderName = name, failure = null) }
        return backUpNow()
    }

    override suspend fun turnOff() {
        val folder = store.autoBackup.first().folder
        store.updateAutoBackup { it.copy(folder = null, folderName = null, failure = null) }
        alarm.cancel()
        if (folder != null) withContext(background) { folders.release(folder) }
    }

    override suspend fun setTime(time: LocalTime) {
        store.updateAutoBackup { it.copy(time = time) }
        schedule()
    }

    override suspend fun setKeep(keep: Int) {
        store.updateAutoBackup { it.copy(keep = keep) }
    }

    override suspend fun backUpNow(): BackupFailureReason? {
        val failure = running.withLock { backUp() }
        schedule()
        return failure
    }

    override suspend fun catchUp() {
        running.withLock {
            val settings = store.autoBackup.first()
            if (settings.on && backupDue(now(), settings.time, settings.lastBackup)) backUp()
        }
        schedule()
    }

    /** Null if the backup was saved, or without a folder. */
    private suspend fun backUp(): BackupFailureReason? {
        val settings = store.autoBackup.first()
        val folder = settings.folder ?: return null
        val failure = try {
            val data = logs.snapshot()
            withContext(background) {
                val bytes = Backup.write(data)
                val target = folders.open(folder)
                target.write(backupFileName(now()), bytes)
                backupsToDelete(target.names(), settings.keep).forEach { old ->
                    // A backup left over is no harm; the next one tries again.
                    try {
                        target.delete(old)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: FolderGone) {
            BackupFailureReason.FOLDER_GONE
        } catch (_: Exception) {
            BackupFailureReason.NOT_SAVED
        }
        val at = now()
        store.updateAutoBackup {
            if (failure == null) it.copy(lastBackup = at, failure = null) else it.copy(failure = BackupFailure(at, failure))
        }
        return failure
    }

    private suspend fun schedule() {
        val settings = store.autoBackup.first()
        if (settings.on) alarm.set(nextBackupTime(now(), settings.time)) else alarm.cancel()
    }
}
