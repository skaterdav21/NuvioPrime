package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.core.prime.FullBackupCrypto
import com.nuvio.tv.livetv.sync.LiveTvBackupFile
import com.nuvio.tv.livetv.ui.LiveTvSettingsViewModel
import com.nuvio.tv.livetv.ui.TextInputDialog
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.theme.NuvioTheme
import java.text.DateFormat
import java.util.Date

/** The full backup's rows, first in Backups (SharingSettingsContent). */
internal fun LazyListScope.fullBackupItems(modifier: Modifier, withPhone: Boolean, onSave: () -> Unit, onPhone: () -> Unit) {
    item(key = "full_backup_about") { SettingsNote(stringResource(R.string.full_backup_about), modifier) }
    item(key = "full_backup_save") {
        SettingsActionRow(stringResource(R.string.full_backup_save), stringResource(R.string.full_backup_save_sub), onClick = onSave, modifier = modifier)
    }
    if (withPhone) item(key = "full_backup_phone") {
        SettingsActionRow(stringResource(R.string.full_backup_phone), stringResource(R.string.full_backup_phone_sub), onClick = onPhone, modifier = modifier)
    }
}

/** Asks for a new backup PIN, then saves the full backup on this TV ([withPhone]: gives it to the phone). */
@Composable
internal fun FullBackupMakeDialog(live: LiveTvSettingsViewModel, withPhone: Boolean, onMessage: (String) -> Unit, onDismiss: () -> Unit, vm: FullBackupViewModel = hiltViewModel()) {
    val context = LocalContext.current
    var bad by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<String?>(null) }
    val pin = chosen
    if (pin == null) {
        TextInputDialog(
            title = stringResource(if (bad) R.string.full_backup_pin_rule else R.string.full_backup_pin_new),
            initial = "", hint = stringResource(R.string.full_backup_pin_hint), confirmLabel = stringResource(R.string.iptv_settings_next),
            numeric = true, maxLength = FullBackupCrypto.MAX_PIN, onDismiss = onDismiss,
            onConfirm = {
                if (!FullBackupCrypto.isValidPin(it)) bad = true
                else if (withPhone) chosen = it
                else {
                    onMessage(context.getString(R.string.full_backup_saving))
                    vm.saveOnTv(it) { where -> onMessage(if (where != null) context.getString(R.string.iptv_backup_saved_to, where) else context.getString(R.string.iptv_backup_save_failed)) }
                    onDismiss()
                }
            }
        )
    } else {
        BackupPhoneDialog(viewModel = live, onBackup = { onDismiss() }, onDismiss = onDismiss, make = { vm.make(pin) })
    }
}

/** Asks for a full backup's PIN, puts everything back, and says how it goes; the app starts again by itself at the end. */
@Composable
internal fun FullBackupRestoreDialog(backup: LiveTvBackupFile.Backup, onDismiss: () -> Unit, vm: FullBackupViewModel = hiltViewModel()) {
    val context = LocalContext.current
    var working by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<FullBackupViewModel.Problem?>(null) }
    val made = remember(backup) {
        if (backup.createdAt <= 0) "" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, context.settingsLocale).format(Date(backup.createdAt))
    }
    if (!working && (problem == null || problem == FullBackupViewModel.Problem.WRONG_PIN)) {
        TextInputDialog(
            title = stringResource(if (problem == null) R.string.full_backup_pin_enter else R.string.iptv_settings_wrong_pin_try_again),
            initial = "", hint = stringResource(R.string.full_backup_pin_hint), confirmLabel = stringResource(R.string.iptv_backup_restore_confirm_button),
            numeric = true, maxLength = FullBackupCrypto.MAX_PIN, onDismiss = onDismiss,
            onConfirm = { pin ->
                working = true
                vm.restore(backup, pin) { problem = it; working = false }
            }
        )
        return
    }
    NuvioDialog(
        onDismiss = { if (!working) onDismiss() },
        title = stringResource(if (working) R.string.full_backup_restoring else R.string.full_backup_restore_failed),
        subtitle = stringResource(R.string.full_backup_from, backup.device.ifBlank { "?" }, made),
        width = 560.dp
    ) {
        Text(
            text = stringResource(
                when {
                    working -> R.string.full_backup_restoring_sub
                    problem == FullBackupViewModel.Problem.UNREADABLE -> R.string.full_backup_unreadable
                    else -> R.string.full_backup_restore_failed_sub
                }
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = NuvioTheme.colors.TextSecondary,
            modifier = Modifier.fillMaxWidth()
        )
        if (!working) SettingsDialogActionRow { SettingsDialogActionButton(text = stringResource(R.string.action_close), onClick = onDismiss) }
    }
}
