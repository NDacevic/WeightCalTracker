package dev.nebojsadacevic.weightcaltracker.ui.keypad

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.ExpressionInput
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import java.math.BigDecimal

/** A number field filled in with the in-app keypad, showing the result of what is typed. */
@Composable
fun ExpressionField(
    label: String,
    field: NumberField,
    input: ExpressionInput,
    active: Boolean,
    onSelect: () -> Unit,
    onCursor: (Int) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val colors = MaterialTheme.colorScheme
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val currentOnCursor by rememberUpdatedState(onCursor)

    OutlinedCard(
        onClick = onSelect,
        modifier = modifier,
        border = BorderStroke(
            width = if (active) 2.dp else 1.dp,
            color = if (active) colors.primary else colors.outlineVariant,
        ),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = colors.primary)
            Row(verticalAlignment = Alignment.Bottom) {
                val text = buildAnnotatedString {
                    when {
                        active && input.selected ->
                            withStyle(
                                SpanStyle(
                                    background = colors.primaryContainer,
                                    color = colors.onPrimaryContainer,
                                )
                            ) { append(input.text) }
                        else -> append(input.text)
                    }
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.displaySmall,
                    onTextLayout = { layout = it },
                    modifier = Modifier
                        .weight(1f)
                        .pointerInput(Unit) {
                            detectTapGestures { position ->
                                layout?.let { currentOnCursor(it.getOffsetForPosition(position)) }
                            }
                        }
                        .drawWithContent {
                            drawContent()
                            val result = layout
                            if (active && !input.selected && result != null) {
                                val position = input.cursor
                                    .coerceAtMost(result.layoutInput.text.length)
                                val cursor = result.getCursorRect(position)
                                drawLine(
                                    color = colors.primary,
                                    start = Offset(cursor.left, cursor.top),
                                    end = Offset(cursor.left, cursor.bottom),
                                    strokeWidth = 2.dp.toPx(),
                                )
                            }
                        },
                )
                Text(
                    Formats.unit(field).resolve(),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
                )
            }
            ResultLine(field, input)
        }
    }
}

/** The result of a calculation, or why the value cannot be saved. */
@Composable
private fun ResultLine(field: NumberField, input: ExpressionInput) {
    val colors = MaterialTheme.colorScheme
    when (val line = resultLine(field, input.text)) {
        ResultLine.None -> Unit
        is ResultLine.Error -> Text(Formats.problem(line.problem).resolve(), color = colors.error)
        // While a calculation is being typed it is not an error yet, so its value is greyed.
        is ResultLine.Unfinished -> ResultValue(line.preview, field, colors.outline)
        is ResultLine.Result -> ResultValue(line.value, field, colors.onSurface)
    }
}

@Composable
private fun ResultValue(value: BigDecimal, field: NumberField, color: Color) {
    Text(
        uiText(R.string.result_value, Formats.decimal(value), Formats.unit(field)).resolve(),
        style = MaterialTheme.typography.titleLarge,
        color = color,
    )
}
