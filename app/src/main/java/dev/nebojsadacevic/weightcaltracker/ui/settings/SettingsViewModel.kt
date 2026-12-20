package dev.nebojsadacevic.weightcaltracker.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.annotation.StringRes
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.data.AutoBackup
import dev.nebojsadacevic.weightcaltracker.data.Backup
import dev.nebojsadacevic.weightcaltracker.data.BackupException
import dev.nebojsadacevic.weightcaltracker.data.BackupProblem
import dev.nebojsadacevic.weightcaltracker.data.LibraFile
import dev.nebojsadacevic.weightcaltracker.data.LibraImport
import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.domain.AutoBackupSettings
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailureReason
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.domain.backupFileName
import dev.nebojsadacevic.weightcaltracker.domain.missingEntries
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.Today
import dev.nebojsadacevic.weightcaltracker.ui.AppMessage
import dev.nebojsadacevic.weightcaltracker.ui.UiText
import dev.nebojsadacevic.weightcaltracker.ui.AppMessages
import dev.nebojsadacevic.weightcaltracker.ui.uiPlural
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** What is being asked or reported about a file. */
sealed interface DataDialog {
    /** Shows what a Libra file holds and asks whether to merge it or replace the weigh-ins. */
    data class Libra(
        val file: LibraFile,
        /** The weigh-ins that the app does not have yet. */
        val additions: LogData,
        /** How many weigh-ins the app has, which replacing removes. */
        val currentWeighIns: Int,
    ) : DataDialog

    /** Asks whether to merge a backup with the app's entries or replace them. */
    data class Restore(
        val backup: LogData,
        val current: LogData,
        /** What merging would add. */
        val additions: LogData,
    ) : DataDialog

    data class Notice(val title: UiText, val text: UiText) : DataDialog
}

/** A problem with a file that the screen words itself, such as one that is too large. */
class FileProblem(@StringRes val text: Int) : IOException()

data class DataState(
    val busy: Boolean = false,
    val dialog: DataDialog? = null,
)

/**
 * Import, export and restore, and the daily backup, behind the Settings screen. Every change
 * to the entries can be undone.
 */
