package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.R
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The app's English texts, read from strings.xml itself and processed as Android does, so
 * that unit tests can check the words the screens show. (Unit tests run without the Android
 * resource system.)
 */
object TestStrings : StringSource {
    private val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(listOf("src/main/res/values/strings.xml", "app/src/main/res/values/strings.xml").map(::File).first { it.exists() })

    private fun elements(tag: String): List<Element> =
        document.getElementsByTagName(tag).let { nodes -> List(nodes.length) { nodes.item(it) as Element } }

    private val strings: Map<String, String> =
        elements("string").associate { it.getAttribute("name") to asAndroidReadsIt(it.textContent) }

    private val plurals: Map<String, Map<String, String>> = elements("plurals").associate { plural ->
        val items = plural.getElementsByTagName("item")
        plural.getAttribute("name") to List(items.length) { items.item(it) as Element }
            .associate { it.getAttribute("quantity") to asAndroidReadsIt(it.textContent) }
    }

    /** The resource's name, found from its id in the generated R class. */
    private fun name(id: Int, type: Class<*>): String = type.fields.first { it.getInt(null) == id }.name

    override fun string(id: Int): String = strings.getValue(name(id, R.string::class.java))

    /** English has only "one" and "other". */
    override fun plural(id: Int, count: Int): String =
        plurals.getValue(name(id, R.plurals::class.java)).getValue(if (count == 1) "one" else "other")

    /**
     * The text of a resource as Android reads it: outside double quotes, any run of
     * whitespace becomes one space and is dropped at the ends; the quotes themselves are
     * removed; and a backslash escapes the next character, with \n a new line.
     */
    internal fun asAndroidReadsIt(raw: String): String {
        val text = StringBuilder()
        var quoted = false
        var space = false
        fun add(c: Char) {
            if (space && text.isNotEmpty()) text.append(' ')
            space = false
            text.append(c)
        }
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            when {
                c == '\\' && i + 1 < raw.length -> {
                    i++
                    add(if (raw[i] == 'n') '\n' else raw[i])
                }
                c == '"' -> quoted = !quoted
                quoted -> add(c)
                c.isWhitespace() -> space = true
                else -> add(c)
            }
            i++
        }
        return text.toString()
    }
}

/** The text in English, as the app shows it. */
fun UiText.en(): String = resolve(TestStrings)
