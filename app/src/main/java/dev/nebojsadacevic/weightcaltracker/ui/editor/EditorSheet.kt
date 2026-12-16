package dev.nebojsadacevic.weightcaltracker.ui.editor

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.keypad.Keypad
import dev.nebojsadacevic.weightcaltracker.ui.theme.Headline
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** How far the sheet is dragged down before letting go closes it. */
private val DISMISS_DRAG = 120.dp

/**
 * The editor for one weigh-in or one calorie entry, as a sheet rising from the bottom over
 * the screen it was opened from. Tapping above it, Back, the × or dragging it down closes it
 * without saving. While the note is typed, the system keyboard takes the keypad's place.
 *
 * @param modifier for the sheet itself, such as how it slides in.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorSheet(editor: EditorState, viewModel: EditorViewModel, modifier: Modifier = Modifier) {
    val picker by viewModel.pickerState.collectAsStateWithLifecycle()
    // Back leaves the food picker a step at a time before it closes the editor.
    BackHandler { if (picker != null) viewModel.backFromFoods() else viewModel.close() }
    val focusManager = LocalFocusManager.current
    // The system keyboard is only used for the note.
    val typingNote = WindowInsets.isImeVisible
    val keyboard = LocalSoftwareKeyboardController.current
    DisposableEffect(Unit) {
        // Closing the editor must not leave the system keyboard behind.
        onDispose { keyboard?.hide() }
    }
    var dragged by remember { mutableFloatStateOf(0f) }
    val dismissAt = with(LocalDensity.current) { DISMISS_DRAG.toPx() }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        // The dimmed screen behind the sheet. It sits beside the sheet rather than around it,
        // so that the sheet's buttons stay buttons of their own for tests and TalkBack;
        // Back and the × close it for them.
        Box(
            Modifier
                .fillMaxSize()
                .background(Ocean.Abyss.copy(alpha = 0.7f))
                .pointerInput(Unit) { detectTapGestures { viewModel.close() } },
        )
        Surface(
            modifier = modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 40.dp)
                .imePadding()
                .offset { IntOffset(0, dragged.roundToInt()) }
                // Taps on the sheet stay on it, rather than closing it.
                .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = Ocean.Surface,
            contentColor = Ocean.Ice,
            border = Hairline,
        ) {
            Column(
                Modifier
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // The handle and the title move the sheet.
                Column(
                    Modifier.draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { dragged = (dragged + it).coerceAtLeast(0f) },
                        onDragStopped = {
                            if (dragged > dismissAt) {
                                viewModel.close()
                            } else {
                                scope.launch { animate(dragged, 0f) { value, _ -> dragged = value } }
                            }
                        },
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .size(width = 40.dp, height = 4.dp)
                            .background(Ocean.Border, CircleShape),
                    )
                    if (picker == null) {
                        Header(title(editor), viewModel::close)
                        DateAndTime(editor, viewModel)
                    }
                }
                val foods = picker
                if (foods != null) {
                    FoodPickerContent(foods, viewModel)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (editor) {
                            is EditorState.Weight -> WeightFields(editor, viewModel)
                            is EditorState.Calories -> CalorieFields(editor, viewModel)
                        }
                    }
                    Actions(editor, viewModel)
                    if (!typingNote) {
                        Keypad(
                            onKey = { focusManager.clearFocus(); viewModel.type(it) },
                            onBackspace = viewModel::backspace,
                            onClear = viewModel::clearInput,
                            onEquals = viewModel::evaluate,
                        )
                    }
                }
            }
        }
    }

    if (editor is EditorState.Weight) {
        editor.confirmAgainst?.let { reference ->
            AlertDialog(
                onDismissRequest = viewModel::dismissConfirmation,
                title = { Text(stringResource(R.string.unusual_weight)) },
                text = {
                    Text(
                        stringResource(
                            R.string.unusual_weight_text,
                            Formats.kg(reference.grams),
                            Formats.date(reference.measuredAt.toLocalDate()),
                        ),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.save(confirmed = true) }) { Text(stringResource(R.string.save)) }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissConfirmation) { Text(stringResource(R.string.correct_it)) }
                },
            )
        }
    }
}

@StringRes
private fun title(editor: EditorState): Int = when (editor) {
    is EditorState.Weight -> if (editor.isNew) R.string.new_weigh_in else R.string.edit_weigh_in
    is EditorState.Calories -> if (editor.isNew) R.string.new_calorie_entry else R.string.edit_calorie_entry
}

/** The title on the left, and the × that closes without saving on the right. */
@Composable
private fun Header(@StringRes title: Int, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(title), style = OceanType.TitleLarge.copy(fontSize = 22.sp, lineHeight = 26.sp), modifier = Modifier.weight(1f))
        val description = stringResource(R.string.close_without_saving)
        Surface(
            onClick = onClose,
            modifier = Modifier
                .size(40.dp)
                .semantics { contentDescription = description },
            shape = RoundedCornerShape(12.dp),
            color = Ocean.Elevated,
            contentColor = Ocean.Ice,
            border = Hairline,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = null, modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** Delete, when editing a saved entry, beside the Save button. */
@Composable
private fun Actions(editor: EditorState, viewModel: EditorViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (editor.canDelete) {
            Surface(
                onClick = viewModel::delete,
                modifier = Modifier.height(44.dp),
                shape = RoundedCornerShape(16.dp),
                color = Ocean.RoseSoft,
                contentColor = Ocean.Rose,
                border = Hairline,
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.delete), style = OceanType.LabelSmall.copy(fontFamily = Headline))
                }
            }
        }
        val enabled = editor.canSave
        Surface(
            onClick = { viewModel.save() },
            enabled = enabled,
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .testTag("save button"),
            shape = RoundedCornerShape(16.dp),
            color = if (enabled) Ocean.Cobalt else Ocean.Elevated,
            contentColor = if (enabled) Ocean.Ice else Ocean.Mist,
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(18.dp))
                Box(Modifier.width(8.dp))
                Text(
                    stringResource(if (editor is EditorState.Weight) R.string.save_weigh_in else R.string.save_calories),
                    style = OceanType.LabelMedium.copy(fontFamily = Headline, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}
