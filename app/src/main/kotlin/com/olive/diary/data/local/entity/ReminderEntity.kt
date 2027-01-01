package com.olive.diary.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Represents a profile-isolated local reminder scheduled for any date and time. */
@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["profile_id", "trigger_at_millis"])],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "profile_id")
    val profileId: Long,
    val title: String,
    val note: String = "",
    @ColumnInfo(name = "date_iso")
    val dateIso: String,
    val hour: Int,
    val minute: Int,
    @ColumnInfo(name = "trigger_at_millis")
    val triggerAtMillis: Long,
    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean = true,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "calendar_event_id")
    val calendarEventId: Long? = null,
)
