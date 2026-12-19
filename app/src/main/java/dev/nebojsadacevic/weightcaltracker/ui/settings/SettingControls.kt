package dev.nebojsadacevic.weightcaltracker.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.components.OceanCard
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

/** A setting's name. */
private val SettingTitle = OceanType.LabelMedium.copy(fontFamily = Headline)

/** A card holding a group of settings, one under the other with a [SettingsDivider] between. */
@Composable
internal fun SettingsGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    OceanCard(modifier, padding = 16.dp, spacing = 16.dp, content = content)
}

/** The hairline between two settings. */
@Composable
internal fun SettingsDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Ocean.Border))
}

/** A setting's name with a line under it saying what it does. */
@Composable
internal fun SettingText(title: String, hint: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = SettingTitle, color = Ocean.Ice)
        Text(hint, style = OceanType.LabelSmall, color = Ocean.Mist)
    }
}

/**
 * A whole number within [range] with − and + on either side. A step is saved at once. The
 * number can also be typed: each typed value is handed over, or null while what is typed is
 * not one, and the range is named below until it is.
 */
@Composable
internal fun Stepper(
    title: String,
    hint: String,
    value: Int,
    onStep: (Int) -> Unit,
    onType: (Int?) -> Unit,
    tag: String,
    range: IntRange,
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    val valid = text.toIntOrNull()?.let { it in range } == true
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingText(title, hint, Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StepButton(
                    R.drawable.ic_remove, stringResource(R.string.decrease, title), value > range.first, "$tag minus",
                ) { onStep((value - 1).coerceIn(range)) }
                StepperValue(
                    text = text,
                    onText = { new ->
                        text = new.filter(Char::isDigit).take(range.last.toString().length)
                        onType(text.toIntOrNull()?.takeIf { it in range })
                    },
                    valid = valid,
                    tag = "$tag value",
                )
                StepButton(
                    R.drawable.ic_add, stringResource(R.string.increase, title), value < range.last, "$tag plus",
                ) { onStep((value + 1).coerceIn(range)) }
            }
        }
        if (!valid) {
            Text(
                stringResource(R.string.range_hint, range.first, range.last),
                style = OceanType.LabelSmall,
                color = Ocean.Rose,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

/** − or + beside a stepper's number. */
@Composable
private fun StepButton(
    @DrawableRes icon: Int,
    description: String,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(36.dp)
            .testTag(tag)
            .semantics { contentDescription = description },
        shape = RoundedCornerShape(12.dp),
        color = Ocean.Elevated,
        contentColor = if (enabled) Ocean.Sky else Ocean.Mist.copy(alpha = 0.4f),
        border = Hairline,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

/** The stepper's number in its dark box, which can be typed into. */
@Composable
private fun StepperValue(text: String, onText: (String) -> Unit, valid: Boolean, tag: String) {
    val focusManager = LocalFocusManager.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    BasicTextField(
        value = text,
        onValueChange = onText,
        singleLine = true,
        textStyle = SettingTitle.copy(color = Ocean.Ice, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(Ocean.Sky),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        interactionSource = interaction,
        modifier = Modifier.size(width = 40.dp, height = 36.dp).testTag(tag),
        decorationBox = { field ->
            Box(
                Modifier
                    .clip(shape)
                    .background(Ocean.Abyss)
                    .border(
                        1.dp,
                        when {
                            !valid -> Ocean.Rose
                            focused -> Ocean.Sky
                            else -> Ocean.Border
                        },
                        shape,
                    ),
                contentAlignment = Alignment.Center,
            ) { field() }
        },
    )
}

/**
 * Recent weighting: its name, the percentage in sky blue, and a slider from 0 to 100 %.
 *
 * @param onDrag each position while the thumb is dragged; [onDone] once it is let go.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeightingSlider(percent: Int, onDrag: (Int) -> Unit, onDone: () -> Unit) {
    val title = stringResource(R.string.recent_weighting)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingText(title, stringResource(R.string.recent_weighting_hint), Modifier.weight(1f))
            Text(
                stringResource(R.string.percent_value, percent),
                style = SettingTitle,
                color = Ocean.Sky,
                modifier = Modifier.testTag("weighting value"),
            )
        }
        // As Material's own slider with a value does: the state follows the percentage shown.
        val state = remember { SliderState(percent.toFloat(), trackRange = 0f..100f) }
        state.value = percent.toFloat()
        Slider(
            state = state,
            onValueChange = { onDrag(it.toInt()) },
            onValueChangeFinished = onDone,
            thumb = {
                Box(
                    Modifier
                        .size(16.dp)
                        .background(Ocean.Ice, CircleShape)
                        .border(2.dp, Ocean.Sky, CircleShape),
                )
            },
            track = { WeightingTrack(percent / 100f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .testTag("weighting slider")
                .semantics { contentDescription = title },
        )
    }
}

/** The slider's dark track, filled in sky blue up to the middle of the thumb. */
@Composable
private fun WeightingTrack(fraction: Float) {
    Canvas(Modifier.fillMaxWidth().height(8.dp)) {
        val radius = CornerRadius(size.height / 2)
        // The thumb's middle travels from 8 dp in from one end to 8 dp in from the other.
        val inset = 8.dp.toPx()
        drawRoundRect(Ocean.Abyss, cornerRadius = radius)
        drawRoundRect(
            Ocean.Sky,
            size = Size(inset + fraction * (size.width - 2 * inset), size.height),
            cornerRadius = radius,
        )
        drawRoundRect(
            Ocean.Border,
            topLeft = Offset(0.5f, 0.5f),
            size = Size(size.width - 1f, size.height - 1f),
            cornerRadius = radius,
            style = Stroke(1.dp.toPx()),
        )
    }
}

/** A setting turned on or off with a switch on the right; the whole row can be tapped. */
@Composable
internal fun SwitchRow(title: String, hint: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingText(title, hint, Modifier.weight(1f))
        SwitchKnob(on, Modifier.padding(top = 2.dp))
    }
}

/**
 * A short question with its switch, both at the right end of the row, such as "Guess day?".
 * The question and the switch can be tapped, the rest of the row cannot. [modifier] goes on
 * that tappable part.
 */
@Composable
internal fun SwitchQuestion(text: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Row(
            modifier
                .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
                .minimumInteractiveComponentSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, style = SettingTitle, color = Ocean.Ice)
            SwitchKnob(on)
        }
    }
}

/** The switch itself: cobalt with the knob on the right when on. It does nothing when tapped. */
@Composable
private fun SwitchKnob(on: Boolean, modifier: Modifier = Modifier) {
    val knob by animateDpAsState(if (on) 20.dp else 0.dp, label = "knob")
    Box(
        modifier
            .size(width = 44.dp, height = 24.dp)
            .background(if (on) Ocean.Cobalt else Ocean.Abyss, CircleShape)
            .border(1.dp, if (on) Ocean.Sky else Ocean.Border, CircleShape)
            .padding(2.dp),
    ) {
        Box(
            Modifier
                .offset { IntOffset(knob.roundToPx(), 0) }
                .size(20.dp)
                .background(if (on) Ocean.Ice else Ocean.Mist, CircleShape),
        )
    }
}

/** One thing to do with the data: an icon in a badge, what it does, and a chevron. */
@Composable
internal fun DataRow(
    @DrawableRes icon: Int,
    title: String,
    hint: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(Ocean.Elevated, RoundedCornerShape(12.dp))
                .border(Hairline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = Ocean.Sky, modifier = Modifier.size(18.dp))
        }
        SettingText(title, hint, Modifier.weight(1f))
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = Ocean.Mist, modifier = Modifier.size(18.dp))
    }
}
