package dev.nebojsadacevic.weightcaltracker.data

import dev.nebojsadacevic.weightcaltracker.domain.FieldValue
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/** A row of the file that could not be imported. */
data class RejectedRow(val line: Int, val reason: String)

data class LibraFile(
    val weighIns: List<WeighIn>,
    val rejected: List<RejectedRow>,
    val warnings: List<String>,
)

/**
 * Reads a weight history exported by the Libra app (PLAN.md 7.1).
 * Libra's trend values and muscle mass are left out.
 */
object LibraImport {
    private const val VERSION = "6"
    private const val UNITS = "kg"
    private const val COLUMNS = 8
    private const val WEIGHT = 1
    private const val BODY_FAT = 3
    private const val NOTE = 7

    /** @param zone the times in the file are UTC, and are converted to this zone. */
    fun parse(text: String, zone: ZoneId): LibraFile {
        val weighIns = mutableListOf<WeighIn>()
        val rejected = mutableListOf<RejectedRow>()
        val headers = mutableMapOf<String, String>()
        var bodyFatIgnored = 0

        text.removePrefix("\uFEFF").lineSequence().forEachIndexed { index, line ->
            if (line.isBlank()) return@forEachIndexed
            if (line.startsWith("#")) {
                val parts = line.drop(1).split(':', limit = 2)
                if (parts.size == 2) headers[parts[0].trim()] = parts[1].trim()
                return@forEachIndexed
            }
            fun reject(reason: String) {
                rejected += RejectedRow(index + 1, reason)
            }
            // The note comes last and may itself contain the separator.
            val fields = line.split(';', limit = COLUMNS)
            val time = parseTime(fields[0], zone) ?: return@forEachIndexed reject("Unreadable date")
            val grams = parseWeight(fields.getOrElse(WEIGHT) { "" })
                ?: return@forEachIndexed reject("Unreadable weight")
            val bodyFatText = fields.getOrElse(BODY_FAT) { "" }.trim()
            val bodyFat = NumberField.BODY_FAT.parse(bodyFatText) as? FieldValue.Valid
            if (bodyFatText.isNotEmpty() && bodyFat == null) bodyFatIgnored++
            weighIns += WeighIn(
                measuredAt = time,
                grams = grams,
                bodyFatTenths = bodyFat?.steps,
                note = fields.getOrElse(NOTE) { "" }.trim().takeIf { it.isNotEmpty() },
            )
        }

        val warnings = buildList {
            if (headers["Version"] != VERSION) {
                add("Expected Libra format version $VERSION, found ${headers["Version"] ?: "none"}.")
            }
            if (headers["Units"] != UNITS) {
                add(
                    "Expected weights in $UNITS, found ${headers["Units"] ?: "no unit"}. " +
                        "The numbers are read as $UNITS."
                )
            }
            if (bodyFatIgnored > 0) {
                add("Body fat left out on $bodyFatIgnored rows where it could not be read.")
            }
        }
        return LibraFile(weighIns, rejected, warnings)
    }

    private fun parseTime(text: String, zone: ZoneId): LocalDateTime? = try {
        LocalDateTime.ofInstant(Instant.parse(text.trim()), zone).truncatedTo(ChronoUnit.SECONDS)
    } catch (_: DateTimeParseException) {
        null
    }

    /** Kilograms to grams, keeping any further decimals the file has. */
    private fun parseWeight(text: String): Int? {
        val kg = text.trim().toBigDecimalOrNull() ?: return null
        if (kg < 1.toBigDecimal() || kg > 500.toBigDecimal()) return null
        return kg.movePointRight(3).toInt()
    }
}
