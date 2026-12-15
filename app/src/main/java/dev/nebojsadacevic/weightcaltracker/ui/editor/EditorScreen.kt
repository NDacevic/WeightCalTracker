package dev.nebojsadacevic.weightcaltracker.ui.editor

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.keypad.ExpressionField
import dev.nebojsadacevic.weightcaltracker.ui.keypad.Keypad
import dev.nebojsadacevic.weightcaltracker.ui.keypad.SaveKey
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Full-screen editor for one weigh-in or one calorie entry. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(editor: EditorState, viewModel: EditorViewModel) {
    BackHandler(onBack = viewModel::close)
    val focusManager = LocalFocusManager.current
    // The system keyboard is only used for the note.
    val typingNote = WindowInsets.isImeVisible
    val keyboard = LocalSoftwareKeyboardController.current
    DisposableEffect(Unit) {
        // Closing the editor must not leave the system keyboard behind.
        onDispose { keyboard?.hide() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(title(editor))) },
                navigationIcon = {
                    IconButton(onClick = viewModel::close) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close_without_saving))
                    }
                },
            )
        },
        modifier = Modifier.fillMaxSize(),
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DateAndTime(editor, viewModel)
                when (editor) {
                    is EditorState.Weight -> WeightFields(editor, viewModel)
                    is EditorState.Calories -> CalorieFields(editor, viewModel)
                }
            }
            val bottom = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
            val saveLabel = stringResource(saveLabel(editor))
            if (typingNote) {
                SaveKey(editor.canSave, { viewModel.save() }, bottom, saveLabel)
            } else {
                Keypad(
                    onKey = { focusManager.clearFocus(); viewModel.type(it) },
                    onBackspace = viewModel::backspace,
                    onClear = viewModel::clearInput,
                    saveEnabled = editor.canSave,
                    onSave = { viewModel.save() },
                    modifier = bottom,
                    saveLabel = saveLabel,
                )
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

@StringRes
private fun saveLabel(editor: EditorState): Int = if (editor.isNew) R.string.add else R.string.update

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateAndTime(editor: EditorState, viewModel: EditorViewModel) {
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    val today = editor.today

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(
            onClick = { pickingDate = true },
            label = { Text(Formats.relativeDate(editor.date, today).resolve()) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_calendar), null) },
        )
        if (editor is EditorState.Weight) {
            AssistChip(
                onClick = { pickingTime = true },
                label = { Text(Formats.time(editor.time)) },
            )
        }
    }

    if (pickingDate) {
        // The date picker works in UTC.
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = editor.date.toUtcMillis(),
            yearRange = 2000..today.year,
            selectableDates = remember(today) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) =
                        utcTimeMillis <= today.toUtcMillis()

                    override fun isSelectableYear(year: Int) = year <= today.year
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        picker.selectedDateMillis?.let {
                            viewModel.setDate(
                                Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                            )
                        }
                        pickingDate = false
                    }
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text(stringResource(R.string.cancel)) } },
        ) {
            DatePicker(picker)
        }
    }

    if (pickingTime && editor is EditorState.Weight) {
        val picker = rememberTimePickerState(
            initialHour = editor.time.hour,
            initialMinute = editor.time.minute,
            is24Hour = DateFormat.is24HourFormat(LocalContext.current),
        )
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setTime(picker.hour, picker.minute)
                        pickingTime = false
                    }
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(picker) },
        )
    }
}

private fun LocalDate.toUtcMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

@Composable
private fun WeightFields(editor: EditorState.Weight, viewModel: EditorViewModel) {
    val focusManager = LocalFocusManager.current
    fun select(field: NumberField) {
        focusManager.clearFocus()
        viewModel.selectField(field)
    }

    // Side by side, so that adding body fat pushes nothing behind the keypad.
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOfNotNull(
            Triple(NumberField.WEIGHT, stringResource(R.string.weight), editor.weight),
            editor.bodyFat?.let { Triple(NumberField.BODY_FAT, stringResource(R.string.body_fat), it) },
        ).forEach { (field, label, input) ->
            ExpressionField(
                label = label,
                field = field,
                input = input,
                active = editor.activeField == field,
                onSelect = { select(field) },
                onCursor = {
                    focusManager.clearFocus()
                    viewModel.moveCursor(field, it)
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
    // What this entry is compared with: the value being changed, or the one before it.
    val original = editor.original
    val reference = if (original != null) {
        stringResource(R.string.changing_saved_kg, Formats.kg(original.grams))
    } else {
        editor.previous?.let {
            Formats.lastWeight(it.grams, it.measuredAt.toLocalDate(), editor.today).resolve()
        }
    }
    reference?.let { ReferenceLine(it) }

    val noteFocus = remember { FocusRequester() }
    var focusNewNote by remember { mutableStateOf(false) }
    editor.note?.let { note ->
        OutlinedTextField(
            value = note,
            onValueChange = viewModel::setNote,
            label = { Text(stringResource(R.string.note)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(noteFocus),
        )
        if (focusNewNote) {
            LaunchedEffect(Unit) {
                noteFocus.requestFocus()
                focusNewNote = false
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (editor.bodyFat == null) {
            TextButton(onClick = { focusManager.clearFocus(); viewModel.addBodyFat() }) {
                Text(stringResource(R.string.add_body_fat))
            }
        } else {
            TextButton(onClick = viewModel::removeBodyFat) { Text(stringResource(R.string.remove_body_fat)) }
        }
        if (editor.note == null) {
            TextButton(onClick = { focusNewNote = true; viewModel.setNote("") }) {
                Text(stringResource(R.string.add_note))
            }
        } else {
            TextButton(onClick = { focusManager.clearFocus(); viewModel.setNote(null) }) {
                Text(stringResource(R.string.remove_note))
            }
        }
    }

    if (editor.canDelete) DeleteButton(stringResource(R.string.delete_weigh_in), viewModel::delete)
}

@Composable
private fun CalorieFields(editor: EditorState.Calories, viewModel: EditorViewModel) {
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
    val original = editor.original
    val reference = if (original != null) {
        stringResource(R.string.changing_saved_kcal, original.kcal)
    } else {
        editor.dayTotal?.let { stringResource(R.string.already_logged, it) }
    }
    reference?.let { ReferenceLine(it) }

    OutlinedTextField(
        value = editor.note,
        onValueChange = viewModel::setNote,
        label = { Text(stringResource(R.string.meal_optional)) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )

    if (editor.canDelete) DeleteButton(stringResource(R.string.delete_entry), viewModel::delete)
}

/** What the number is compared with: the saved value, or what came before. */
@Composable
private fun ReferenceLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun DeleteButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.error,
        ),
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
    ) {
        Icon(
            painterResource(R.drawable.ic_delete),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.IconSize),
        )
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(label)
    }
}
