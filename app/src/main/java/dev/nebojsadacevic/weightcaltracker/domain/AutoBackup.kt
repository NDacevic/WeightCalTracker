package dev.nebojsadacevic.weightcaltracker.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** The daily backup to a folder on the phone (PLAN 7.3), and how the last one went. */
data class AutoBackupSettings(
    /** The folder the backups go to, as the system names it; null while none is picked, which turns it off. */
    val folder: String? = null,
    /** The folder's name, for the screen. */
    val folderName: String? = null,
    /** The time of day the backup is made. */
    val time: LocalTime = DEFAULT_BACKUP_TIME,
    /** How many backups are kept in the folder; older ones are deleted. */
    val keep: Int = DEFAULT_BACKUPS_KEPT,
    /** When the last backup was saved; null before the first. */
    val lastBackup: LocalDateTime? = null,
    /** Why the last try failed; null once one works. */
    val failure: BackupFailure? = null,
) {
    val on: Boolean get() = folder != null
}

data class BackupFailure(val at: LocalDateTime, val reason: BackupFailureReason)

enum class BackupFailureReason {
    /** The folder was deleted, or the app may no longer write to it. */
    FOLDER_GONE,

    /** The folder was there, but the file could not be saved, as when the phone is full. */
    NOT_SAVED,
}

val DEFAULT_BACKUP_TIME: LocalTime = LocalTime.of(4, 0)
const val DEFAULT_BACKUPS_KEPT = 7
val BACKUPS_KEPT_RANGE = 1..99

/** The last moment at or before [now] that the backup was meant to be made. */
fun lastBackupTime(now: LocalDateTime, time: LocalTime): LocalDateTime {
    val today = now.toLocalDate().atTime(time)
    return if (today <= now) today else today.minusDays(1)
}

/** The next moment after [now] that the backup is to be made. */
fun nextBackupTime(now: LocalDateTime, time: LocalTime): LocalDateTime = lastBackupTime(now, time).plusDays(1)

/**
 * Whether a backup is missing: none was saved since its time last came, as when the phone
 * was off then, or none was ever saved.
 */
fun backupDue(now: LocalDateTime, time: LocalTime, lastBackup: LocalDateTime?): Boolean =
    lastBackup == null || lastBackup < lastBackupTime(now, time)

/**
 * The name of a backup made at [at], to the minute, such as `weightcaltracker-2026-12-20-0400.zip`;
 * an exported one is named the same way.
 */
fun backupFileName(at: LocalDateTime): String =
    "$BACKUP_FILE_START${at.toLocalDate()}-${twoDigits(at.hour)}${twoDigits(at.minute)}.zip"

private fun twoDigits(value: Int) = value.toString().padStart(2, '0')

private const val BACKUP_FILE_START = "weightcaltracker-"
private val BACKUP_FILE = Regex("""${BACKUP_FILE_START}(\d{4}-\d{2}-\d{2})-(\d{2})(\d{2})\.zip""")

/** The date and time in a backup's file name; null for any other file. */
fun backupFileTime(name: String): LocalDateTime? = BACKUP_FILE.matchEntire(name)?.let { match ->
    runCatching {
        val (date, hour, minute) = match.destructured
        LocalDate.parse(date).atTime(hour.toInt(), minute.toInt())
    }.getOrNull()
}

/**
 * The backups among the files [names] to delete so that only the [keep] newest are left, by
 * the time in their names, whether saved by the daily backup or exported. A file whose name is
 * not a backup's is never among them, nor one named by the day alone, as exports were before.
 */
fun backupsToDelete(names: List<String>, keep: Int): List<String> =
    names.mapNotNull { name -> backupFileTime(name)?.let { name to it } }
        .sortedByDescending { it.second }
        .drop(keep.coerceAtLeast(1))
        .map { it.first }
