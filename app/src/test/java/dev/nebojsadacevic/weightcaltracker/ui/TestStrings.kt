package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.R
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The app's English texts, read from strings.xml itself, so that unit tests can check the
 * words the screens show. (Unit tests run without the Android resource system.)
 */
object TestStrings : StringSource {
    private val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(listOf("src/main/res/values/strings.xml", "app/src/main/res/values/strings.xml").map(::File).first { it.exists() })

    private fun elements(tag: String): List<Element> =
        document.getElementsByTagName(tag).let { nodes -> List(nodes.length) { nodes.item(it) as Element } }

    private val strings: Map<String, String> =
        elements("string").associate { it.getAttribute("name") to unescape(it.textContent) }

    private val plurals: Map<String, Map<String, String>> = elements("plurals").associate { plural ->
        val items = plural.getElementsByTagName("item")
        plural.getAttribute("name") to List(items.length) { items.item(it) as Element }
            .associate { it.getAttribute("quantity") to unescape(it.textContent) }
    }

    /** The resource's name, found from its id in the generated R class. */
    private fun name(id: Int, type: Class<*>): String = type.fields.first { it.getInt(null) == id }.name

    override fun string(id: Int): String = strings.getValue(name(id, R.string::class.java))

    /** English has only "one" and "other". */
    override fun plural(id: Int, count: Int): String =
        plurals.getValue(name(id, R.plurals::class.java)).getValue(if (count == 1) "one" else "other")

    private fun unescape(text: String) = text.replace("\\'", "'").replace("\\\"", "\"").replace("\\n", "\n")
}

/** The text in English, as the app shows it. */
fun UiText.en(): String = resolve(TestStrings)