class SettingsViewModel(
    private val repository: LogRepository,
    private val appMessages: AppMessages,
    private val today: Today,
    private val backups: AutoBackup,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val background: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val mutableState = MutableStateFlow(DataState())
    val state: StateFlow<DataState> = mutableState.asStateFlow()

    /** The app's today, for when the last backup was. */
    val date: StateFlow<LocalDate> = today.date

    /** The daily backup's settings (PLAN 7.3); null while they are read. */
    val autoBackup: StateFlow<AutoBackupSettings?> =
        backups.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Backs up to [folder], picked with the system's folder picker, each day from now on, and once at once. */
    fun useBackupFolder(folder: String) = work(R.string.backup_not_saved) { savedOrWhy(backups.useFolder(folder)) }

    fun backUpNow() = work(R.string.backup_not_saved) { savedOrWhy(backups.backUpNow()) }

    fun turnOffAutoBackup() {
        viewModelScope.launch { backups.turnOff() }
    }

    fun setBackupTime(hour: Int, minute: Int) {
        viewModelScope.launch { backups.setTime(LocalTime.of(hour, minute)) }
    }

    /** A step of the number of backups kept, or a typed one; null while what is typed is not one. */
    fun setBackupsKept(keep: Int?) {
        if (keep != null) viewModelScope.launch { backups.setKeep(keep) }
    }

    private suspend fun savedOrWhy(failure: BackupFailureReason?): DataDialog {
        if (failure != null) return DataDialog.Notice(uiText(R.string.backup_not_saved), Formats.backupFailure(failure))
        val folder = backups.settings.first().folderName
        return DataDialog.Notice(
            uiText(R.string.backup_saved),
            if (folder != null) uiText(R.string.backup_saved_in, folder) else uiText(R.string.backup_saved_in_folder),
        )
    }

    fun openLibra(read: () -> ByteArray) = work(R.string.file_not_read) {
        val file = withContext(background) {
            LibraImport.parse(read().decodeToString(), zone())
        }
        if (file.weighIns.isEmpty()) {
            DataDialog.Notice(uiText(R.string.nothing_to_import), uiText(R.string.no_weigh_ins_found))
        } else {
            val current = current()
            val additions = missingEntries(current, LogData(weighIns = file.weighIns))
            DataDialog.Libra(file, additions, current.weighIns.size)
        }
    }

    fun openBackup(read: () -> ByteArray) = work(R.string.file_not_read) {
        val backup = withContext(background) { Backup.read(read()) }
        if (backup.isEmpty) {
            DataDialog.Notice(uiText(R.string.nothing_to_restore), uiText(R.string.backup_has_no_entries))
        } else {
            val current = current()
            DataDialog.Restore(backup, current, missingEntries(current, backup))
        }
    }

    /** The name the backup file is offered under, with the date and time now. */
    fun exportFileName(): String = backupFileName(today.now())

    /** @param write stores the backup in the file the user chose. */
    fun export(write: (ByteArray) -> Unit) = work(R.string.backup_not_saved) {
        val data = current()
        withContext(background) { write(Backup.write(data)) }
        DataDialog.Notice(uiText(R.string.backup_saved), uiText(R.string.backup_holds, describe(data)))
    }

    fun mergeLibra() {
        val dialog = mutableState.value.dialog as? DataDialog.Libra ?: return
        add(LogData(weighIns = dialog.file.weighIns), R.string.imported)
    }

    /** Puts the file's weigh-ins in place of the app's. A Libra file has no calories. */
    fun replaceWithLibra() {
        val dialog = mutableState.value.dialog as? DataDialog.Libra ?: return
        work(R.string.nothing_imported) {
            val imported = LogData(weighIns = dialog.file.weighIns)
            val undo = repository.replaceWeighIns(imported.weighIns)
            appMessages.send(AppMessage(uiText(R.string.replaced_with, describe(imported)), undo))
            null
        }
    }

    fun merge() {
        val dialog = mutableState.value.dialog as? DataDialog.Restore ?: return
        add(dialog.backup, R.string.added)
    }

    fun replace() {
        val dialog = mutableState.value.dialog as? DataDialog.Restore ?: return
        work(R.string.backup_not_restored) {
            val undo = repository.replaceAll(dialog.backup)
            appMessages.send(AppMessage(uiText(R.string.restored, describe(dialog.backup)), undo))
            null
        }
    }

    fun dismiss() = mutableState.update { it.copy(dialog = null) }

    /** @param done the message after adding, such as "Added 3 weigh-ins". */
    private fun add(data: LogData, @StringRes done: Int) = work(R.string.nothing_added) {
        // Compared again, in case the entries changed while the question was open.
        val additions = missingEntries(current(), data)
        if (!additions.isEmpty) {
            val undo = repository.add(additions)
            appMessages.send(AppMessage(uiText(done, describe(additions)), undo))
        }
        null
    }

    private suspend fun current() = repository.snapshot()

    /** Runs one task at a time, showing the dialog it returns or why it failed. */
    private fun work(@StringRes failure: Int, task: suspend () -> DataDialog?) {
        if (mutableState.value.busy) return
        mutableState.value = DataState(busy = true)
        viewModelScope.launch {
            val dialog = try {
                task()
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                DataDialog.Notice(uiText(failure), backupProblem(e.problem))
            } catch (e: FileProblem) {
                DataDialog.Notice(uiText(failure), uiText(e.text))
            } catch (_: Exception) {
                // The system's own wording, such as for a full disk, can name files and the
                // app's inner workings, so it is not shown.
                DataDialog.Notice(uiText(failure), uiText(R.string.unexpected_problem))
            }
            mutableState.value = DataState(dialog = dialog)
        }
    }
}

/** Why a file cannot be restored, in words. */
fun backupProblem(problem: BackupProblem): UiText = when (problem) {
    BackupProblem.TooLarge -> uiText(R.string.backup_too_large)
    BackupProblem.Damaged -> uiText(R.string.backup_damaged)
    BackupProblem.NotABackup -> uiText(R.string.not_a_backup)
    BackupProblem.OtherVersion -> uiText(R.string.backup_other_version)
    is BackupProblem.MissingFile -> uiText(R.string.backup_missing_file, problem.name)
    is BackupProblem.DamagedRow -> uiText(R.string.backup_damaged_row, problem.file, problem.row)
}

/** For example "3 weigh-ins and 1 calorie entry", or "3 weigh-ins, 1 calorie entry, 2 goals and 5 saved foods". */
fun describe(data: LogData): UiText {
    val parts = buildList {
        if (data.weighIns.isNotEmpty()) add(uiPlural(R.plurals.weigh_ins, data.weighIns.size))
        if (data.calorieEntries.isNotEmpty()) add(uiPlural(R.plurals.calorie_entries, data.calorieEntries.size))
        if (data.goals.isNotEmpty()) add(uiPlural(R.plurals.goals, data.goals.size))
        if (data.foods.isNotEmpty()) add(uiPlural(R.plurals.saved_foods, data.foods.size))
    }
    return when (parts.size) {
        0 -> uiPlural(R.plurals.weigh_ins, 0)
        1 -> parts[0]
        2 -> uiText(R.string.list_two, parts[0], parts[1])
        3 -> uiText(R.string.list_three, parts[0], parts[1], parts[2])
        else -> uiText(R.string.list_four, parts[0], parts[1], parts[2], parts[3])
    }
}
