package dev.nebojsadacevic.weightcaltracker.ui.editor

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.ui.keypad.ExpressionField
import dev.nebojsadacevic.weightcaltracker.ui.settings.SwitchRow
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType

/**
 * The weight with body fat beside it (7 to 3), and below them the note. Body fat left empty
 * is not saved.
 */
@Composable
internal fun WeightFields(editor: EditorState.Weight, viewModel: EditorViewModel) {
    val focusManager = LocalFocusManager.current
    fun select(field: NumberField) {
        focusManager.clearFocus()
        viewModel.selectField(field)
    }
    fun cursor(field: NumberField, position: Int) {
        focusManager.clearFocus()
        viewModel.moveCursor(field, position)
    }

    // Both boxes as tall as the taller one.
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExpressionField(
            label = stringResource(R.string.weight),
            field = NumberField.WEIGHT,
            input = editor.weight,
            active = editor.activeField == NumberField.WEIGHT,
            onSelect = { select(NumberField.WEIGHT) },
            onCursor = { cursor(NumberField.WEIGHT, it) },
            modifier = Modifier.weight(7f).fillMaxHeight(),
        )
        ExpressionField(
            label = stringResource(R.string.body_fat),
            field = NumberField.BODY_FAT,
            input = editor.bodyFat,
            active = editor.activeField == NumberField.BODY_FAT,
            onSelect = { select(NumberField.BODY_FAT) },
            onCursor = { cursor(NumberField.BODY_FAT, it) },
            modifier = Modifier.weight(3f).fillMaxHeight(),
            small = true,
            action = if (editor.bodyFat.text.isEmpty()) null else {
                { ClearButton(R.string.remove_body_fat, viewModel::clearBodyFat) }
            },
        )
    }
    TextLine(
        value = editor.note,
        onValueChange = viewModel::setNote,
        icon = R.drawable.ic_edit_note,
        placeholder = stringResource(R.string.note_placeholder),
        clearDescription = R.string.clear_note,
    )
}

/** The calories, full width, and below them the meal. */
@Composable
internal fun CalorieFields(editor: EditorState.Calories, viewModel: EditorViewModel) {
    val focusManager = LocalFocusManager.current
    ExpressionField(
        label = stringResource(R.string.calories),
        field = NumberField.CALORIES,
        input = editor.input,
        active = true,
        onSelect = { focusManager.clearFocus() },
        onCursor = {
            focusManager.clearFocus()
            viewModel.moveCursor(NumberField.CALORIES, it)
        },
    )
    TextLine(
        value = editor.note,
        onValueChange = viewModel::setNote,
        icon = R.drawable.ic_restaurant,
        placeholder = stringResource(R.string.meal_optional),
        clearDescription = R.string.clear_meal,
    )
    SwitchRow(
        title = stringResource(R.string.calories_are_a_guess),
        hint = stringResource(R.string.calories_are_a_guess_hint),
        on = editor.guess,
        onChange = viewModel::setGuess,
        modifier = Modifier.testTag("entry guess"),
    )
}

/**
 * One line of text typed with the system keyboard, such as the note: an icon, the text or
 * [placeholder], and an × that clears it once there is text.
 */
@Composable
private fun TextLine(
    value: String,
    onValueChange: (String) -> Unit,
    @DrawableRes icon: Int,
    placeholder: String,
    @StringRes clearDescription: Int,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = OceanType.LabelSmall.copy(color = Ocean.Ice),
        cursorBrush = SolidColor(Ocean.Sky),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth(),
        decorationBox = { field ->
            Row(
                Modifier
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Ocean.Abyss)
                    .border(BorderStroke(1.dp, if (focused) Ocean.Sky else Ocean.Border), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = Ocean.Sky, modifier = Modifier.size(18.dp))
                Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
                    if (value.isEmpty()) Text(placeholder, style = OceanType.LabelSmall, color = Ocean.Mist)
                    field()
                }
                if (value.isNotEmpty()) ClearButton(clearDescription) { onValueChange("") }
            }
        },
    )
}

/**
 * A small mist × that removes or clears something. It takes 20 dp, so the box it sits in
 * stays low; Compose widens the place to tap to 48 dp, as it does for every small button.
 */
@Composable
private fun ClearButton(@StringRes description: Int, onClick: () -> Unit) {
    val label = stringResource(description)
    Box(
        Modifier
            .size(20.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_close), contentDescription = null, tint = Ocean.Mist, modifier = Modifier.size(14.dp))
    }
}
