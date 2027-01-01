package com.olive.diary.ui.settings

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.BuildConfig
import com.olive.diary.data.preferences.ThemeMode
import com.olive.diary.ui.components.DeviceCalendarPickerDialog
import com.olive.diary.ui.components.HairlineDivider
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveSectionHeader
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.theme.LocalOlivePalette
import com.olive.diary.ui.theme.paletteForTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current
    val context = LocalContext.current

    var showExportDialog by remember { mutableStateOf(false) }
    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }
    var pendingAutoBackupTreeUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCalendarAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.READ_CALENDAR] == true &&
            result[Manifest.permission.WRITE_CALENDAR] == true
        if (granted) {
            pendingCalendarAction?.invoke()
        }
        pendingCalendarAction = null
    }

    fun runWithCalendarPermission(action: () -> Unit) {
        if (viewModel.hasCalendarPermissions()) {
            action()
        } else {
            pendingCalendarAction = action
            calendarPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_CALENDAR,
                    Manifest.permission.WRITE_CALENDAR,
                ),
            )
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val passphrase = pendingExportPassphrase
        pendingExportPassphrase = null
        if (uri != null) {
            viewModel.exportBackupToUri(context, uri, passphrase)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.inspectBackupUri(context, uri)
        }
    }

    val autoBackupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            pendingAutoBackupTreeUri = uri
        }
    }

    val restoreFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            viewModel.restoreFromAutoBackupFolder(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        OliveTopBar(
            title = "Settings & Backup",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (state.statusMessage != null) {
                PaperCard(
                    borderColor = if (state.isErrorStatus) palette.error else palette.primary,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = state.statusMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (state.isErrorStatus) palette.error else palette.ink,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = viewModel::clearStatus) {
                            Text("OK", color = palette.primary)
                        }
                    }
                }
            }

            // Appearance Section (7 Paper & Dark Themes)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OliveSectionHeader(
                    title = "Appearance",
                    subtitle = "Choose your paper or dark charcoal theme",
                )
                PaperCard {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        val selected = state.themeMode == mode
                        val previewPalette = paletteForTheme(mode)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setThemeMode(mode) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(previewPalette.background)
                                    .border(1.dp, previewPalette.border, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(previewPalette.primary),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.ink,
                                )
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedInk,
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = OliveIcons.Check,
                                    contentDescription = "Selected",
                                    tint = palette.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (index < ThemeMode.entries.lastIndex) {
                            HairlineDivider()
                        }
                    }
                }
            }

            // Google Calendar Sync (per active Olive profile)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Google Calendar Sync",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.mutedInk,
                )
                PaperCard {
                    val activeProfile = state.activeProfile
                    val isLinked = activeProfile?.googleCalendarId != null
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (activeProfile != null) {
                                "Active Olive profile: \"${activeProfile.name}\". Connecting your Google account links calendar sync directly to this profile—all existing diary entries stay safe."
                            } else {
                                "Connect your Google Calendar account so reminders and daily events sync cleanly with Google Calendar."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedInk,
                        )

                        if (isLinked) {
                            Text(
                                text = "Connected: ${activeProfile.googleCalendarName ?: "Google Calendar"} (${activeProfile.googleAccountName ?: ""})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.primary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { runWithCalendarPermission { viewModel.syncCalendarRemindersNow() } },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, palette.border),
                                ) {
                                    Text("Sync Now", color = palette.primary)
                                }
                                OutlinedButton(
                                    onClick = { runWithCalendarPermission { viewModel.openCalendarPicker() } },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, palette.border),
                                ) {
                                    Text("Switch", color = palette.ink)
                                }
                            }
                            Text(
                                text = "Disconnect",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.error,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .clickable(onClick = viewModel::disconnectGoogleCalendar)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        } else {
                            Button(
                                onClick = { runWithCalendarPermission { viewModel.openCalendarPicker() } },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary,
                                ),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            ) {
                                Text("Connect Google Calendar")
                            }
                        }
                    }
                }
            }

            // Uninstall-Safe Backup & Encrypted Folder Sync
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Backup & Uninstall Protection",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.mutedInk,
                )
                PaperCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Olive asks Android to keep your private data on uninstall. Optionally link a folder for AES-256-GCM encrypted auto-backup—no readable diary text is ever written to Downloads.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedInk,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { autoBackupFolderLauncher.launch(null) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, palette.border),
                            ) {
                                Text(
                                    text = if (state.autoBackupTreeUri != null) "Change Folder" else "Set Encrypted Folder",
                                    color = palette.ink,
                                )
                            }
                            if (state.autoBackupTreeUri != null) {
                                OutlinedButton(
                                    onClick = viewModel::syncAutoBackupNow,
                                    modifier = Modifier.weight(0.75f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, palette.border),
                                ) {
                                    Text("Sync Now", color = palette.primary)
                                }
                            }
                        }

                        if (state.autoBackupTreeUri != null) {
                            val syncStatus = if (state.lastAutoBackupMs > 0L) {
                                val stamp = DateTimeFormatter.ofPattern("MMM d · HH:mm", Locale.getDefault())
                                    .withZone(ZoneId.systemDefault())
                                    .format(Instant.ofEpochMilli(state.lastAutoBackupMs))
                                "Encrypted folder active · Last synced $stamp"
                            } else {
                                "Encrypted auto-backup folder active"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = syncStatus,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "Unlink",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.error,
                                    modifier = Modifier
                                        .clickable(onClick = viewModel::clearAutoBackupFolder)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }

                        HairlineDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { showExportDialog = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary,
                                ),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            ) {
                                Text("Export File")
                            }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, palette.border),
                            ) {
                                Text("Restore File", color = palette.ink)
                            }
                        }

                        TextButton(
                            onClick = { restoreFolderLauncher.launch(null) },
                            modifier = Modifier.align(Alignment.End),
                        ) {
                            Text("Restore from Auto-Backup Folder →", color = palette.primary)
                        }
                    }
                }
            }

            // 100% Offline Privacy Note & App Version
            PaperCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "100% Offline & Private",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.ink,
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                        )
                    }
                    Text(
                        text = "All diary entries, habits, goals, images, and encrypted secret pages stay private on this device. Optional Google Calendar sync talks directly to your device's Calendar app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedInk,
                    )
                }
            }
        }
    }

    if (showExportDialog) {
        ExportOptionsDialog(
            onExport = { passphrase ->
                showExportDialog = false
                pendingExportPassphrase = passphrase
                val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.US)
                    .withZone(ZoneId.systemDefault())
                    .format(Instant.now())
                exportLauncher.launch("olive-2027-backup-$stamp.json")
            },
            onDismiss = { showExportDialog = false },
        )
    }

    when (val dialog = state.importDialog) {
        ImportDialogState.None -> Unit
        is ImportDialogState.NeedsPassphrase -> {
            ImportPassphraseDialog(
                error = dialog.error,
                onSubmit = { pass -> viewModel.submitImportPassphrase(dialog.rawContent, pass) },
                onDismiss = viewModel::dismissImportDialog,
            )
        }
        is ImportDialogState.ConfirmRestore -> {
            ConfirmRestoreDialog(
                preview = dialog.preview,
                onConfirm = { viewModel.confirmRestore(dialog.preview) },
                onDismiss = viewModel::dismissImportDialog,
            )
        }
    }

    pendingAutoBackupTreeUri?.let { treeUri ->
        AutoBackupPassphraseDialog(
            onConfirm = { passphrase ->
                pendingAutoBackupTreeUri = null
                viewModel.configureEncryptedAutoBackup(treeUri, passphrase)
            },
            onDismiss = { pendingAutoBackupTreeUri = null },
        )
    }

    if (state.showCalendarPicker) {
        DeviceCalendarPickerDialog(
            profileName = state.activeProfile?.name ?: "Personal",
            calendars = state.deviceCalendars,
            isLoading = state.isCalendarLoading,
            selectedCalendarId = state.activeProfile?.googleCalendarId,
            onSelect = viewModel::linkCalendarToActiveProfile,
            onDismiss = viewModel::dismissCalendarPicker,
        )
    }
}

