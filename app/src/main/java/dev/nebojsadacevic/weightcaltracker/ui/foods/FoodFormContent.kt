package dev.nebojsadacevic.weightcaltracker.ui.foods

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.FoodCheck
import dev.nebojsadacevic.weightcaltracker.domain.FoodNameProblem
import dev.nebojsadacevic.weightcaltracker.domain.FoodUnit
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.components.ButtonLook
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.components.OceanButton
import dev.nebojsadacevic.weightcaltracker.ui.components.rememberTypedText
import dev.nebojsadacevic.weightcaltracker.ui.keypad.Keypad
import dev.nebojsadacevic.weightcaltracker.ui.keypad.ResultLine
import dev.nebojsadacevic.weightcaltracker.ui.keypad.resultLine
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import dev.nebojsadacevic.weightcaltracker.ui.uiText

private val Micro = OceanType.LabelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp)

/**
 * The food form: name, category, unit, item name and kcal per unit, then Delete (when
 * editing) and Save. Names are typed with the phone's keyboard and kcal with the app's
 * keypad, which shows while kcal is being typed and the keyboard is closed.
 *
 * @param onDelete null when adding a food.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoodFormContent(
    state: FoodFormUiState,
    editor: FoodFormEditor,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val form = state.form
    val focusManager = LocalFocusManager.current
    // A new food starts with its name; one being edited with its kcal, which is what changes most.
    var typingKcal by rememberSaveable { mutableStateOf(form.original != null) }
    val keyboard = WindowInsets.isImeVisible
    val problems = (state.check as? FoodCheck.Invalid)?.takeIf { form.submitted }
    fun typeKcal() {
        focusManager.clearFocus()
        typingKcal = true
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FormHeader(stringResource(if (form.original == null) R.string.add_food else R.string.edit_food), onClose)
        Labelled(stringResource(R.string.food_name), sky = true) {
            FormTextField(
                value = form.name,
                onValueChange = editor::setName,
                placeholder = stringResource(R.string.food_name_hint),
                error = problems?.nameProblem != null,
                onFocused = { typingKcal = false },
                tag = "food name",
            )
            problems?.nameProblem?.let { ErrorText(nameProblem(it)) }
        }
        Labelled(stringResource(R.string.category_optional), sky = false) {
            CategoryChoice(form, state.categories, editor, onFocused = { typingKcal = false })
        }
        Labelled(stringResource(R.string.food_unit), sky = false) {
            UnitChoice(form.unit, editor::setUnit)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            if (form.unit == FoodUnit.PER_ITEM) {
                Labelled(stringResource(R.string.item_name_optional), sky = false, modifier = Modifier.weight(1f)) {
                    FormTextField(
                        value = form.itemName,
                        onValueChange = editor::setItemName,
                        placeholder = stringResource(R.string.item_name_hint),
                        error = false,
                        onFocused = { typingKcal = false },
                        tag = "item name",
                    )
                }
            }
            KcalBox(state, active = typingKcal, onClick = ::typeKcal, modifier = Modifier.weight(1f))
        }
        problems?.kcalProblem?.let { ErrorText(Formats.problem(it).resolve()) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            onDelete?.let {
                OceanButton(stringResource(R.string.delete), it, Modifier.testTag("delete food"), look = ButtonLook.DANGER)
            }
            OceanButton(stringResource(R.string.save_food), onSave, Modifier.weight(1f).testTag("save food"))
        }
        if (typingKcal && !keyboard) {
            Keypad(editor::type, editor::backspace, editor::clearKcal, editor::evaluate)
        }
    }
}

@Composable
private fun nameProblem(problem: FoodNameProblem): String = when (problem) {
    FoodNameProblem.Required -> stringResource(R.string.problem_required)
    FoodNameProblem.TooLong -> stringResource(R.string.food_name_too_long)
    is FoodNameProblem.Taken -> stringResource(R.string.food_name_taken, problem.name)
}

/** A sheet's title on the left and the × on the right. */
@Composable
fun FormHeader(title: String, onClose: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = OceanType.TitleLarge.copy(fontSize = 20.sp, lineHeight = 24.sp), modifier = Modifier.weight(1f))
        actions()
        CloseButton(onClose)
    }
}

@Composable
fun CloseButton(onClose: () -> Unit) {
    val description = stringResource(R.string.close)
    Surface(
        onClick = onClose,
        modifier = Modifier.size(36.dp).semantics { contentDescription = description },
        shape = RoundedCornerShape(12.dp),
        color = Ocean.Elevated,
        contentColor = Ocean.Mist,
        border = Hairline,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

/** A field's name above it. */
@Composable
private fun Labelled(label: String, sky: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = Micro, color = if (sky) Ocean.Sky else Ocean.Mist, modifier = Modifier.padding(horizontal = 2.dp))
        content()
    }
}

@Composable
private fun ErrorText(text: String) {
    Text(text, style = OceanType.LabelSmall, color = Ocean.Rose, modifier = Modifier.padding(horizontal = 2.dp))
}

