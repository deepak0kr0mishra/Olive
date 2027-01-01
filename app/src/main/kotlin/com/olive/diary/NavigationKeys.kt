package com.olive.diary

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object Home : NavKey

@Serializable data object Journal : NavKey

@Serializable data class DailyEditor(val dateIso: String) : NavKey

@Serializable data class CustomPageEditor(val pageId: Long) : NavKey

@Serializable data object CustomPagesList : NavKey

@Serializable data object HabitsGoals : NavKey

@Serializable data object Statistics : NavKey

@Serializable data object RatingsDashboard : NavKey

@Serializable data object SecretPage : NavKey

@Serializable data object Profiles : NavKey

@Serializable data object Settings : NavKey

@Serializable data object BookReader : NavKey

@Serializable data object Reminders : NavKey

@Serializable data object Search : NavKey
