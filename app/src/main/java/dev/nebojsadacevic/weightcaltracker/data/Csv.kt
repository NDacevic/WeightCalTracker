package dev.nebojsadacevic.weightcaltracker.data

/** Comma-separated values as in RFC 4180: quoted fields may hold commas, quotes and line breaks. */
object Csv {
    /** What a spreadsheet reads as the start of a formula (OWASP: CSV injection). */
    private const val FORMULA_START = "=+-@\t\r"

    /**
     * [field] made safe to open in a spreadsheet: one that could start a formula gets a
     * leading apostrophe, so that it is shown as text and never run. A field that already
     * starts with an apostrophe gets one too, so that [unprotect] always gives it back.
     */
    fun protect(field: String): String {
        val first = field.firstOrNull() ?: return field
        return if (first in FORMULA_START || first == '\'') "'$field" else field
    }

    /** The field as it was before [protect]. */
    fun unprotect(field: String): String = field.removePrefix("'")

    fun write(rows: List<List<String>>): String = buildString {
        for (row in rows) {
            row.joinTo(this, ",") { field ->
                if (field.any { it in ",\"\r\n" }) "\"${field.replace("\"", "\"\"")}\"" else field
            }
            append("\r\n")
        }
    }

    /** @throws IllegalArgumentException if a quoted field is never closed. */
    fun read(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0

        fun endField() {
            row.add(field.toString())
            field.clear()
        }

        fun endRow() {
            endField()
            // A blank line is not a row.
            if (row.size > 1 || row[0].isNotEmpty()) rows.add(row)
            row = mutableListOf()
        }

        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> {
                    field.append('"')
                    i++
                }
                c == '"' && (quoted || field.isEmpty()) -> quoted = !quoted
                quoted -> field.append(c)
                c == ',' -> endField()
                c == '\n' -> endRow()
                c == '\r' && text.getOrNull(i + 1) == '\n' -> {}
                else -> field.append(c)
            }
            i++
        }
        require(!quoted) { "A quoted value is not closed" }
        if (field.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }
}
