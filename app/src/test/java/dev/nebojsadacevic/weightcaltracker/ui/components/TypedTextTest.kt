package dev.nebojsadacevic.weightcaltracker.ui.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

class TypedTextTest {
    private val sent = mutableListOf<String>()

    private fun TypedText.key(text: String) = type(TextFieldValue(text, TextRange(text.length)), sent::add)

    @Test
    fun anOlderTextComingBackLeavesTheCaretAtTheEnd() {
        val typed = TypedText("")
        typed.key("R")
        typed.key("Ri")
        typed.key("Ric")
        typed.key("Rice")
        // The view model is a little behind the keyboard
        typed.receive("Ric")
        typed.receive("Rice")

        assertEquals(TextFieldValue("Rice", TextRange(4)), typed.field)
        assertEquals(listOf("R", "Ri", "Ric", "Rice"), sent)
    }

    @Test
    fun aTextFromElsewhereReplacesWhatWasTyped() {
        val typed = TypedText("Rice")
        typed.key("Rice ")
        typed.receive("Rice ")
        // The × empties it
        typed.receive("")
        assertEquals(TextFieldValue("", TextRange(0)), typed.field)

        typed.key("O")
        // Cut to its longest
        typed.key("Oats!")
        typed.receive("Oats")
        assertEquals(TextFieldValue("Oats", TextRange(4)), typed.field)
    }

    @Test
    fun aRedrawBeforeTheNewTextIsBackKeepsTheCaretWhereItIs() {
        val typed = TypedText("Rice")
        // A letter typed in the middle comes back
        typed.type(TextFieldValue("Rixce", TextRange(3)), sent::add)
        typed.receive("Rixce")
        // A space, then a redraw while the view model still has the text before it
        typed.type(TextFieldValue("Rix ce", TextRange(4)), sent::add)
        typed.receive("Rixce")

        assertEquals(TextFieldValue("Rix ce", TextRange(4)), typed.field)
        typed.receive("Rix ce")
        assertEquals(TextFieldValue("Rix ce", TextRange(4)), typed.field)
    }

    @Test
    fun movingTheCaretSendsNothing() {
        val typed = TypedText("Rice")
        typed.type(TextFieldValue("Rice", TextRange(1)), sent::add)
        typed.receive("Rice")

        assertEquals(TextRange(1), typed.field.selection)
        assertEquals(emptyList<String>(), sent)
    }
}
