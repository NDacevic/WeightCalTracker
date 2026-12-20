package dev.nebojsadacevic.weightcaltracker.ui.settings

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.data.LibraWarning
import dev.nebojsadacevic.weightcaltracker.data.RejectReason
import dev.nebojsadacevic.weightcaltracker.ui.UiText
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.uiPlural
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.data.Backup
import dev.nebojsadacevic.weightcaltracker.domain.AutoBackupSettings
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalSettings
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalUiState
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalViewModel
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatisticsUiState
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatisticsViewModel
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.nebojsadacevic.weightcaltracker.ui.components.OceanCard
import dev.nebojsadacevic.weightcaltracker.ui.components.SectionHeader
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import java.time.LocalDate

/** Rows listed in the import summary before only their number is given. */
private const val LISTED_REJECTIONS = 5

/**
 * The settings: the goal, the trend and calorie settings behind Graph and Home (null [goal]
 * and [statistics] while they load), then the daily backup (null [autoBackup] while it loads),
 * importing, backing up and restoring the data. Each group is a card under its name
 * (settings redesign).
 */
@Composable
fun SettingsScreen(
    state: DataState,
    viewModel: SettingsViewModel,
    autoBackup: AutoBackupSettings?,
    today: LocalDate,
    goal: GoalUiState?,
    goalViewModel: GoalViewModel,
    statistics: StatisticsUiState?,
    statsViewModel: StatisticsViewModel,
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
    val backupFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.useBackupFolder(uri.toString())
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        goal?.let { GoalSettings(it, goalViewModel::setGoal, goalViewModel::endGoal) }
        if (statistics != null) {
            Section(R.string.trend) { TrendSettingsCard(statistics, statsViewModel) }
            Section(R.string.calories) { CalorieSettingsCard(statistics, statsViewModel) }
        }
        Section(R.string.data) {
            autoBackup?.let {
                AutoBackupCard(
                    it,
                    today,
                    AutoBackupActions(
                        chooseFolder = { backupFolder.launch(null) },
                        backUpNow = viewModel::backUpNow,
                        turnOff = viewModel::turnOffAutoBackup,
                        setTime = viewModel::setBackupTime,
                        setKept = viewModel::setBackupsKept,
                    ),
                )
            }
            DataCard(
                busy = state.busy,
                // File types are reported differently by each file app, so any file can be picked.
                onImportLibra = { libra.launch(arrayOf("*/*")) },
                onExport = { export.launch(viewModel.exportFileName()) },
                onRestore = { restore.launch(arrayOf("*/*")) },
            )
            Text(
                stringResource(R.string.data_safety_note),
                style = OceanType.LabelSmall,
                color = Ocean.Mist,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    when (val dialog = state.dialog) {
        is DataDialog.Libra -> LibraDialog(
            dialog, viewModel::mergeLibra, viewModel::replaceWithLibra, viewModel::dismiss,
        )
        is DataDialog.Restore ->
            RestoreDialog(dialog, viewModel::merge, viewModel::replace, viewModel::dismiss)
        is DataDialog.Notice -> AlertDialog(
            onDismissRequest = viewModel::dismiss,
            title = { Text(dialog.title.resolve()) },
            text = { Text(dialog.text.resolve()) },
            confirmButton = { TextButton(onClick = viewModel::dismiss) { Text(stringResource(R.string.ok)) } },
        )
        null -> Unit
    }
}

/** A group of settings under its name in sky blue, with a hairline after the name. */
@Composable
private fun Section(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(stringResource(title), modifier = Modifier.semantics { heading() })
        content()
    }
}

/** Importing from Libra, exporting a backup and restoring one, in one card. */
@Composable
private fun DataCard(busy: Boolean, onImportLibra: () -> Unit, onExport: () -> Unit, onRestore: () -> Unit) {
    OceanCard(padding = 0.dp, spacing = 0.dp) {
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = Ocean.Sky, trackColor = Ocean.Abyss)
        }
        DataRow(
            R.drawable.ic_upload_file, stringResource(R.string.import_from_libra),
            stringResource(R.string.import_from_libra_detail), !busy, onImportLibra,
        )
        SettingsDivider(Modifier.padding(horizontal = 16.dp))
        DataRow(
            R.drawable.ic_download, stringResource(R.string.export_backup),
            stringResource(R.string.export_backup_detail), !busy, onExport,
        )
        SettingsDivider(Modifier.padding(horizontal = 16.dp))
        DataRow(
            R.drawable.ic_history, stringResource(R.string.restore_backup),
            stringResource(R.string.restore_backup_detail), !busy, onRestore,
        )
    }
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
        title = stringResource(R.string.import_from_libra),
        mergeEffect = if (new == 0) {
            stringResource(R.string.merge_adds_nothing)
        } else {
            stringResource(R.string.libra_merge_effect, new, found.weighIns.size - new)
        },
        replaceEffect = if (dialog.currentWeighIns == 0) {
            stringResource(R.string.libra_nothing_to_remove)
        } else {
            uiText(R.string.libra_replace_effect, uiPlural(R.plurals.weigh_ins, dialog.currentWeighIns)).resolve()
        },
        onMerge = onMerge,
        onReplace = onReplace,
        onDismiss = onDismiss,
    ) {
        dialog.file.warnings.forEach {
            Text(libraWarning(it).resolve(), color = MaterialTheme.colorScheme.error)
        }
        Text(lines(uiText(R.string.file_has, describe(found)), range(found)))
        val bodyFat = found.weighIns.count { it.bodyFatTenths != null }
        val notes = found.weighIns.count { it.note != null }
        Text(lines(uiText(R.string.with_body_fat, bodyFat), uiText(R.string.with_a_note, notes)))
        if (rejected.isNotEmpty()) {
            val listed = rejected.take(LISTED_REJECTIONS)
                .map { uiText(R.string.rejected_line, it.line, rejectReason(it.reason)) }
            val more = if (rejected.size > LISTED_REJECTIONS) listOf(UiText.Raw("…")) else emptyList()
            Text(
                lines(*(listOf(uiText(R.string.rows_rejected, rejected.size)) + listed + more).toTypedArray()),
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
        title = stringResource(R.string.restore_backup),
        mergeEffect = if (dialog.additions.isEmpty) {
            stringResource(R.string.merge_adds_nothing)
        } else {
            uiText(R.string.restore_merge_effect, describe(dialog.additions)).resolve()
        },
        replaceEffect = if (dialog.current.isEmpty) {
            stringResource(R.string.restore_nothing_to_remove)
        } else {
            uiText(R.string.restore_replace_effect, describe(dialog.current)).resolve()
        },
        onMerge = onMerge,
        onReplace = onReplace,
        onDismiss = onDismiss,
    ) {
        Text(lines(uiText(R.string.backup_has, describe(dialog.backup)), range(dialog.backup)))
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
                Button(onClick = onMerge, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.merge)) }
                Text(mergeEffect, style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onReplace, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.replace))
                }
                Text(replaceEffect, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The dates the entries span, or null without entries. */
private fun range(data: LogData): UiText? {
    val first = data.firstDate ?: return null
    val last = data.lastDate ?: return null
    return uiText(R.string.date_range, Formats.date(first), Formats.date(last))
}

/** [texts] one per line, leaving out the missing ones. */
@Composable
private fun lines(vararg texts: UiText?): String = texts.filterNotNull().map { it.resolve() }.joinToString("\n")

private fun libraWarning(warning: LibraWarning): UiText = when (warning) {
    is LibraWarning.OtherVersion -> uiText(
        R.string.libra_other_version, warning.expected,
        warning.found ?: uiText(R.string.libra_version_none),
    )
    is LibraWarning.OtherUnits -> uiText(
        R.string.libra_other_units, warning.expected,
        warning.found ?: uiText(R.string.libra_units_none),
    )
    is LibraWarning.BodyFatLeftOut -> uiPlural(R.plurals.libra_body_fat_left_out, warning.rows)
}

private fun rejectReason(reason: RejectReason): UiText = when (reason) {
    RejectReason.UNREADABLE_DATE -> uiText(R.string.reject_unreadable_date)
    RejectReason.UNREADABLE_WEIGHT -> uiText(R.string.reject_unreadable_weight)
}

private fun Context.readFile(uri: Uri): ByteArray {
    val stream = contentResolver.openInputStream(uri) ?: throw FileProblem(R.string.cannot_open_file)
    val bytes = stream.use { it.readNBytes(Backup.MAX_FILE_BYTES + 1) }
    if (bytes.size > Backup.MAX_FILE_BYTES) throw FileProblem(R.string.file_too_large)
    return bytes
}

private fun Context.writeFile(uri: Uri, bytes: ByteArray) {
    // "wt" empties a file that is being overwritten.
    val stream = contentResolver.openOutputStream(uri, "wt")
        ?: throw FileProblem(R.string.cannot_write_file)
    stream.use { it.write(bytes) }
}
