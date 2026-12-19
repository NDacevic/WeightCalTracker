package dev.nebojsadacevic.weightcaltracker.data

import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.Food
import dev.nebojsadacevic.weightcaltracker.domain.FoodUnit
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.domain.isValid
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Why a file cannot be restored. The screen puts it into words. */
sealed interface BackupProblem {
    data object TooLarge : BackupProblem

    /** The ZIP file itself cannot be read. The system's reason is not kept, as it is not for the screen. */
    data object Damaged : BackupProblem

    data object NotABackup : BackupProblem

    data object OtherVersion : BackupProblem

    data class MissingFile(val name: String) : BackupProblem

    /** A row that cannot be read, counted from 1 with the header as row 1. */
    data class DamagedRow(val file: String, val row: Int) : BackupProblem
}

/** A file that cannot be restored. */
class BackupException(val problem: BackupProblem) : Exception(problem.toString())

/**
 * The app's own backup: a ZIP file with one CSV file per kind of entry (PLAN.md 7.2).
 *
 * Reading is all or nothing, so that a damaged file never restores only a part. Every row
 * must keep to the limits the app enforces when typing (domain/Validity.kt).
 * Anything added to the format later needs a higher [VERSION].
 */
object Backup {
    /**
     * Version 1 has no goals, versions before 4 have no saved foods, versions before 5 have no
     * guessed calories, and in versions 1 and 2 fields are not protected against spreadsheet
     * formulas ([Csv.protect]); all can still be read.
     */
    private const val VERSION = 5

    /** The first version with saved foods. */
    private const val FOODS_SINCE = 4

    /** The first version whose calorie entries say whether they are a guess. */
    private const val GUESSES_SINCE = 5

    /** The first version whose fields are protected. */
    private const val PROTECTED_SINCE = 3
    private const val FORMAT_FILE = "format.csv"
    private const val WEIGHT_FILE = "weigh_ins.csv"
    private const val CALORIE_FILE = "calorie_entries.csv"
    private const val GOAL_FILE = "goals.csv"
    private const val FOOD_FILE = "foods.csv"
    private const val APP = "WeightCalTracker backup"
    private val WEIGHT_COLUMNS =
        listOf("measured_at", "weight_grams", "expression", "body_fat_tenths", "note")
    private val CALORIE_COLUMNS = listOf("date", "kcal", "expression", "note", "guess")

    /** The calorie columns before [GUESSES_SINCE]. */
    private val OLD_CALORIE_COLUMNS = CALORIE_COLUMNS.dropLast(1)
    private val GOAL_COLUMNS = listOf(
        "type", "start_date", "end_date", "target_grams", "weekly_rate_grams", "range_grams",
    )
    private val FOOD_COLUMNS = listOf("name", "category", "unit", "kcal", "item_name", "last_used")

    /** Far more than a lifetime of entries needs; also guards against picking the wrong file. */
    internal const val MAX_FILE_BYTES = 20_000_000

