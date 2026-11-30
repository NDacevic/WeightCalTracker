package dev.nebojsadacevic.weightcaltracker.data

import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupTest {
    private val day = LocalDate.parse("2026-11-30")

    private fun zip(vararg files: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { out ->
            files.forEach { (name, text) ->
                out.putNextEntry(ZipEntry(name))
                out.write(text.toByteArray())
                out.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    @Test
    fun everythingSurvivesABackup() {
        val data = LogData(
            weighIns = listOf(
                WeighIn(measuredAt = LocalDateTime.parse("2016-09-01T07:57"), grams = 82_700),
                WeighIn(
                    measuredAt = LocalDateTime.parse("2026-11-30T07:10:12"),
                    grams = 95_450,
                    expression = "95+0.45",
                    bodyFatTenths = 245,
                    note = "Salt, \"a lot\"\nand Čaj; late",
                ),
            ),
            calorieEntries = listOf(
                CalorieEntry(date = day, kcal = 570, expression = "450+120", note = "Breakfast"),
                CalorieEntry(date = day, kcal = 850, expression = "850"),
            ),
        )

        assertEquals(data, Backup.read(Backup.write(data)))
    }

    @Test
    fun anEmptyBackupIsValid() {
        assertEquals(LogData(), Backup.read(Backup.write(LogData())))
    }

    @Test
    fun csvKeepsAwkwardValues() {
        val rows = listOf(listOf("a,b", "\"quoted\"", "two\r\nlines", ""), listOf("", "x", "", ""))

        assertEquals(rows, Csv.read(Csv.write(rows)))
        assertThrows(IllegalArgumentException::class.java) { Csv.read("\"open") }
    }

    @Test
    fun rejectsOtherNewerAndDamagedFiles() {
        val format = "format.csv" to "WeightCalTracker backup,1\r\n"
        val weights = "weigh_ins.csv" to
            "measured_at,weight_grams,expression,body_fat_tenths,note\r\n"
        val calories = "calorie_entries.csv" to "date,kcal,expression,note\r\n"
        val badRow = "calorie_entries.csv" to "date,kcal,expression,note\r\nsoon,1,1,\r\n"

        listOf(
            "not a zip".toByteArray(),
            zip("other.txt" to "hello"),
            zip("format.csv" to "WeightCalTracker backup,2\r\n", weights, calories),
            zip(format, weights),
            zip(format, weights, badRow),
        ).forEach { bytes ->
            assertThrows(BackupException::class.java) { Backup.read(bytes) }
        }
        assertEquals(LogData(), Backup.read(zip(format, weights, calories)))
    }
}
