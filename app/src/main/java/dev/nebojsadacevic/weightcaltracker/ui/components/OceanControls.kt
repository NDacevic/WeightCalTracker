package dev.nebojsadacevic.weightcaltracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

/** A figure typed into a [NumberBox], or shown as a setting's value, such as "2300". */
val BoxFigure = TextStyle(
    fontFamily = Headline, fontWeight = FontWeight.SemiBold, fontSize = 20.sp,
    lineHeight = 23.sp, letterSpacing = (-0.02).em, fontFeatureSettings = "tnum",
)

/** How an [OceanButton] looks. */
enum class ButtonLook(val container: Color, val content: Color, val border: BorderStroke?) {
    /** The main action, such as Save or Change goal. */
    PRIMARY(Ocean.Cobalt, Ocean.Ice, null),

    /** A quiet action beside it, such as Cancel. */
    SECONDARY(Ocean.Surface, Ocean.Ice, Hairline),

    /** An action that removes something, such as End goal. */
    DANGER(Ocean.Surface, Ocean.Rose, Hairline),
}

/** A 40 dp button with rounded corners and its text in the middle. */
@Composable
fun OceanButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    look: ButtonLook = ButtonLook.PRIMARY,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(16.dp),
        color = look.container,
        contentColor = look.content,
        border = look.border,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text, style = OceanType.LabelSmall.copy(fontFamily = Headline), modifier = Modifier.padding(horizontal = 12.dp))
        }
    }
}

/**
 * A number typed with the system keyboard, in a raised box: the [label] in sky blue, the
 * figure, and the [unit] after it. With an [error], the box turns rose and says why below it.
 *
 * @param container the box's colour; it should differ from the card it sits on.
 * @param fieldModifier for the field itself, such as its test tag.
 */
@Composable
fun NumberBox(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    container: Color = Ocean.Elevated,
    enabled: Boolean = true,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Number,
) {
    val focusManager = LocalFocusManager.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)
    val border = when {
        error != null -> Ocean.Rose
        focused -> Ocean.Sky
        else -> Ocean.Border
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            textStyle = BoxFigure.copy(color = if (enabled) Ocean.Ice else Ocean.Mist),
            cursorBrush = SolidColor(Ocean.Sky),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            interactionSource = interaction,
            modifier = fieldModifier.fillMaxWidth(),
            decorationBox = { field ->
                Column(
                    Modifier
                        .clip(shape)
                        .background(container)
                        .border(1.dp, border, shape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(label, style = OceanType.LabelSmall, color = if (error != null) Ocean.Rose else Ocean.Sky)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { field() }
                        Text(unit, style = OceanType.LabelSmall, color = Ocean.Mist)
                    }
                }
            },
        )
        error?.let { Text(it, style = OceanType.LabelSmall, color = Ocean.Rose, modifier = Modifier.padding(horizontal = 2.dp)) }
    }
}