    fun write(data: LogData): ByteArray {
        val weighIns = data.weighIns.sortedWith(compareBy({ it.measuredAt }, { it.id })).map {
            listOf(
                it.measuredAt.toString(),
                it.grams.toString(),
                it.expression.orEmpty(),
                it.bodyFatTenths?.toString().orEmpty(),
                it.note.orEmpty(),
            )
        }
        // The order of the rows keeps the order of a day's entries.
        val calories = data.calorieEntries.sortedWith(compareBy({ it.date }, { it.id })).map {
            listOf(it.date.toString(), it.kcal.toString(), it.expression, it.note.orEmpty(), it.guess.toString())
        }
        val goals = data.goals.sortedWith(compareBy({ it.startDate }, { it.id })).map {
            listOf(
                it.type.name,
                it.startDate.toString(),
                it.endDate?.toString().orEmpty(),
                it.targetGrams.toString(),
                it.weeklyRateGrams.toString(),
                it.rangeGrams.toString(),
            )
        }
        val foods = data.foods.sortedBy { it.id }.map {
            listOf(
                it.name,
                it.category.orEmpty(),
                it.unit.name,
                it.kcal.toString(),
                it.itemName.orEmpty(),
                it.lastUsed?.toString().orEmpty(),
            )
        }
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            fun add(name: String, rows: List<List<String>>) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(Csv.write(rows.map { row -> row.map(Csv::protect) }).toByteArray())
                zip.closeEntry()
            }
            add(FORMAT_FILE, listOf(listOf(APP, VERSION.toString())))
            add(WEIGHT_FILE, listOf(WEIGHT_COLUMNS) + weighIns)
            add(CALORIE_FILE, listOf(CALORIE_COLUMNS) + calories)
            add(GOAL_FILE, listOf(GOAL_COLUMNS) + goals)
            add(FOOD_FILE, listOf(FOOD_COLUMNS) + foods)
        }
        return bytes.toByteArray()
    }

    /** @throws BackupException if this is not a complete backup that this version understands. */
    fun read(bytes: ByteArray): LogData {
        val files = unzip(bytes)
        val version = checkFormat(files[FORMAT_FILE])
        val protected = version >= PROTECTED_SINCE
        val weighIns = rows(files, WEIGHT_FILE, WEIGHT_COLUMNS, protected) { row ->
            WeighIn(
                measuredAt = LocalDateTime.parse(row[0]),
                grams = row[1].toInt(),
                expression = row[2].ifEmpty { null },
                bodyFatTenths = row[3].ifEmpty { null }?.toInt(),
                note = row[4].ifEmpty { null },
            ).also { require(it.isValid()) }
        }
        val guesses = version >= GUESSES_SINCE
        val calories = rows(files, CALORIE_FILE, if (guesses) CALORIE_COLUMNS else OLD_CALORIE_COLUMNS, protected) { row ->
            CalorieEntry(
                date = LocalDate.parse(row[0]),
                kcal = row[1].toInt(),
                expression = row[2],
                note = row[3].ifEmpty { null },
                guess = guesses && row[4].toBooleanStrict(),
            ).also { require(it.isValid()) }
        }
        // Backups from before goals existed (version 1) have none.
        val goals = if (version < 2) {
            emptyList()
        } else {
            rows(files, GOAL_FILE, GOAL_COLUMNS, protected) { row ->
                Goal(
                    type = GoalType.valueOf(row[0]),
                    startDate = LocalDate.parse(row[1]),
                    endDate = row[2].ifEmpty { null }?.let(LocalDate::parse),
                    targetGrams = row[3].toInt(),
                    weeklyRateGrams = row[4].toInt(),
                    rangeGrams = row[5].toInt(),
                ).also { require(it.isValid()) }
            }
        }
        val foods = if (version < FOODS_SINCE) {
            emptyList()
        } else {
            rows(files, FOOD_FILE, FOOD_COLUMNS, protected) { row ->
                Food(
                    name = row[0],
                    category = row[1].ifEmpty { null },
                    unit = FoodUnit.valueOf(row[2]),
                    kcal = row[3].toInt(),
                    itemName = row[4].ifEmpty { null },
                    lastUsed = row[5].ifEmpty { null }?.let(LocalDateTime::parse),
                ).also { require(it.isValid()) }
            }.also { foods ->
                // Names are unique in the app, so a file with the same name twice is not one it wrote.
                val seen = mutableSetOf<String>()
                val repeated = foods.indexOfFirst { !seen.add(it.name.trim().lowercase()) }
                if (repeated >= 0) throw BackupException(BackupProblem.DamagedRow(FOOD_FILE, repeated + 2))
            }
        }
        return LogData(weighIns, calories, goals, foods)
    }

    private fun unzip(bytes: ByteArray): Map<String, String> = try {
        val files = mutableMapOf<String, String>()
        var total = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val content = zip.readNBytes(MAX_FILE_BYTES - total + 1)
                total += content.size
                if (total > MAX_FILE_BYTES) throw BackupException(BackupProblem.TooLarge)
                files[entry.name] = content.decodeToString()
            }
        }
        files
    } catch (_: java.io.IOException) {
        throw BackupException(BackupProblem.Damaged)
    }

    private fun checkFormat(text: String?): Int {
        val row = text?.let { runCatching { Csv.read(it) }.getOrNull() }?.firstOrNull()
        if (row == null || row.firstOrNull() != APP) {
            throw BackupException(BackupProblem.NotABackup)
        }
        val version = row.getOrNull(1)?.toIntOrNull()
        if (version == null || version !in 1..VERSION) {
            throw BackupException(BackupProblem.OtherVersion)
        }
        return version
    }

    private fun <T> rows(
        files: Map<String, String>,
        name: String,
        columns: List<String>,
        protected: Boolean,
        convert: (List<String>) -> T,
    ): List<T> {
        val text = files[name] ?: throw BackupException(BackupProblem.MissingFile(name))
        // The row being read, counted from 1 with the header as row 1, for the message below.
        var row = 1
        return try {
            val rows = Csv.read(text)
            require(rows.firstOrNull() == columns)
            rows.drop(1).mapIndexed { index, values ->
                row = index + 2
                require(values.size == columns.size)
                convert(if (protected) values.map(Csv::unprotect) else values)
            }
        } catch (e: RuntimeException) {
            // Unreadable numbers, dates and rows, and values the app does not allow, all end up here.
            throw BackupException(BackupProblem.DamagedRow(name, row))
        }
    }
}
