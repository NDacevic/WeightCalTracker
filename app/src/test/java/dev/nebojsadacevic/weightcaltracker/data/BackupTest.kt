package dev.nebojsadacevic.weightcaltracker.data

import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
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
    fun goalsSurviveABackup() {
        val data = LogData(
            goals = listOf(
                Goal(type = GoalType.LOSE, startDate = day, endDate = day.plusDays(20), targetGrams = 80_000, weeklyRateGrams = 500),
                Goal(type = GoalType.MAINTAIN, startDate = day.plusDays(20), targetGrams = 85_000, rangeGrams = 1_500),
            ),
        )
        assertEquals(data, Backup.read(Backup.write(data)))
    }

    @Test
    fun aBackupFromBeforeGoalsStillReads() {
        val format = "format.csv" to "WeightCalTracker backup,1\r\n"
        val weights = "weigh_ins.csv" to "measured_at,weight_grams,expression,body_fat_tenths,note\r\n2026-11-30T07:00,95000,,,\r\n"
        val calories = "calorie_entries.csv" to "date,kcal,expression,note\r\n"
        val read = Backup.read(zip(format, weights, calories))
        assertEquals(listOf(95_000), read.weighIns.map { it.grams })
        assertEquals(emptyList<Goal>(), read.goals)
    }

    @Test
    fun aVersionTwoBackupNeedsItsGoalsFile() {
        val format = "format.csv" to "WeightCalTracker backup,2\r\n"
        val weights = "weigh_ins.csv" to "measured_at,weight_grams,expression,body_fat_tenths,note\r\n"
        val calories = "calorie_entries.csv" to "date,kcal,expression,note\r\n"
        assertThrows(BackupException::class.java) { Backup.read(zip(format, weights, calories)) }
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
            zip("format.csv" to "WeightCalTracker backup,3\r\n", weights, calories),
            zip(format, weights),
            zip(format, weights, badRow),
        ).forEach { bytes ->
            assertThrows(BackupException::class.java) { Backup.read(bytes) }
        }
        assertEquals(LogData(), Backup.read(zip(format, weights, calories)))
    }

    @Test
    fun valuesTheAppDoesNotAllowRestoreNothing() {
        val format = "format.csv" to "WeightCalTracker backup,2\r\n"
        val weightHeader = "measured_at,weight_grams,expression,body_fat_tenths,note\r\n"
        val calories = "calorie_entries.csv" to "date,kcal,expression,note\r\n"
        val goals = "goals.csv" to "type,start_date,end_date,target_grams,weekly_rate_grams,range_grams\r\n"
        fun weights(vararg rows: String) = "weigh_ins.csv" to weightHeader + rows.joinToString("") { "$it\r\n" }

        val fine = "2026-12-10T07:00,90000,,,"
        assertEquals(1, Backup.read(zip(format, weights(fine), calories, goals)).weighIns.size)

        listOf("2026-12-11T07:00,-1,,,", "2026-12-11T07:00,2147483647,,,", "2026-12-11T07:00,90000,,9999,").forEach { bad ->
            val problem = assertThrows(BackupException::class.java) {
                Backup.read(zip(format, weights(fine, bad), calories, goals))
            }.problem
            assertEquals(BackupProblem.DamagedRow("weigh_ins.csv", 3), problem)
        }
        listOf(
            calories.first to calories.second + "2026-12-10,-5,-5,\r\n",
            goals.first to goals.second + "LOSE,2026-12-01,,85000,-500,1000\r\n",
        ).forEach { bad ->
            val files = listOf(format, weights(fine), calories, goals).associate { it } + bad
            assertThrows(BackupException::class.java) {
                Backup.read(zip(*files.toList().toTypedArray()))
            }
        }
    }
}
