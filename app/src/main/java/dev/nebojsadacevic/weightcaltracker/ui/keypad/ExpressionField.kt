package dev.nebojsadacevic.weightcaltracker.ui.keypad

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.ExpressionInput
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import java.math.BigDecimal

/** The value being typed in a full-size box. */
private val ValueLarge = TextStyle(
    fontFamily = Headline, fontWeight = FontWeight.Bold, fontSize = 32.sp,
    lineHeight = 35.sp, letterSpacing = (-0.03).em, fontFeatureSettings = "tnum",
)

/** The value being typed in a small box, such as body fat beside the weight. */
private val ValueSmall = TextStyle(
    fontFamily = Headline, fontWeight = FontWeight.SemiBold, fontSize = 20.sp,
    lineHeight = 23.sp, letterSpacing = (-0.01).em, fontFeatureSettings = "tnum",
)

/**
 * A number field filled in with the in-app keypad: its name, what is typed with a cursor,
 * and the unit. Under them, the result of a calculation or why the value cannot be saved.
 *
 * @param small the narrow box beside another, with smaller figures.
 * @param action something beside the name, such as a button that removes the field.
 */
@Composable
fun ExpressionField(
    label: String,
    field: NumberField,
    input: ExpressionInput,
    active: Boolean,
    onSelect: () -> Unit,
    onCursor: (Int) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    small: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val currentOnCursor by rememberUpdatedState(onCursor)

    Surface(
        onClick = onSelect,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Ocean.Elevated,
        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) Ocean.Sky else Ocean.Border),
    ) {
        Column(
            Modifier.padding(horizontal = if (small) 12.dp else 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    style = OceanType.LabelSmall,
                    color = if (active) Ocean.Sky else Ocean.Mist,
                    modifier = Modifier.weight(1f),
                )
                action?.invoke()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val text = buildAnnotatedString {
                    if (active && input.selected) {
                        withStyle(SpanStyle(background = Ocean.CyanSoft)) { append(input.text) }
                    } else {
                        append(input.text)
                    }
                }
                Text(
                    text = text,
                    style = if (small) ValueSmall else ValueLarge,
                    color = Ocean.Ice,
                    onTextLayout = { layout = it },
                    modifier = Modifier
                        .weight(1f)
                        .alignByBaseline()
                        .pointerInput(Unit) {
                            detectTapGestures { position ->
                                layout?.let { currentOnCursor(it.getOffsetForPosition(position)) }
                            }
                        }
                        .drawWithContent {
                            drawContent()
                            val result = layout
                            if (active && !input.selected && result != null) {
                                val position = input.cursor.coerceAtMost(result.layoutInput.text.length)
                                val cursor = result.getCursorRect(position)
                                drawLine(
                                    color = Ocean.Sky,
                                    start = Offset(cursor.left, cursor.top),
                                    end = Offset(cursor.left, cursor.bottom),
                                    strokeWidth = 2.dp.toPx(),
                                )
                            }
                        },
                )
                Text(
                    Formats.unit(field).resolve(),
                    style = if (small) OceanType.LabelSmall else OceanType.LabelMedium,
                    color = Ocean.Mist,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            ResultLine(field, input)
        }
    }
}

/** The result of a calculation, or why the value cannot be saved. */
@Composable
private fun ResultLine(field: NumberField, input: ExpressionInput) {
    when (val line = resultLine(field, input.text)) {
        ResultLine.None -> Unit
        is ResultLine.Error -> Text(Formats.problem(line.problem).resolve(), style = OceanType.LabelSmall, color = Ocean.Rose)
        // While a calculation is being typed it is not an error yet, so its value is quieter.
        is ResultLine.Unfinished -> ResultValue(line.preview, field, Ocean.Mist)
        is ResultLine.Result -> ResultValue(line.value, field, Ocean.Ice)
    }
}

@Composable
private fun ResultValue(value: BigDecimal, field: NumberField, color: Color) {
    Text(
        uiText(R.string.result_value, Formats.decimal(value), Formats.unit(field)).resolve(),
        style = OceanType.LabelSmall,
        color = color,
    )
}
