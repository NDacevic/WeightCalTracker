package dev.nebojsadacevic.weightcaltracker.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * The text of a field whose value comes back from a view model a moment after each change.
 *
 * Typing goes into the field at once, with the caret where the keyboard put it. A value that
 * comes back is taken only when it is something other than what was typed, such as a cleared
 * search or a name cut to its longest; an older text still on its way back is passed over.
 * Taking that older text would move the caret back, and the newer text arriving after it
 * would leave the caret one letter to the left.
 */
@Stable
class TypedText(initial: String) {
    var field by mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
        private set

    /** Texts sent but not yet come back. */
    private val sent = ArrayDeque<String>()

    /** What the keyboard did: kept, and the text sent on with [send] when it changed. */
    fun type(new: TextFieldValue, send: (String) -> Unit) {
        val changed = new.text != field.text
        field = new
        if (changed) {
            sent.addLast(new.text)
            if (sent.size > MAX_SENT) sent.removeFirst()
            send(new.text)
        }
    }

    /** The value as the view model has it now. */
    fun receive(value: String) {
        when {
            value == field.text -> sent.clear()
            value in sent -> Unit
            else -> {
                sent.clear()
                field = TextFieldValue(value, TextRange(value.length))
            }
        }
    }

    private companion object {
        const val MAX_SENT = 64
    }
}

/** A [TypedText] that takes [value] each time the field is drawn. */
@Composable
fun rememberTypedText(value: String): TypedText {
    val typed = remember { TypedText(value) }
    typed.receive(value)
    return typed
}
