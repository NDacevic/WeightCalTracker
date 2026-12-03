package dev.nebojsadacevic.weightcaltracker.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.data.Backup
import dev.nebojsadacevic.weightcaltracker.data.BackupException
import dev.nebojsadacevic.weightcaltracker.data.GoalRepository
import dev.nebojsadacevic.weightcaltracker.data.LibraFile
import dev.nebojsadacevic.weightcaltracker.data.LibraImport
import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.domain.missingEntries
import dev.nebojsadacevic.weightcaltracker.ui.editor.UndoMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

    data class Notice(val title: String, val text: String) : DataDialog
}

data class DataState(
    val busy: Boolean = false,
    val dialog: DataDialog? = null,
)

/** Import, export and restore. Every change to the entries can be undone. */
class DataViewModel(
    private val repository: LogRepository,
    private val goalRepository: GoalRepository,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val background: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val mutableState = MutableStateFlow(DataState())
    val state: StateFlow<DataState> = mutableState.asStateFlow()

    private val messageChannel = Channel<UndoMessage>(Channel.BUFFERED)
    val messages: Flow<UndoMessage> = messageChannel.receiveAsFlow()

    fun openLibra(read: () -> ByteArray) = work("The file could not be read") {
        val file = withContext(background) {
            LibraImport.parse(read().decodeToString(), zone())
        }
        if (file.weighIns.isEmpty()) {
            DataDialog.Notice(
                "Nothing to import",
                "No weigh-ins were found. Is this a Libra export?",
            )
        } else {
            val current = current()
            val additions = missingEntries(current, LogData(weighIns = file.weighIns))
            DataDialog.Libra(file, additions, current.weighIns.size)
        }
    }

    fun openBackup(read: () -> ByteArray) = work("The file could not be read") {
        val backup = withContext(background) { Backup.read(read()) }
        if (backup.isEmpty) {
            DataDialog.Notice("Nothing to restore", "This backup has no entries.")
        } else {
            val current = current()
            DataDialog.Restore(backup, current, missingEntries(current, backup))
        }
    }

    /** @param write stores the backup in the file the user chose. */
    fun export(write: (ByteArray) -> Unit) = work("The backup was not saved") {
        val data = current()
        withContext(background) { write(Backup.write(data)) }
        DataDialog.Notice("Backup saved", "It holds ${describe(data)}.")
    }

    fun mergeLibra() {
        val dialog = mutableState.value.dialog as? DataDialog.Libra ?: return
        add(LogData(weighIns = dialog.file.weighIns), "Imported")
    }

    /** Puts the file's weigh-ins in place of the app's. A Libra file has no calories. */
    fun replaceWithLibra() {
        val dialog = mutableState.value.dialog as? DataDialog.Libra ?: return
        work("Nothing was imported") {
            val imported = LogData(weighIns = dialog.file.weighIns)
            val undo = repository.replaceWeighIns(imported.weighIns)
            messageChannel.send(UndoMessage("Replaced with ${describe(imported)}", undo))
            null
        }
    }

    fun merge() {
        val dialog = mutableState.value.dialog as? DataDialog.Restore ?: return
        add(dialog.backup, "Added")
    }

    fun replace() {
        val dialog = mutableState.value.dialog as? DataDialog.Restore ?: return
        work("The backup was not restored") {
            val goalsBefore = goalRepository.allGoals()
            val entriesUndo = repository.replaceAll(dialog.backup)
            goalRepository.replaceAll(dialog.backup.goals)
            val undo: suspend () -> Unit = {
                entriesUndo()
                goalRepository.replaceAll(goalsBefore)
            }
            messageChannel.send(UndoMessage("Restored ${describe(dialog.backup)}", undo))
            null
        }
    }

    fun dismiss() = mutableState.update { it.copy(dialog = null) }

    fun undo(message: UndoMessage) {
        viewModelScope.launch { message.undo() }
    }

    private fun add(data: LogData, verb: String) = work("Nothing was added") {
        // Compared again, in case the entries changed while the question was open.
        val additions = missingEntries(current(), data)
        if (!additions.isEmpty) {
            val goalsBefore = goalRepository.allGoals()
            val entriesUndo = repository.add(additions)
            if (additions.goals.isNotEmpty()) goalRepository.replaceAll(goalsBefore + additions.goals)
            val undo: suspend () -> Unit = {
                entriesUndo()
                goalRepository.replaceAll(goalsBefore)
            }
            messageChannel.send(UndoMessage("$verb ${describe(additions)}", undo))
        }
        null
    }

    private suspend fun current() =
        LogData(repository.allWeighIns(), repository.allCalorieEntries(), goalRepository.allGoals())

    /** Runs one task at a time, showing the dialog it returns or why it failed. */
    private fun work(failure: String, task: suspend () -> DataDialog?) {
        if (mutableState.value.busy) return
        mutableState.value = DataState(busy = true)
        viewModelScope.launch {
            val dialog = try {
                task()
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                DataDialog.Notice(failure, e.message.orEmpty())
            } catch (e: Exception) {
                DataDialog.Notice(failure, e.message ?: e.javaClass.simpleName)
            }
            mutableState.value = DataState(dialog = dialog)
        }
    }
}

/** For example "3 weigh-ins and 1 calorie entry", or "3 weigh-ins, 1 calorie entry and 2 goals". */
fun describe(data: LogData): String {
    val parts = buildList {
        if (data.weighIns.isNotEmpty()) add(count(data.weighIns.size, "weigh-in", "weigh-ins"))
        if (data.calorieEntries.isNotEmpty()) add(count(data.calorieEntries.size, "calorie entry", "calorie entries"))
        if (data.goals.isNotEmpty()) add(count(data.goals.size, "goal", "goals"))
    }
    return when (parts.size) {
        0 -> count(0, "weigh-in", "weigh-ins")
        1 -> parts[0]
        else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
    }
}

fun count(number: Int, one: String, many: String): String =
    "$number ${if (number == 1) one else many}"
