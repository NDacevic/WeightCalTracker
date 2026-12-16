package dev.nebojsadacevic.weightcaltracker.ui.calculators

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.FixedPart
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.keypad.ResultLine
import dev.nebojsadacevic.weightcaltracker.ui.keypad.resultLine
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import java.time.LocalDate

/** Labels, badges and units: 11 sp. */
internal val Micro = OceanType.LabelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp)

/** The big answer in a banner, and on the featured tiles. */
internal val Hero = TextStyle(
    fontFamily = Headline, fontWeight = FontWeight.Bold, fontSize = 30.sp,
    lineHeight = 32.sp, letterSpacing = (-0.03).em, fontFeatureSettings = "tnum",
)

/** An input's value, and the smaller figures on tiles. */
internal val Metric = TextStyle(
    fontFamily = Headline, fontWeight = FontWeight.SemiBold, fontSize = 18.sp,
    lineHeight = 21.sp, letterSpacing = (-0.02).em, fontFeatureSettings = "tnum",
)

private val InputShape = RoundedCornerShape(16.dp)

/**
 * One number of a calculator: its name, where it came from, the value with its unit, and
 * under it the result of a calculation or why it cannot be used. Tapping it makes the keypad
 * type into it; without [onClick] it cannot be changed.
 */
@Composable
internal fun InputCard(
    state: InputState,
    fixedPart: FixedPart,
    active: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(state.input.label(fixedPart)),
                    style = Micro,
                    color = if (active) Ocean.Sky else Ocean.Mist,
                    modifier = Modifier.weight(1f),
                )
                if (onClick != null) SourceBadge(state.source)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    val selected = active && state.text.selected
                    Text(
                        buildAnnotatedString {
                            if (selected) withStyle(SpanStyle(background = Ocean.CyanSoft)) { append(state.text.text) } else append(state.text.text)
                        },
                        style = Metric,
                        color = Ocean.Ice,
                    )
                    if (active && !selected) Box(Modifier.padding(start = 1.dp).width(2.dp).height(18.dp).background(Ocean.Sky))
                }
                Text(Formats.unit(state.input.field).resolve(), style = Micro, color = Ocean.Mist)
            }
            InputResult(state)
        }
    }
    val border = BorderStroke(if (active) 2.dp else 1.dp, if (active) Ocean.Sky else Ocean.Border)
    val tagged = modifier.testTag("calc input ${state.input.name.lowercase()}")
    if (onClick == null) {
        Surface(tagged, shape = InputShape, color = Ocean.Elevated, contentColor = Ocean.Ice, border = border, content = content)
    } else {
        Surface(onClick, tagged, shape = InputShape, color = Ocean.Elevated, contentColor = Ocean.Ice, border = border, content = content)
    }
}

/** "= 1550 kcal" under a calculation, or why the value cannot be used. */
@Composable
private fun InputResult(state: InputState) {
    val field = state.input.field
    when (val line = resultLine(field, state.text.text)) {
        ResultLine.None -> Unit
        is ResultLine.Error -> Text(Formats.problem(line.problem).resolve(), style = Micro, color = Ocean.Rose)
        is ResultLine.Unfinished -> ResultText(Formats.decimal(line.preview), field, Ocean.Mist)
        is ResultLine.Result -> ResultText(Formats.decimal(line.value), field, Ocean.Sky)
    }
}

@Composable
private fun ResultText(value: String, field: NumberField, color: Color) {
    Text(uiText(R.string.result_value, value, Formats.unit(field)).resolve(), style = Micro, color = color)
}