/** One line typed with the phone's keyboard, in a raised box. */
@Composable
fun FormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    error: Boolean,
    onFocused: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    background: Color = Ocean.Elevated,
) {
    val focusManager = LocalFocusManager.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)
    val typed = rememberTypedText(value)
    BasicTextField(
        value = typed.field,
        onValueChange = { typed.type(it, onValueChange) },
        singleLine = true,
        textStyle = OceanType.LabelMedium.copy(color = Ocean.Ice),
        cursorBrush = SolidColor(Ocean.Sky),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .testTag(tag)
            .onFocusChanged { if (it.isFocused) onFocused() },
        decorationBox = { field ->
            Row(
                Modifier
                    .heightIn(min = 44.dp)
                    .background(background, shape)
                    .border(1.dp, if (error) Ocean.Rose else if (focused) Ocean.Sky else Ocean.Border, shape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                leading?.invoke()
                Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    if (typed.field.text.isEmpty()) Text(placeholder, style = OceanType.LabelMedium, color = Ocean.Mist)
                    field()
                }
                trailing?.invoke()
            }
        },
    )
}

/** None, the categories in use, and "+ New category", which opens a field for the new name. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChoice(form: FoodForm, categories: List<String>, editor: FoodFormEditor, onFocused: () -> Unit) {
    val typingNew = form.newCategory != null
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(stringResource(R.string.category_none), selected = !typingNew && form.category == null, tag = "category none") {
                editor.setCategory(null)
            }
            categories.forEach { category ->
                Chip(category, selected = !typingNew && form.category == category, tag = "category $category") {
                    editor.setCategory(category)
                }
            }
            Chip(stringResource(R.string.new_category), selected = typingNew, tag = "new category", accent = true) {
                editor.startNewCategory()
            }
        }
        if (typingNew) {
            val focus = remember { FocusRequester() }
            FormTextField(
                value = form.newCategory.orEmpty(),
                onValueChange = editor::setNewCategory,
                placeholder = stringResource(R.string.new_category_hint),
                error = false,
                onFocused = onFocused,
                tag = "new category name",
                modifier = Modifier.focusRequester(focus),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, tag: String, accent: Boolean = false, onClick: () -> Unit) {
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.testTag(tag),
        shape = CircleShape,
        color = when {
            selected && accent -> Ocean.CyanSoft
            selected -> Ocean.Cobalt
            else -> Ocean.Elevated
        },
        contentColor = when {
            selected && !accent -> Ocean.Ice
            accent -> Ocean.Sky
            else -> Ocean.Mist
        },
        border = if (selected && !accent) null else BorderStroke(1.dp, if (selected) Ocean.Sky else Ocean.Border),
    ) {
        Text(text, style = OceanType.LabelSmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

/** per 100 g, per cl or per item, in a dark track; the chosen one is cobalt. */
@Composable
private fun UnitChoice(selected: FoodUnit, onSelect: (FoodUnit) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Ocean.Abyss, RoundedCornerShape(16.dp))
            .border(Hairline, RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FoodUnit.entries.forEach { unit ->
            val on = unit == selected
            Surface(
                selected = on,
                onClick = { onSelect(unit) },
                modifier = Modifier.weight(1f).height(32.dp).testTag("unit ${unit.name.lowercase()}"),
                shape = RoundedCornerShape(12.dp),
                color = if (on) Ocean.Cobalt else Ocean.Abyss,
                contentColor = if (on) Ocean.Ice else Ocean.Mist,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(
                            when (unit) {
                                FoodUnit.PER_100_G -> R.string.per_100_g
                                FoodUnit.PER_CL -> R.string.per_cl
                                FoodUnit.PER_ITEM -> R.string.per_item
                            },
                        ),
                        style = OceanType.LabelSmall.copy(fontFamily = Headline),
                    )
                }
            }
        }
    }
}

/** kcal per unit, typed with the app's keypad, with "= 750" beside a calculation. */
@Composable
private fun KcalBox(state: FoodFormUiState, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val form = state.form
    val error = (state.check as? FoodCheck.Invalid)?.kcalProblem != null && form.submitted
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            uiText(R.string.kcal_per, perWhat(form.unit, form.itemName)).resolve(),
            style = Micro,
            color = if (error) Ocean.Rose else Ocean.Sky,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Surface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("food kcal"),
            shape = RoundedCornerShape(16.dp),
            color = Ocean.Elevated,
            contentColor = Ocean.Ice,
            border = BorderStroke(if (active) 2.dp else 1.dp, if (error) Ocean.Rose else if (active) Ocean.Sky else Ocean.Border),
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    val selected = active && form.kcal.selected
                    Text(
                        buildAnnotatedString {
                            if (selected) withStyle(SpanStyle(background = Ocean.CyanSoft)) { append(form.kcal.text) } else append(form.kcal.text)
                        },
                        style = OceanType.LabelMedium.copy(fontFamily = Headline),
                    )
                    if (active && !selected) Box(Modifier.padding(start = 1.dp).width(2.dp).height(16.dp).background(Ocean.Sky))
                }
                when (val line = resultLine(NumberField.FOOD_KCAL, form.kcal.text)) {
                    is ResultLine.Result -> Text("= ${Formats.decimal(line.value)}", style = Micro, color = Ocean.Sky)
                    is ResultLine.Unfinished -> Text("= ${Formats.decimal(line.preview)}", style = Micro, color = Ocean.Mist)
                    else -> Unit
                }
            }
        }
    }
}
