package dev.nebojsadacevic.weightcaltracker.ui.keypad

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.Formats

private val KEY_HEIGHT = 58.dp
private val GAP = 6.dp

/** Digits and operators, with Save in the bottom right corner. */
@Composable
fun Keypad(
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    saveEnabled: Boolean,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    saveLabel: String = stringResource(R.string.save),
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(GAP)) {
        KeyRow {
            CharKey('(', onKey, isOperator = true)
            CharKey(')', onKey, isOperator = true)
            Key(
                "⌫", onBackspace, isOperator = true, onLongClick = onClear,
                description = stringResource(R.string.delete_hold_to_clear),
            )
            CharKey('÷', onKey, isOperator = true)
        }
        for ((digits, operator) in listOf("789" to '×', "456" to '−', "123" to '+')) {
            KeyRow {
                digits.forEach { CharKey(it, onKey, isOperator = false) }
                CharKey(operator, onKey, isOperator = true)
            }
        }
        KeyRow {
            CharKey(Formats.DECIMAL_SEPARATOR, onKey, isOperator = false)
            CharKey('0', onKey, isOperator = false)
            SaveKey(saveEnabled, onSave, Modifier.weight(2f), saveLabel)
        }
    }
}

@Composable
fun SaveKey(
    enabled: Boolean,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.save),
) {
    val colors = MaterialTheme.colorScheme
    KeySurface(
        label = label,
        // The same whatever the button says.
        tag = "key Save",
        onClick = onSave,
        enabled = enabled,
        container = if (enabled) colors.primary else colors.surfaceVariant,
        content = if (enabled) colors.onPrimary else colors.outline,
        modifier = modifier,
    )
}

@Composable
private fun KeyRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(GAP),
        content = content,
    )
}

@Composable
private fun RowScope.CharKey(key: Char, onKey: (Char) -> Unit, isOperator: Boolean) {
    Key(key.toString(), { onKey(key) }, isOperator = isOperator)
}

@Composable
private fun RowScope.Key(
    label: String,
    onClick: () -> Unit,
    /** Operators, parentheses and the delete key have their own colour. */
    isOperator: Boolean,
    onLongClick: (() -> Unit)? = null,
    description: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    KeySurface(
        label = label,
        onClick = onClick,
        onLongClick = onLongClick,
        description = description,
        container = if (isOperator) colors.secondaryContainer else colors.surfaceContainerHighest,
        content = if (isOperator) colors.onSecondaryContainer else colors.onSurface,
        modifier = Modifier.weight(1f),
    )
}

@Composable
private fun KeySurface(
    label: String,
    onClick: () -> Unit,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    description: String? = null,
    tag: String = "key $label",
) {
    val view = LocalView.current
    fun vibrate() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
    Surface(
        modifier = modifier
            .height(KEY_HEIGHT)
            .testTag(tag),
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = content,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .combinedClickable(
                    enabled = enabled,
                    onLongClick = onLongClick?.let { action -> { vibrate(); action() } },
                    onClick = { vibrate(); onClick() },
                )
                .semantics { if (description != null) contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = MaterialTheme.typography.headlineSmall)
        }
    }
}
