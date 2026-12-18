package com.olive.diary.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Represents a date-bounded goal that appears on daily pages strictly within [startDateIso]..[endDateIso]. */
@Entity(
    tableName = "goals",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["profile_id"])],
)
data class GoalEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "profile_id")
    val profileId: Long,
    val title: String,
    @ColumnInfo(name = "start_date_iso")
    val startDateIso: String,
    @ColumnInfo(name = "end_date_iso")
    val endDateIso: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)
