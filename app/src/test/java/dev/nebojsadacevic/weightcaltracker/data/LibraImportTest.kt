package dev.nebojsadacevic.weightcaltracker.data

import dev.nebojsadacevic.weightcaltracker.domain.MAX_NOTE_LENGTH
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.time.ZoneId

class LibraImportTest {
    private val zone = ZoneId.of("Europe/Stockholm")

    private fun file(vararg rows: String, version: String = "6", units: String = "kg") =
        listOf(
            "#Version: $version",
            "#Units: $units",
            "",
            "#date;weight;weight trend;body fat;body fat trend;muscle mass;muscle mass trend;log",
            *rows,
        ).joinToString("\r\n")

    @Test
    fun readsWeightBodyFatAndNote() {
        val result = LibraImport.parse(
            "\uFEFF" + file(
                "2016-09-01T05:57:00.000Z;82.7;82.7;;;;;",
                "2026-01-15T06:30:12.123456Z;95.4;95.0;24.5;24.0;;;Čaj; i kafa",
            ),
            zone,
        )

        assertTrue(result.warnings.isEmpty())
        assertTrue(result.rejected.isEmpty())
        val (first, second) = result.weighIns
        // Summer time is two hours ahead of UTC, winter time one.
        assertEquals("2016-09-01T07:57", first.measuredAt.toString())
        assertEquals(82_700, first.grams)
        assertNull(first.bodyFatTenths)
        assertNull(first.note)
        assertEquals("2026-01-15T07:30:12", second.measuredAt.toString())
        assertEquals(245, second.bodyFatTenths)
        assertEquals("Čaj; i kafa", second.note)
    }

    @Test
    fun theTimeZoneDecidesTheDayAcrossNewYear() {
        val result = LibraImport.parse(file("2025-12-31T23:30:00.000Z;90.0;;;;;;"), zone)

        assertEquals("2026-01-01T00:30", result.weighIns.single().measuredAt.toString())
    }

    @Test
    fun listsRowsThatCannotBeRead() {
        val result = LibraImport.parse(
            file(
                "yesterday;82.7;;;;;;",
                "2026-01-01T07:00:00.000Z;;;;;;;",
                "2026-01-02T07:00:00.000Z;900;;;;;;",
                "2026-01-03T07:00:00.000Z;82.5;;n/a;;;;",
            ),
            zone,
        )

        assertEquals(listOf(5, 6, 7), result.rejected.map { it.line })
        assertEquals(82_500, result.weighIns.single().grams)
        assertEquals(1, result.warnings.size)
    }

    @Test
    fun warnsAboutAnotherVersionOrUnit() {
        val result = LibraImport.parse(file(version = "7", units = "lb"), zone)

        assertEquals(2, result.warnings.size)
    }

    @Test
    fun otherFilesHaveNoWeighIns() {
        assertTrue(LibraImport.parse("name,age\nsomeone,3", zone).weighIns.isEmpty())
    }

    /** Only runs where the personal export exists; it is not committed. */
    @Test
    fun readsEveryRowOfTheRealExport() {
        val export = File("../samples/Libra.csv")
        assumeTrue(export.exists())
        val text = export.readText()

        val result = LibraImport.parse(text, zone)

        val rows = text.removePrefix("\uFEFF").lines()
            .count { it.isNotBlank() && !it.startsWith("#") }
        assertEquals(emptyList<RejectedRow>(), result.rejected)
        assertEquals(emptyList<LibraWarning>(), result.warnings)
        assertEquals(rows, result.weighIns.size)
    }

    @Test
    fun weightsOutsideTheWeightFieldsLimitsAreRefused() {
        val result = LibraImport.parse(
            file(
                "2026-01-01T07:00:00.000Z;0.9;;;;;;",
                "2026-01-02T07:00:00.000Z;1;;;;;;",
                "2026-01-03T07:00:00.000Z;500;;;;;;",
                "2026-01-04T07:00:00.000Z;500.1;;;;;;",
            ),
            zone,
        )

        assertEquals(listOf(1_000, 500_000), result.weighIns.map { it.grams })
        assertEquals(listOf(5, 8), result.rejected.map { it.line })
    }

    @Test
    fun aLongNoteKeepsItsBeginning() {
        val result = LibraImport.parse(file("2026-01-15T06:30:00.000Z;95.4;;;;;;" + "x".repeat(MAX_NOTE_LENGTH + 10)), zone)

        assertEquals(MAX_NOTE_LENGTH, result.weighIns.single().note?.length)
    }
}
