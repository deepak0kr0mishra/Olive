package com.olive.diary.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/** Stores a 1-to-5 star rating for a habit on a specific 2027 date (`YYYY-MM-DD`). */
@Entity(
    tableName = "habit_ratings",
    primaryKeys = ["habit_id", "date_iso"],
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habit_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["profile_id", "date_iso"]),
    ],
)
data class HabitRatingEntity(
    @ColumnInfo(name = "habit_id")
    val habitId: Long,
    @ColumnInfo(name = "profile_id")
    val profileId: Long,
    @ColumnInfo(name = "date_iso")
    val dateIso: String,
    val rating: Int,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
