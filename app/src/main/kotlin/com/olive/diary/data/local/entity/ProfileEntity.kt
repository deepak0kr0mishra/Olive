package com.olive.diary.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

/** Represents an isolated diary profile with its own 2027 entries, custom pages, pins, and secret pages. */
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "sync_id")
    val syncId: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = createdAt,
    @ColumnInfo(name = "google_account_name")
    val googleAccountName: String? = null,
    @ColumnInfo(name = "google_calendar_id")
    val googleCalendarId: Long? = null,
    @ColumnInfo(name = "google_calendar_name")
    val googleCalendarName: String? = null,
)