@Composable
private fun AutoBackupPassphraseDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    var passphrase by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Encrypt Auto-Backup Folder",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Choose a passphrase (at least 4 characters). Olive encrypts your folder backup with AES-256-GCM so no readable diary text is stored.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedInk,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Encryption passphrase") },
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.mutedInk)
                    }
                    TextButton(
                        onClick = { onConfirm(passphrase) },
                        enabled = passphrase.trim().length >= 4,
                    ) {
                        Text("Enable", color = palette.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportOptionsDialog(
    onExport: (passphrase: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    var passphrase by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Export Backup",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Leave passphrase blank for a plain .json backup, or enter a passphrase to encrypt the file with AES-256-GCM.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedInk,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Optional passphrase") },
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.mutedInk)
                    }
                    TextButton(onClick = { onExport(passphrase.takeIf { it.isNotBlank() }) }) {
                        Text("Choose Location", color = palette.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportPassphraseDialog(
    error: String?,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    var passphrase by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Encrypted Backup",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Backup passphrase") },
                )
                if (error != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.error,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.mutedInk)
                    }
                    TextButton(
                        onClick = { onSubmit(passphrase) },
                        enabled = passphrase.isNotEmpty(),
                    ) {
                        Text("Unlock", color = palette.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmRestoreDialog(
    preview: com.olive.diary.data.backup.BackupPreview,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val dateLabel = remember(preview.exportedAtEpochMs) {
        DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm", Locale.getDefault())
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(preview.exportedAtEpochMs))
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Replace Current Diary Data?",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Backup from $dateLabel contains ${preview.profileCount} profile(s), ${preview.dailyEntryCount} daily entries, and ${preview.customPageCount} custom pages.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Confirming will overwrite your existing local profiles, daily entries, and custom pages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.error,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.mutedInk)
                    }
                    TextButton(onClick = onConfirm) {
                        Text("Replace & Restore", color = palette.primary)
                    }
                }
            }
        }
    }
}
