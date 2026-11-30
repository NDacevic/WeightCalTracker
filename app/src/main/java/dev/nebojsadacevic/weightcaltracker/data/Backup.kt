package dev.nebojsadacevic.weightcaltracker.data

import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** A file that cannot be restored, with a message for the user. */
class BackupException(message: String) : Exception(message)

/**
 * The app's own backup: a ZIP file with one CSV file per kind of entry (PLAN.md 7.2).
 *
 * Reading is all or nothing, so that a damaged file never restores only a part.
 * Anything added to the format later needs a higher [VERSION].
 */
object Backup {
    private const val VERSION = 1
    private const val FORMAT_FILE = "format.csv"
    private const val WEIGHT_FILE = "weigh_ins.csv"
    private const val CALORIE_FILE = "calorie_entries.csv"
    private const val APP = "WeightCalTracker backup"
    private val WEIGHT_COLUMNS =
        listOf("measured_at", "weight_grams", "expression", "body_fat_tenths", "note")
    private val CALORIE_COLUMNS = listOf("date", "kcal", "expression", "note")

    /** Far more than a lifetime of entries needs. */
    private const val MAX_FILE_BYTES = 20_000_000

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
            listOf(it.date.toString(), it.kcal.toString(), it.expression, it.note.orEmpty())
        }
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            fun add(name: String, rows: List<List<String>>) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(Csv.write(rows).toByteArray())
                zip.closeEntry()
            }
            add(FORMAT_FILE, listOf(listOf(APP, VERSION.toString())))
            add(WEIGHT_FILE, listOf(WEIGHT_COLUMNS) + weighIns)
            add(CALORIE_FILE, listOf(CALORIE_COLUMNS) + calories)
        }
        return bytes.toByteArray()
    }

    /** @throws BackupException if this is not a complete backup that this version understands. */
    fun read(bytes: ByteArray): LogData {
        val files = unzip(bytes)
        checkFormat(files[FORMAT_FILE])
        val weighIns = rows(files, WEIGHT_FILE, WEIGHT_COLUMNS) { row ->
            WeighIn(
                measuredAt = LocalDateTime.parse(row[0]),
                grams = row[1].toInt(),
                expression = row[2].ifEmpty { null },
                bodyFatTenths = row[3].ifEmpty { null }?.toInt(),
                note = row[4].ifEmpty { null },
            )
        }
        val calories = rows(files, CALORIE_FILE, CALORIE_COLUMNS) { row ->
            CalorieEntry(
                date = LocalDate.parse(row[0]),
                kcal = row[1].toInt(),
                expression = row[2],
                note = row[3].ifEmpty { null },
            )
        }
        return LogData(weighIns, calories)
    }

    private fun unzip(bytes: ByteArray): Map<String, String> = try {
        val files = mutableMapOf<String, String>()
        var total = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val content = zip.readNBytes(MAX_FILE_BYTES - total + 1)
                total += content.size
                if (total > MAX_FILE_BYTES) throw BackupException("The file is too large.")
                files[entry.name] = content.decodeToString()
            }
        }
        files
    } catch (e: java.io.IOException) {
        throw BackupException("The file is damaged: ${e.message}")
    }

    private fun checkFormat(text: String?) {
        val row = text?.let { runCatching { Csv.read(it) }.getOrNull() }?.firstOrNull()
        if (row == null || row.firstOrNull() != APP) {
            throw BackupException("This is not a WeightCalTracker backup.")
        }
        val version = row.getOrNull(1)?.toIntOrNull()
        if (version != VERSION) {
            throw BackupException("This backup was made by a different version of the app.")
        }
    }

    private fun <T> rows(
        files: Map<String, String>,
        name: String,
        columns: List<String>,
        convert: (List<String>) -> T,
    ): List<T> {
        val text = files[name] ?: throw BackupException("The backup is missing $name.")
        var number = 1
        return try {
            val rows = Csv.read(text)
            require(rows.firstOrNull() == columns)
            rows.drop(1).map { row ->
                number++
                require(row.size == columns.size)
                convert(row)
            }
        } catch (e: RuntimeException) {
            // Unreadable numbers, dates and rows all end up here.
            throw BackupException("The backup is damaged: $name, row $number.")
        }
    }
}
