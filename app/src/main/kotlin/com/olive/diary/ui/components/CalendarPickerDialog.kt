package com.olive.diary.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.olive.diary.data.calendar.DeviceCalendar
import com.olive.diary.data.calendar.GoogleCalendarSyncManager
import com.olive.diary.ui.theme.LocalOlivePalette

/** Calm paper dialog listing available device & Google account calendars to link to an Olive profile. */
@Composable
fun DeviceCalendarPickerDialog(
    profileName: String,
    calendars: List<DeviceCalendar>,
    isLoading: Boolean,
    selectedCalendarId: Long?,
    onSelect: (DeviceCalendar) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current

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
                    text = "Connect Google Calendar",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Links to profile \"$profileName\" without changing or deleting any existing diary data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedInk,
                )
                Spacer(modifier = Modifier.height(14.dp))

                when {
                    isLoading -> {
                        Text(
                            text = "Loading calendars on this device…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.mutedInk,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                    calendars.isEmpty() -> {
                        Text(
                            text = "No Google or writable device calendars were found. Make sure the Google Calendar app is installed and signed in to your Google account on this phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedInk,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(calendars, key = { it.calendarId }) { cal ->
                                val isSelected = cal.calendarId == selectedCalendarId
                                val isGoogle = cal.accountType == GoogleCalendarSyncManager.GOOGLE_ACCOUNT_TYPE
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) palette.surfaceCard else palette.background)
                                        .border(
                                            width = 1.dp,
                                            color = if (isSelected) palette.primary else palette.border,
                                            shape = RoundedCornerShape(8.dp),
                                        )
                                        .clickable { onSelect(cal) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cal.displayName,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.Medium,
                                            ),
                                            color = palette.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val accountLabel = buildString {
                                            if (cal.accountName.isNotBlank()) append(cal.accountName)
                                            if (isGoogle) {
                                                if (isNotEmpty()) append(" · ")
                                                append("Google")
                                            }
                                            if (cal.isPrimary) {
                                                if (isNotEmpty()) append(" · ")
                                                append("Primary")
                                            }
                                        }
                                        if (accountLabel.isNotEmpty()) {
                                            Text(
                                                text = accountLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.mutedInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Text(
                                            text = "Linked",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primary,
                                            modifier = Modifier.padding(start = 8.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = palette.mutedInk)
                    }
                }
            }
        }
    }
}