/** "App" for a value the app filled in, "Edited" once it is typed over; nothing otherwise. */
@Composable
internal fun SourceBadge(source: InputSource) {
    val (text, container, content) = when (source) {
        InputSource.APP -> Triple(R.string.source_app, Ocean.CyanSoft, Ocean.Sky)
        InputSource.EDITED -> Triple(R.string.source_edited, Ocean.Abyss, Ocean.Mist)
        InputSource.TYPED -> return
    }
    Box(
        Modifier
            .background(container, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(stringResource(text), style = Micro, color = content)
    }
}

/**
 * A date input, such as the diet's start; tapping it opens a date picker.
 *
 * @param short the date without its weekday, for a card half a row wide.
 */
@Composable
internal fun DateCard(
    label: String,
    date: LocalDate?,
    source: InputSource,
    onClick: (() -> Unit)?,
    tag: String,
    modifier: Modifier = Modifier,
    short: Boolean = false,
) {
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = Micro, color = Ocean.Mist, modifier = Modifier.weight(1f))
                if (onClick != null) SourceBadge(source)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(painterResource(R.drawable.ic_calendar), contentDescription = null, tint = Ocean.Sky, modifier = Modifier.size(16.dp))
                Text(
                    date?.let { if (short) Formats.dateWithoutWeekday(it) else Formats.date(it) } ?: stringResource(R.string.pick_date),
                    style = if (date == null) OceanType.LabelMedium else Metric.copy(fontSize = 16.sp),
                    color = if (date == null) Ocean.Mist else Ocean.Ice,
                    maxLines = 1,
                )
            }
        }
    }
    val tagged = modifier.testTag(tag)
    if (onClick == null) {
        Surface(tagged, shape = InputShape, color = Ocean.Elevated, contentColor = Ocean.Ice, border = BorderStroke(1.dp, Ocean.Border), content = content)
    } else {
        Surface(onClick, tagged, shape = InputShape, color = Ocean.Elevated, contentColor = Ocean.Ice, border = BorderStroke(1.dp, Ocean.Border), content = content)
    }
}

/** Cards two to a row, as tall as each other; an odd last one takes the whole row. */
@Composable
internal fun <T> TwoColumns(items: List<T>, card: @Composable (T, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { card(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

/** A choice that is on or off, in a card: its [title] with a tick when on, and a [detail] under it. */
@Composable
internal fun ToggleCard(title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        checked = on,
        onCheckedChange = onChange,
        modifier = modifier.semantics { role = Role.Switch },
        shape = InputShape,
        color = if (on) Ocean.CyanSoft else Ocean.Elevated,
        contentColor = Ocean.Ice,
        border = BorderStroke(1.dp, if (on) Ocean.Sky else Ocean.Border),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = OceanType.LabelSmall, color = if (on) Ocean.Sky else Ocean.Ice, modifier = Modifier.weight(1f))
                if (on) {
                    Icon(painterResource(R.drawable.ic_check_circle), contentDescription = null, tint = Ocean.Sky, modifier = Modifier.size(16.dp))
                } else {
                    Box(Modifier.size(16.dp).border(1.5.dp, Ocean.Mist, CircleShape))
                }
            }
            Text(detail, style = Micro, color = Ocean.Mist)
        }
    }
}

/** The answer in cobalt: a label, the figure with its unit, and an optional line under it. */
@Composable
internal fun AnswerBanner(
    label: String,
    value: String,
    unit: String?,
    detail: String?,
    modifier: Modifier = Modifier,
    container: Color = Ocean.Cobalt,
) {
    val cobalt = container == Ocean.Cobalt
    Banner(container, modifier.testTag("calc answer")) {
        Text(label, style = OceanType.LabelSmall, color = if (cobalt) Ocean.SkySoft else Ocean.Mist)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(value, style = Hero, color = Ocean.Ice, modifier = Modifier.alignByBaseline())
            unit?.let {
                Text(it, style = OceanType.LabelSmall.copy(fontFamily = Headline), color = if (cobalt) Ocean.SkySoft else Ocean.Mist, modifier = Modifier.alignByBaseline())
            }
        }
        detail?.let { Text(it, style = OceanType.LabelSmall, color = if (cobalt) Ocean.SkySoft else Ocean.Mist) }
    }
}

/** A message in place of the answer: rose when the inputs give none that works, quiet otherwise. */
@Composable
internal fun MessageBanner(title: String?, text: String, alert: Boolean, modifier: Modifier = Modifier) {
    Banner(if (alert) Ocean.RoseSoft else Ocean.Elevated, modifier.testTag("calc answer")) {
        title?.let { Text(it, style = OceanType.LabelMedium.copy(fontFamily = Headline), color = if (alert) Ocean.Rose else Ocean.Ice) }
        Text(text, style = OceanType.LabelSmall, color = if (alert) Ocean.Rose else Ocean.Mist)
    }
}

@Composable
private fun Banner(container: Color, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(container, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

/** What the app could not fill in, one quiet line each. */
@Composable
internal fun Notes(notes: List<String>) {
    if (notes.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        notes.forEach { Text(it, style = OceanType.LabelSmall, color = Ocean.Mist) }
    }
}
