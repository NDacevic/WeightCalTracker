package dev.nebojsadacevic.weightcaltracker.ui.settings

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.AutoBackupSettings
import dev.nebojsadacevic.weightcaltracker.domain.BACKUPS_KEPT_RANGE
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.components.ButtonLook
import dev.nebojsadacevic.weightcaltracker.ui.components.OceanButton
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import java.time.LocalDate
import java.time.LocalTime

/** What the daily backup card can do (PLAN 7.3). */
internal class AutoBackupActions(
    val chooseFolder: () -> Unit,
    val backUpNow: () -> Unit,
    val turnOff: () -> Unit,
    val setTime: (hour: Int, minute: Int) -> Unit,
    /** A step or a typed number of backups to keep; null while what is typed is not one. */
    val setKept: (Int?) -> Unit,
)

/**
 * The daily backup: without a folder, what it does and a button to choose one; with one, the
 * folder, the time, how many are kept, how the last one went, and Back up now and Turn off.
 */
@Composable
internal fun AutoBackupCard(settings: AutoBackupSettings, today: LocalDate, actions: AutoBackupActions) {
    SettingsGroup(Modifier.testTag("daily backup")) {
        if (!settings.on) {
            SettingText(stringResource(R.string.daily_backup), stringResource(R.string.daily_backup_off_hint))
            OceanButton(
                stringResource(R.string.choose_folder),
                onClick = actions.chooseFolder,
                modifier = Modifier.fillMaxWidth().testTag("choose backup folder"),
            )
            return@SettingsGroup
        }
        FolderRow(settings.folderName, actions.chooseFolder)
        SettingsDivider()
        TimeRow(settings.time, actions.setTime)
        SettingsDivider()
        Stepper(
            stringResource(R.string.backups_kept), stringResource(R.string.backups_kept_hint), settings.keep,
            actions.setKept, actions.setKept, "backups kept", BACKUPS_KEPT_RANGE,
        )
        SettingsDivider()
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                Formats.lastBackup(settings.lastBackup, today).resolve(),
                style = OceanType.LabelSmall,
                color = Ocean.Mist,
                modifier = Modifier.testTag("last backup"),
            )
            settings.failure?.let {
                Text(
                    Formats.backupFailed(it, today).resolve(),
                    style = OceanType.LabelSmall,
                    color = Ocean.Rose,
                    modifier = Modifier.testTag("backup failure"),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OceanButton(
                stringResource(R.string.back_up_now),
                onClick = actions.backUpNow,
                modifier = Modifier.weight(1f).testTag("back up now"),
            )
            OceanButton(
                stringResource(R.string.turn_off),
                onClick = actions.turnOff,
                modifier = Modifier.weight(1f).testTag("turn off backup"),
                look = ButtonLook.DANGER,
            )
        }
    }
}

@Composable
private fun FolderRow(name: String?, onChange: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(R.drawable.ic_folder), contentDescription = null, tint = Ocean.Sky, modifier = Modifier.size(20.dp))
        SettingText(
            stringResource(R.string.daily_backup),
            name?.let { stringResource(R.string.backup_folder_is, it) }.orEmpty(),
            Modifier.weight(1f),
        )
        OceanButton(
            stringResource(R.string.change_folder),
            onClick = onChange,
            modifier = Modifier.testTag("change backup folder"),
            look = ButtonLook.SECONDARY,
        )
    }
}

/** The backup's time, which opens the system's clock to change it. */
@Composable
private fun TimeRow(time: LocalTime, onSet: (hour: Int, minute: Int) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingText(stringResource(R.string.backup_time), stringResource(R.string.backup_time_hint), Modifier.weight(1f))
        OceanButton(
            Formats.time(time),
            onClick = { picking = true },
            modifier = Modifier.testTag("backup time"),
            look = ButtonLook.SECONDARY,
        )
    }
    if (picking) {
        val picker = rememberTimePickerState(
            initialHour = time.hour,
            initialMinute = time.minute,
            is24Hour = DateFormat.is24HourFormat(LocalContext.current),
        )
        AlertDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSet(picker.hour, picker.minute)
                        picking = false
                    },
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(picker) },
        )
    }
}
