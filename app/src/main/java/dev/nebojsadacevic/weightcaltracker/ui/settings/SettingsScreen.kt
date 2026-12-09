package dev.nebojsadacevic.weightcaltracker.ui.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.data.CALORIE_TARGET_RANGE
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import java.io.IOException
import java.time.LocalDate

/** Far more than any history or backup needs; guards against picking the wrong file. */
private const val MAX_FILE_BYTES = 20_000_000

/** Rows listed in the import summary before only their number is given. */
private const val LISTED_REJECTIONS = 5

@Composable
fun SettingsScreen(
    state: DataState,
    viewModel: DataViewModel,
    /** The daily calorie target; null when none is set. */
    calorieTarget: Int?,
    onCalorieTarget: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current.applicationContext
    val libra = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.openLibra { context.readFile(uri) }
    }
    val export = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) viewModel.export { context.writeFile(uri, it) }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.openBackup { context.readFile(uri) }
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        CalorieTargetField(calorieTarget, onCalorieTarget)
        HorizontalDivider()
        // File types are reported differently by each file app, so any file can be picked.
        Action("Import from Libra", "Add your weight history from a Libra export", !state.busy) {
            libra.launch(arrayOf("*/*"))
        }
        Action("Export backup", "Save all entries to a ZIP file", !state.busy) {
            export.launch("weightcaltracker-${LocalDate.now()}.zip")
        }
        Action("Restore backup", "Bring back entries from a ZIP file", !state.busy) {
            restore.launch(arrayOf("*/*"))
        }
        Text(
            "Your entries are stored only on this phone, and uninstalling the app deletes them. " +
                "Export a backup now and then, and keep a copy somewhere else.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }

    when (val dialog = state.dialog) {
        is DataDialog.Libra -> LibraDialog(
            dialog, viewModel::mergeLibra, viewModel::replaceWithLibra, viewModel::dismiss,
        )
        is DataDialog.Restore ->
            RestoreDialog(dialog, viewModel::merge, viewModel::replace, viewModel::dismiss)
        is DataDialog.Notice -> AlertDialog(
            onDismissRequest = viewModel::dismiss,
            title = { Text(dialog.title) },
            text = { Text(dialog.text) },
            confirmButton = { TextButton(onClick = viewModel::dismiss) { Text("OK") } },
        )
        null -> Unit
    }
}

/** The calories to eat per day, typed in; empty means no target. */
@Composable
private fun CalorieTargetField(target: Int?, onChange: (Int?) -> Unit) {
    var text by remember(target) { mutableStateOf(target?.toString() ?: "") }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { new ->
                text = new.filter(Char::isDigit).take(CALORIE_TARGET_RANGE.last.toString().length)
                // Empty, or too small to be a target, removes it.
                onChange(text.toIntOrNull()?.takeIf { it in CALORIE_TARGET_RANGE })
            },
            label = { Text("Daily calorie target") },
            suffix = { Text("kcal") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().testTag("calorie target field"),
        )
        Text(
            "How many calories you intend to eat per day. Today then shows what to eat today " +
                "for the recent average to reach it. Leave empty for none.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Action(title: String, detail: String, enabled: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(detail) },
        modifier = Modifier
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 64.dp),
    )
    HorizontalDivider()
}

@Composable
private fun LibraDialog(
    dialog: DataDialog.Libra,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
    onDismiss: () -> Unit,
) {
    val found = LogData(weighIns = dialog.file.weighIns)
    val new = dialog.additions.weighIns.size
    val rejected = dialog.file.rejected
    ChoiceDialog(
        title = "Import from Libra",
        mergeEffect = if (new == 0) {
            "The app already has all of these, so merging adds nothing."
        } else {
            "Keeps the weigh-ins in the app and adds $new. " +
                "Skips ${found.weighIns.size - new} at a date and time the app already has."
        },
        replaceEffect = if (dialog.currentWeighIns == 0) {
            "The app has no weigh-ins to remove."
        } else {
            "Removes ${count(dialog.currentWeighIns, "weigh-in", "weigh-ins")} from the app " +
                "and adds those in the file. Calories are not changed."
        },
        onMerge = onMerge,
        onReplace = onReplace,
        onDismiss = onDismiss,
    ) {
        dialog.file.warnings.forEach {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        Text("The file has ${describe(found)}.\n${range(found)}")
        val bodyFat = found.weighIns.count { it.bodyFatTenths != null }
        val notes = found.weighIns.count { it.note != null }
        Text("With body fat: $bodyFat\nWith a note: $notes")
        if (rejected.isNotEmpty()) {
            val listed = rejected.take(LISTED_REJECTIONS)
                .joinToString("") { "\nLine ${it.line}: ${it.reason}" }
            val more = if (rejected.size > LISTED_REJECTIONS) "\n…" else ""
            Text(
                "Rows that cannot be imported: ${rejected.size}$listed$more",
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun RestoreDialog(
    dialog: DataDialog.Restore,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
    onDismiss: () -> Unit,
) {
    ChoiceDialog(
        title = "Restore backup",
        mergeEffect = if (dialog.additions.isEmpty) {
            "The app already has all of these, so merging adds nothing."
        } else {
            "Keeps what is in the app and adds ${describe(dialog.additions)}. " +
                "Entries you changed or deleted since the backup may come back."
        },
        replaceEffect = if (dialog.current.isEmpty) {
            "The app has no entries to remove."
        } else {
            "Removes ${describe(dialog.current)} from the app, which then matches the backup."
        },
        onMerge = onMerge,
        onReplace = onReplace,
        onDismiss = onDismiss,
    ) {
        Text("The backup has ${describe(dialog.backup)}.\n${range(dialog.backup)}")
    }
}

/** Asks whether to merge a file with the app's entries or replace them with it. */
@Composable
private fun ChoiceDialog(
    title: String,
    mergeEffect: String,
    replaceEffect: String,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
    onDismiss: () -> Unit,
    /** What the file holds. */
    summary: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                summary()
                Button(onClick = onMerge, modifier = Modifier.fillMaxWidth()) { Text("Merge") }
                Text(mergeEffect, style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onReplace, modifier = Modifier.fillMaxWidth()) {
                    Text("Replace")
                }
                Text(replaceEffect, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun range(data: LogData): String {
    val first = data.firstDate ?: return ""
    val last = data.lastDate ?: return ""
    return "From ${Formats.date(first)} to ${Formats.date(last)}"
}

private fun Context.readFile(uri: Uri): ByteArray {
    val stream = contentResolver.openInputStream(uri) ?: throw IOException("Cannot open the file")
    val bytes = stream.use { it.readNBytes(MAX_FILE_BYTES + 1) }
    if (bytes.size > MAX_FILE_BYTES) throw IOException("The file is too large")
    return bytes
}

private fun Context.writeFile(uri: Uri, bytes: ByteArray) {
    // "wt" empties a file that is being overwritten.
    val stream = contentResolver.openOutputStream(uri, "wt")
        ?: throw IOException("Cannot write the file")
    stream.use { it.write(bytes) }
}
