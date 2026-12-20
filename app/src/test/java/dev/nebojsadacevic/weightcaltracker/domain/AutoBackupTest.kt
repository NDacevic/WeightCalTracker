package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class AutoBackupTest {
    private val four = LocalTime.of(4, 0)
    private fun at(text: String) = LocalDateTime.parse(text)

    @Test
    fun theNextBackupIsTodayUntilItsTimeThenTomorrow() {
        assertEquals(at("2026-12-19T04:00"), nextBackupTime(at("2026-12-19T03:59"), four))
        assertEquals(at("2026-12-20T04:00"), nextBackupTime(at("2026-12-19T04:00"), four))
        assertEquals(at("2026-12-20T04:00"), nextBackupTime(at("2026-12-19T22:00"), four))
    }

    @Test
    fun aBackupIsDueWhenItsTimePassedWithoutOne() {
        // Made at 04:00 today: nothing is due until tomorrow's.
        assertFalse(backupDue(at("2026-12-19T09:00"), four, at("2026-12-19T04:00:05")))
        // The phone was off at 04:00, and yesterday's is the last.
        assertTrue(backupDue(at("2026-12-19T09:00"), four, at("2026-12-18T04:01")))
        // Before 04:00, yesterday's covers the night.
        assertFalse(backupDue(at("2026-12-19T03:00"), four, at("2026-12-18T04:01")))
        assertTrue(backupDue(at("2026-12-19T03:00"), four, null))
    }

    @Test
    fun movingTheTimeLaterDoesNotAskForASecondBackupToday() {
        // Backed up at 04:00, then the time is set to 22:00 at 20:00.
        assertFalse(backupDue(at("2026-12-19T20:00"), LocalTime.of(22, 0), at("2026-12-19T04:00")))
        assertTrue(backupDue(at("2026-12-19T22:00"), LocalTime.of(22, 0), at("2026-12-19T04:00")))
    }

    @Test
    fun backupFilesAreNamedByDateAndTime() {
        assertEquals("weightcaltracker-2026-12-20-0405.zip", backupFileName(at("2026-12-20T04:05:59")))
        assertEquals("weightcaltracker-2026-12-20-2130.zip", backupFileName(at("2026-12-20T21:30")))
        assertEquals(at("2026-12-20T04:05"), backupFileTime("weightcaltracker-2026-12-20-0405.zip"))
        listOf(
            "weightcaltracker-2026-12-20.zip",
            "weightcaltracker-2026-12-20-0405 (1).zip",
            "weightcaltracker-2026-12-20-2560.zip",
            "weightcaltracker-2026-13-01-0400.zip",
            "notes.zip",
        ).forEach { assertNull(it, backupFileTime(it)) }
    }

    @Test
    fun theOldestBackupsGoFirstByTimeAndNoOtherFileIsDeleted() {
        val names = listOf(
            "weightcaltracker-2026-12-19-0400.zip",
            // Exported by hand later the same day: newer than the one made at 04:00.
            "weightcaltracker-2026-12-19-1830.zip",
            "weightcaltracker-2026-12-20-0400.zip",
            "my notes.txt",
            "weightcaltracker-2026-12-18-0400.zip",
            "weightcaltracker-2026-12-17.zip",
            "weightcaltracker-2026-12-20-0400 (1).zip",
        )
        assertEquals(
            listOf("weightcaltracker-2026-12-19-0400.zip", "weightcaltracker-2026-12-18-0400.zip"),
            backupsToDelete(names, keep = 2),
        )
        assertEquals(emptyList<String>(), backupsToDelete(names, keep = 4))
        // At least the newest is always kept.
        assertEquals(3, backupsToDelete(names, keep = 0).size)
    }
}
