package com.olive.diary.ui.profiles

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.data.local.entity.ProfileEntity
import com.olive.diary.ui.components.DeviceCalendarPickerDialog
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.theme.LocalOlivePalette

@Composable
fun ProfilesScreen(
    viewModel: ProfilesViewModel,
    onBack: () -> Unit,
    onHiddenSecretPages: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current
    val swipeLeftThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    val currentHiddenAction by rememberUpdatedState(onHiddenSecretPages)

    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingProfile by remember { mutableStateOf<ProfileEntity?>(null) }
    var deletingProfile by remember { mutableStateOf<ProfileEntity?>(null) }
    var pendingCalendarProfile by remember { mutableStateOf<ProfileEntity?>(null) }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.READ_CALENDAR] == true &&
            result[Manifest.permission.WRITE_CALENDAR] == true
        val target = pendingCalendarProfile
        pendingCalendarProfile = null
        if (granted && target != null) {
            viewModel.openCalendarPickerForProfile(target)
        }
    }

    fun requestCalendarForProfile(profile: ProfileEntity) {
        if (viewModel.hasCalendarPermissions()) {
            viewModel.openCalendarPickerForProfile(profile)
        } else {
            pendingCalendarProfile = profile
            calendarPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_CALENDAR,
                    Manifest.permission.WRITE_CALENDAR,
                ),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .navigationBarsPadding()
            .pointerInput(swipeLeftThresholdPx) {
                var totalDragX = 0f
                var triggered = false
                detectHorizontalDragGestures(
                    onDragStart = {
                        totalDragX = 0f
                        triggered = false
                    },
                    onDragEnd = {
                        totalDragX = 0f
                        triggered = false
                    },
                    onDragCancel = {
                        totalDragX = 0f
                        triggered = false
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        totalDragX += dragAmount
                        if (!triggered && totalDragX <= -swipeLeftThresholdPx) {
                            triggered = true
                            currentHiddenAction()
                        }
                    },
                )
            },
    ) {
        OliveTopBar(
            title = "Profiles",
            subtitle = "Each profile is completely separate",
            onBack = onBack,
            actions = {
                IconButton(onClick = { showCreateDialog = true }) {
                    Icon(
                        imageVector = OliveIcons.Plus,
                        contentDescription = "New profile",
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.linkMessage != null) {
                item {
                    PaperCard(borderColor = palette.primary) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = state.linkMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.ink,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = viewModel::clearLinkMessage) {
                                Text("OK", color = palette.primary)
                            }
                        }
                    }
                }
            }
            items(state.profiles, key = { it.id }) { profile ->
                val isActive = profile.id == state.activeProfileId
                ProfileRow(
                    profile = profile,
                    isActive = isActive,
                    canDelete = state.profiles.size > 1,
                    onSelect = {
                        viewModel.switchProfile(profile.id)
                        onBack()
                    },
                    onConnectCalendar = { requestCalendarForProfile(profile) },
                    onDisconnectCalendar = { viewModel.disconnectCalendar(profile.id) },
                    onRename = { renamingProfile = profile },
                    onDelete = { deletingProfile = profile },
                )
            }
        }
    }

    val calendarProfile = state.linkingProfile
    if (calendarProfile != null) {
        DeviceCalendarPickerDialog(
            profileName = calendarProfile.name,
            calendars = state.deviceCalendars,
            isLoading = state.isLoadingCalendars,
            selectedCalendarId = calendarProfile.googleCalendarId,
            onSelect = { cal -> viewModel.linkCalendarToProfile(calendarProfile.id, cal) },
            onDismiss = viewModel::dismissCalendarPicker,
        )
    }

    if (showCreateDialog) {
        ProfileNameDialog(
            dialogTitle = "New Profile",
            initialName = "",
            confirmLabel = "Create",
            onConfirm = { name ->
                viewModel.createProfile(name)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false },
        )
    }

    val toRename = renamingProfile
    if (toRename != null) {
        ProfileNameDialog(
            dialogTitle = "Rename Profile",
            initialName = toRename.name,
            confirmLabel = "Save",
            onConfirm = { newName ->
                viewModel.renameProfile(toRename.id, newName)
                renamingProfile = null
            },
            onDismiss = { renamingProfile = null },
        )
    }

    val toDelete = deletingProfile
    if (toDelete != null) {
        Dialog(onDismissRequest = { deletingProfile = null }) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.background,
                border = BorderStroke(1.dp, palette.border),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Delete profile \"${toDelete.name}\"?",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "All 2027 entries, custom pages, and the secret page for this profile will be permanently deleted.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedInk,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { deletingProfile = null }) {
                            Text("Cancel", color = palette.mutedInk)
                        }
                        TextButton(
                            onClick = {
                                viewModel.deleteProfile(toDelete.id)
                                deletingProfile = null
                            },
                        ) {
                            Text("Delete", color = palette.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileRow(
    profile: ProfileEntity,
    isActive: Boolean,
    canDelete: Boolean,
    onSelect: () -> Unit,
    onConnectCalendar: () -> Unit,
    onDisconnectCalendar: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val initial = profile.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"

    PaperCard(
        borderColor = if (isActive) palette.primary else palette.border,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (isActive) palette.primary else palette.background)
                    .border(1.dp, if (isActive) palette.primary else palette.border, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isActive) palette.onPrimary else palette.ink,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isActive) {
                    Text(
                        text = "Active",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.primary,
                    )
                }
                val linkedAccount = profile.googleAccountName
                if (!linkedAccount.isNullOrBlank()) {
                    Text(
                        text = "Google Calendar · $linkedAccount",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text(
                        text = if (profile.googleCalendarId != null) "Switch Calendar" else "Connect Google",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onConnectCalendar)
                            .padding(vertical = 2.dp),
                    )
                    if (profile.googleCalendarId != null) {
                        Text(
                            text = "Unlink",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.error,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onDisconnectCalendar)
                                .padding(vertical = 2.dp),
                        )
                    }
                }
            }
            IconButton(onClick = onRename) {
                Icon(
                    imageVector = OliveIcons.Edit,
                    contentDescription = "Rename profile",
                    tint = palette.mutedInk,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = OliveIcons.Trash,
                        contentDescription = "Delete profile",
                        tint = palette.mutedInk,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileNameDialog(
    dialogTitle: String,
    initialName: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    var draft by remember(initialName) { mutableStateOf(initialName) }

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
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Profile name") },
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
                        onClick = { onConfirm(draft) },
                        enabled = draft.trim().isNotEmpty(),
                    ) {
                        Text(confirmLabel, color = palette.primary)
                    }
                }
            }
        }
    }
}
