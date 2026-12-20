package dev.nebojsadacevic.weightcaltracker.data

import dev.nebojsadacevic.weightcaltracker.domain.BackupFailure
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailureReason
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.ui.FakeRepository
import dev.nebojsadacevic.weightcaltracker.ui.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException
import java.time.LocalDateTime
import java.time.LocalTime

/** Folders in memory, by name, each a map of file names to their bytes. */
private class FakeFolders : BackupFolders {
    val folders = mutableMapOf("content://backups" to mutableMapOf<String, ByteArray>(), "content://other" to mutableMapOf())
    val kept = mutableSetOf<String>()

    /** While true, files cannot be written, as when the phone is full. */
    var full = false

    override fun keep(folder: String): String {
        if (folder !in folders) throw SecurityException("not picked")
        kept += folder
        return folder.substringAfter("//")
    }

    override fun release(folder: String) {
        kept -= folder
    }

    override fun open(folder: String): BackupFolder {
        val files = folders[folder]?.takeIf { folder in kept } ?: throw FolderGone()
        return object : BackupFolder {
            override fun names() = files.keys.toList()
            override fun write(name: String, bytes: ByteArray) {
                if (full) throw IOException("full")
                files[name] = bytes
            }
            override fun delete(name: String) {
                files.remove(name)
            }
        }
    }
}

private class FakeAlarm : BackupAlarm {
    var at: LocalDateTime? = null

    override fun set(at: LocalDateTime) {
        this.at = at
    }

    override fun cancel() {
        at = null
    }
}

class FolderAutoBackupTest {
    private val logs = FakeRepository()
    private val store = FakeSettingsRepository()
    private val folders = FakeFolders()
    private val alarm = FakeAlarm()
    private var now = LocalDateTime.parse("2026-12-19T15:00")
    private val backup = FolderAutoBackup(logs, store, folders, alarm, { now }, Dispatchers.Unconfined)
    private val backups get() = folders.folders.getValue("content://backups")

    private val weighIn = WeighIn(measuredAt = LocalDateTime.parse("2026-12-19T07:00"), grams = 95_000)

    @Test
    fun pickingAFolderBacksUpAtOnceAndSetsTheAlarm() = runBlocking {
        logs.add(LogData(weighIns = listOf(weighIn)))
        assertNull(backup.useFolder("content://backups"))

        assertEquals(listOf("weightcaltracker-2026-12-19-1500.zip"), backups.keys.toList())
        assertEquals(listOf(95_000), Backup.read(backups.values.single()).weighIns.map { it.grams })
        val settings = store.autoBackup.first()
        assertEquals("backups", settings.folderName)
        assertEquals(now, settings.lastBackup)
        assertEquals(LocalDateTime.parse("2026-12-20T04:00"), alarm.at)
    }

    @Test
    fun theAlarmBacksUpOncePerDayAndKeepsOnlyTheNewest() = runBlocking {
        backup.useFolder("content://backups")
        backup.setKeep(3)
        backups["notes.txt"] = ByteArray(1)
        for (day in 20..24) {
            now = LocalDateTime.parse("2026-12-${day}T04:00:03")
            backup.catchUp()
            // A second wake in the same night saves nothing more.
            backup.catchUp()
        }
        assertEquals(
            setOf("notes.txt", "weightcaltracker-2026-12-22-0400.zip", "weightcaltracker-2026-12-23-0400.zip", "weightcaltracker-2026-12-24-0400.zip"),
            backups.keys,
        )
        assertEquals(LocalDateTime.parse("2026-12-25T04:00"), alarm.at)
    }

    @Test
    fun aBackupExportedByHandToTheFolderCountsAsNewer() = runBlocking {
        backup.useFolder("content://backups")
        backup.setKeep(2)
        now = LocalDateTime.parse("2026-12-20T04:00")
        backup.catchUp()
        // Exported later that morning, with the same kind of name.
        backups["weightcaltracker-2026-12-20-0930.zip"] = ByteArray(1)
        now = LocalDateTime.parse("2026-12-21T04:00")
        backup.catchUp()
        assertEquals(setOf("weightcaltracker-2026-12-20-0930.zip", "weightcaltracker-2026-12-21-0400.zip"), backups.keys)
    }

    @Test
    fun aMissedNightIsMadeUpWhenThePhoneIsOnAgain() = runBlocking {
        backup.useFolder("content://backups")
        // Off from the evening of the 19th until 09:00 on the 21st.
        now = LocalDateTime.parse("2026-12-21T09:00")
        backup.catchUp()
        assertEquals(setOf("weightcaltracker-2026-12-19-1500.zip", "weightcaltracker-2026-12-21-0900.zip"), backups.keys)
        assertEquals(LocalDateTime.parse("2026-12-22T04:00"), alarm.at)
    }

    @Test
    fun aFolderThatIsGoneIsReportedUntilABackupWorks() = runBlocking {
        backup.useFolder("content://backups")
        folders.release("content://backups")
        now = LocalDateTime.parse("2026-12-20T04:00")
        backup.catchUp()
        assertEquals(BackupFailure(now, BackupFailureReason.FOLDER_GONE), store.autoBackup.first().failure)
        // It is tried again, and the alarm stays set.
        assertEquals(LocalDateTime.parse("2026-12-21T04:00"), alarm.at)

        now = LocalDateTime.parse("2026-12-20T10:00")
        assertNull(backup.useFolder("content://other"))
        assertNull(store.autoBackup.first().failure)
        assertEquals(listOf("weightcaltracker-2026-12-20-1000.zip"), folders.folders.getValue("content://other").keys.toList())
    }

    @Test
    fun nothingIsDeletedWhenTheBackupCannotBeSaved() = runBlocking {
        backup.useFolder("content://backups")
        backup.setKeep(1)
        folders.full = true
        now = LocalDateTime.parse("2026-12-20T04:00")
        assertEquals(BackupFailureReason.NOT_SAVED, backup.backUpNow())
        assertEquals(listOf("weightcaltracker-2026-12-19-1500.zip"), backups.keys.toList())
        assertEquals(LocalDateTime.parse("2026-12-19T15:00"), store.autoBackup.first().lastBackup)
    }

    @Test
    fun changingTheTimeMovesTheAlarm() = runBlocking {
        backup.useFolder("content://backups")
        backup.setTime(LocalTime.of(22, 30))
        assertEquals(LocalDateTime.parse("2026-12-19T22:30"), alarm.at)
    }

    @Test
    fun turningOffStopsTheAlarmAndKeepsTheFiles() = runBlocking {
        backup.useFolder("content://backups")
        backup.turnOff()
        assertNull(alarm.at)
        assertEquals(emptySet<String>(), folders.kept)
        assertEquals(1, backups.size)

        now = LocalDateTime.parse("2026-12-21T09:00")
        backup.catchUp()
        assertEquals(1, backups.size)
        assertNull(alarm.at)
    }
}
