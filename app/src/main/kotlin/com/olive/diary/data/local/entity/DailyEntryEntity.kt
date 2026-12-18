package com.olive.diary.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Stores one daily diary page for a specific 2027 date (`YYYY-MM-DD`) belonging to a profile. */
@Entity(
    tableName = "daily_entries",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["profile_id"]),
        Index(value = ["profile_id", "date_iso"], unique = true),
    ],
)
data class DailyEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "profile_id")
    val profileId: Long,
    @ColumnInfo(name = "date_iso")
    val dateIso: String,
    val content: String,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
