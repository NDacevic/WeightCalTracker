package dev.nebojsadacevic.weightcaltracker.ui.keypad

import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

private val KEY_HEIGHT = 40.dp
private val GAP = 6.dp
private val SIMPLE_KEY_HEIGHT = 44.dp
private val SIMPLE_GAP = 8.dp
private val KeyShape = RoundedCornerShape(12.dp)

/** The digits and operators on the keys. */
private val KeyText = OceanType.LabelMedium.copy(
    fontFamily = Headline, fontWeight = FontWeight.SemiBold, fontSize = 20.sp,
    lineHeight = 23.sp, letterSpacing = (-0.01).em,
)

/** The kinds of key, each with its own colours. */
private enum class KeyKind(val container: Color, val content: Color) {
    DIGIT(Ocean.Elevated, Ocean.Ice),
    OPERATOR(Ocean.Abyss, Ocean.Sky),
    ACTION(Ocean.CyanSoft, Ocean.Sky),
}

/**
 * Five rows of keys: ( ) ⌫ ÷, then the digits with × − +, then , 0 and =. Holding ⌫ clears
 * the field; = turns a calculation into its result.
 */
@Composable
fun Keypad(
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onEquals: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(GAP)) {
        KeyRow(GAP) {
            CharKey('(', onKey, KeyKind.OPERATOR)
            CharKey(')', onKey, KeyKind.OPERATOR)
            BackspaceKey(onBackspace, onClear)
            CharKey('÷', onKey, KeyKind.OPERATOR)
        }
        for ((digits, operator) in listOf("789" to '×', "456" to '−', "123" to '+')) {
            KeyRow(GAP) {
                digits.forEach { CharKey(it, onKey, KeyKind.DIGIT) }
                CharKey(operator, onKey, KeyKind.OPERATOR)
            }
        }
        KeyRow(GAP) {
            CharKey(Formats.DECIMAL_SEPARATOR, onKey, KeyKind.DIGIT)
            CharKey('0', onKey, KeyKind.DIGIT, width = 2f)
            Key(tag = "key =", onClick = onEquals, kind = KeyKind.ACTION, label = "=")
        }
    }
}

/**
 * Four rows of bigger keys without operators, for plain numbers such as a count of weeks:
 * the digits, then , 0 and ⌫. Holding ⌫ clears the field.
 */
@Composable
fun SimpleKeypad(
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(SIMPLE_GAP)) {
        for (digits in listOf("789", "456", "123")) {
            KeyRow(SIMPLE_GAP) { digits.forEach { CharKey(it, onKey, KeyKind.DIGIT, height = SIMPLE_KEY_HEIGHT) } }
        }
        KeyRow(SIMPLE_GAP) {
            CharKey(Formats.DECIMAL_SEPARATOR, onKey, KeyKind.DIGIT, height = SIMPLE_KEY_HEIGHT)
            CharKey('0', onKey, KeyKind.DIGIT, height = SIMPLE_KEY_HEIGHT)
            BackspaceKey(onBackspace, onClear, SIMPLE_KEY_HEIGHT)
        }
    }
}

@Composable
private fun RowScope.BackspaceKey(onBackspace: () -> Unit, onClear: () -> Unit, height: Dp = KEY_HEIGHT) {
    Key(
        tag = "key ⌫",
        onClick = onBackspace,
        kind = KeyKind.ACTION,
        onLongClick = onClear,
        description = stringResource(R.string.delete_hold_to_clear),
        icon = R.drawable.ic_backspace,
        height = height,
    )
}

@Composable
private fun KeyRow(gap: Dp, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

@Composable
private fun RowScope.CharKey(key: Char, onKey: (Char) -> Unit, kind: KeyKind, width: Float = 1f, height: Dp = KEY_HEIGHT) {
    Key(tag = "key $key", onClick = { onKey(key) }, kind = kind, label = key.toString(), width = width, height = height)
}

/** One key, [width] keys wide, showing [label] or [icon]. It gives a little buzz when pressed. */
@Composable
private fun RowScope.Key(
    tag: String,
    onClick: () -> Unit,
    kind: KeyKind,
    label: String? = null,
    @DrawableRes icon: Int? = null,
    width: Float = 1f,
    onLongClick: (() -> Unit)? = null,
    description: String? = null,
    height: Dp = KEY_HEIGHT,
) {
    val view = LocalView.current
    fun vibrate() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
    Surface(
        modifier = Modifier
            .weight(width)
            .height(height)
            .testTag(tag),
        shape = KeyShape,
        color = kind.container,
        contentColor = kind.content,
        border = Hairline,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .combinedClickable(
                    onLongClick = onLongClick?.let { action -> { vibrate(); action() } },
                    onClick = { vibrate(); onClick() },
                )
                .semantics { if (description != null) contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            label?.let { Text(it, style = KeyText) }
            icon?.let { Icon(painterResource(it), contentDescription = null, modifier = Modifier.size(20.dp)) }
        }
    }
}
