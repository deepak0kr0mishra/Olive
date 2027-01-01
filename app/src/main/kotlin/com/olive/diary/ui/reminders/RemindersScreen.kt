package com.olive.diary.ui.reminders

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.data.local.entity.ReminderEntity
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.theme.LocalOlivePalette
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun RemindersScreen(
    viewModel: RemindersViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.syncToGoogleCalendarNow()
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<ReminderEntity?>(null) }
    var pendingSaveAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        pendingSaveAction?.invoke()
        pendingSaveAction = null
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingSaveAction = action
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        action()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .navigationBarsPadding(),
    ) {
        OliveTopBar(
            title = "Reminders",
            subtitle = "Set for any date & exact time",
            onBack = onBack,
            actions = {
                IconButton(onClick = { showCreateDialog = true }) {
                    Icon(
                        imageVector = OliveIcons.Plus,
                        contentDescription = "New reminder",
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.linkedCalendarAccount != null) {
                item {
                    PaperCard(borderColor = palette.primary) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Google Calendar Auto-Sync On",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.ink,
                                )
                                Text(
                                    text = "${state.linkedCalendarName ?: "Calendar"} (${state.linkedCalendarAccount}) · Always auto-synced",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.mutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "Auto ✓",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            }

            if (!viewModel.canScheduleExactAlarms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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
                                text = "Allow exact alarms in Android Settings for minute-accurate triggers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.ink,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    runCatching { context.startActivity(intent) }
                                },
                            ) {
                                Text("Allow", color = palette.primary)
                            }
                        }
                    }
                }
            }

            if (state.upcoming.isEmpty() && state.pastOrDisabled.isEmpty()) {
                item {
                    PaperCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "No reminders yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.ink,
                            )
                            Text(
                                text = "Schedule offline reminders for any date and any time—journal prompts, habits, goals, or bills.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedInk,
                            )
                            Button(
                                onClick = { showCreateDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary,
                                ),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            ) {
                                Text("+ New Reminder")
                            }
                        }
                    }
                }
            }

            if (state.upcoming.isNotEmpty()) {
                item {
                    Text(
                        text = "Upcoming (${state.upcoming.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.mutedInk,
                    )
                }
                items(state.upcoming, key = { it.id }) { rem ->
                    ReminderRowCard(
                        reminder = rem,
                        onToggle = { enabled ->
                            if (enabled) {
                                runWithNotificationPermission { viewModel.toggleReminder(rem.id, true) }
                            } else {
                                viewModel.toggleReminder(rem.id, false)
                            }
                        },
                        onEdit = { editingReminder = rem },
                        onDelete = { viewModel.deleteReminder(rem.id) },
                    )
                }
            }

            if (state.pastOrDisabled.isNotEmpty()) {
                item {
                    Text(
                        text = "Completed / Paused (${state.pastOrDisabled.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.mutedInk,
                    )
                }
                items(state.pastOrDisabled, key = { it.id }) { rem ->
                    ReminderRowCard(
                        reminder = rem,
                        onToggle = { enabled ->
                            if (enabled) {
                                runWithNotificationPermission { viewModel.toggleReminder(rem.id, true) }
                            } else {
                                viewModel.toggleReminder(rem.id, false)
                            }
                        },
                        onEdit = { editingReminder = rem },
                        onDelete = { viewModel.deleteReminder(rem.id) },
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        ReminderEditorDialog(
            dialogTitle = "New Reminder",
            initialTitle = "",
            initialNote = "",
            initialDate = LocalDate.now(),
            initialHour = (LocalTime.now().hour + 1).coerceAtMost(23),
            initialMinute = 0,
            confirmLabel = "Save",
            onConfirm = { title, note, date, hour, minute ->
                showCreateDialog = false
                runWithNotificationPermission {
                    viewModel.createReminder(title, note, date, hour, minute)
                }
            },
            onDismiss = { showCreateDialog = false },
        )
    }

    editingReminder?.let { existing ->
        val parsedDate = runCatching { LocalDate.parse(existing.dateIso) }.getOrElse { LocalDate.now() }
        ReminderEditorDialog(
            dialogTitle = "Edit Reminder",
            initialTitle = existing.title,
            initialNote = existing.note,
            initialDate = parsedDate,
            initialHour = existing.hour,
            initialMinute = existing.minute,
            confirmLabel = "Update",
            onConfirm = { title, note, date, hour, minute ->
                editingReminder = null
                runWithNotificationPermission {
                    viewModel.updateReminder(
                        reminderId = existing.id,
                        title = title,
                        note = note,
                        date = date,
                        hour = hour,
                        minute = minute,
                        isEnabled = true,
                    )
                }
            },
            onDismiss = { editingReminder = null },
        )
    }
}

@Composable
private fun ReminderRowCard(
    reminder: ReminderEntity,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()) }
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    val parsedDate = remember(reminder.dateIso) {
        runCatching { LocalDate.parse(reminder.dateIso) }.getOrNull()
    }
    val timeStr = remember(reminder.hour, reminder.minute) {
        LocalTime.of(reminder.hour.coerceIn(0, 23), reminder.minute.coerceIn(0, 59)).format(timeFmt)
    }

    PaperCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val calTag = if (reminder.calendarEventId != null) " · Google Calendar ✓" else ""
                Text(
                    text = "${parsedDate?.format(dateFmt) ?: reminder.dateIso} · $timeStr$calTag",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.primary,
                )
                if (reminder.note.isNotBlank()) {
                    Text(
                        text = reminder.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Switch(
                checked = reminder.isEnabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.onPrimary,
                    checkedTrackColor = palette.primary,
                ),
            )
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = OliveIcons.Trash,
                    contentDescription = "Delete reminder",
                    tint = palette.mutedInk,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun ReminderEditorDialog(
    dialogTitle: String,
    initialTitle: String,
    initialNote: String,
    initialDate: LocalDate,
    initialHour: Int,
    initialMinute: Int,
    confirmLabel: String,
    onConfirm: (title: String, note: String, date: LocalDate, hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    var title by remember { mutableStateOf(initialTitle) }
    var note by remember { mutableStateOf(initialNote) }
    var year by remember { mutableIntStateOf(initialDate.year) }
    var month by remember { mutableIntStateOf(initialDate.monthValue) }
    var day by remember { mutableIntStateOf(initialDate.dayOfMonth) }
    var hour by remember { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var minute by remember { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }

    val maxDay = YearMonth.of(year, month).lengthOfMonth()
    if (day > maxDay) day = maxDay

    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    val selectedTimeStr = LocalTime.of(hour, minute).format(timeFmt)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(text = dialogTitle, style = MaterialTheme.typography.titleMedium, color = palette.ink)

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Reminder title") },
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Note (optional)") },
                )

                Text(text = "Date (any year)", style = MaterialTheme.typography.labelSmall, color = palette.mutedInk)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val monthName = YearMonth.of(year, month).month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                    StepPill(
                        text = monthName,
                        onPrev = { month = if (month > 1) month - 1 else 12 },
                        onNext = { month = if (month < 12) month + 1 else 1 },
                        modifier = Modifier.weight(1f),
                    )
                    StepPill(
                        text = day.toString(),
                        onPrev = { day = if (day > 1) day - 1 else maxDay },
                        onNext = { day = if (day < maxDay) day + 1 else 1 },
                        modifier = Modifier.weight(0.9f),
                    )
                    StepPill(
                        text = year.toString(),
                        onPrev = { year = (year - 1).coerceAtLeast(2025) },
                        onNext = { year = (year + 1).coerceAtMost(2040) },
                        modifier = Modifier.weight(1.1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "Time", style = MaterialTheme.typography.labelSmall, color = palette.mutedInk)
                    Text(
                        text = selectedTimeStr,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primary,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StepPill(
                        text = String.format(Locale.US, "%02dh", hour),
                        onPrev = { hour = (hour + 23) % 24 },
                        onNext = { hour = (hour + 1) % 24 },
                        modifier = Modifier.weight(1f),
                    )
                    StepPill(
                        text = String.format(Locale.US, "%02dm", minute),
                        onPrev = { minute = (minute + 59) % 60 },
                        onNext = { minute = (minute + 1) % 60 },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Quick time presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("9 AM" to (9 to 0), "2 PM" to (14 to 0), "8 PM" to (20 to 0), "10 PM" to (22 to 0)).forEach { (lbl, hm) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.surfaceCard)
                                .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                                .clickable {
                                    hour = hm.first
                                    minute = hm.second
                                }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = lbl, style = MaterialTheme.typography.labelSmall, color = palette.ink)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.mutedInk)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirm(
                                title,
                                note,
                                LocalDate.of(year, month, day),
                                hour,
                                minute,
                            )
                        },
                        enabled = title.trim().isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    ) {
                        Text(confirmLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepPill(
    text: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(palette.surfaceCard)
            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "−",
            style = MaterialTheme.typography.titleMedium,
            color = palette.primary,
            modifier = Modifier
                .clickable(onClick = onPrev)
                .padding(horizontal = 6.dp, vertical = 4.dp),
        )
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = palette.ink, maxLines = 1)
        Text(
            text = "+",
            style = MaterialTheme.typography.titleMedium,
            color = palette.primary,
            modifier = Modifier
                .clickable(onClick = onNext)
                .padding(horizontal = 6.dp, vertical = 4.dp),
        )
    }
}
