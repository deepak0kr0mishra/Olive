package com.olive.diary.ui.trackers

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.ui.components.AnimatedStarRatingRow
import com.olive.diary.ui.components.HairlineDivider
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.components.OliveEmptyState
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveSegmentedTabs
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.theme.LocalOlivePalette
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private enum class TrackerTab(val label: String) {
    HABITS("Habits"),
    GOALS("Goals"),
}

@Composable
fun HabitsGoalsScreen(
    viewModel: HabitsGoalsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current

    var selectedTab by remember { mutableStateOf(TrackerTab.HABITS) }
    var showCreateHabit by remember { mutableStateOf(false) }
    var renamingHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var deletingHabit by remember { mutableStateOf<HabitEntity?>(null) }

    var showCreateGoal by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var deletingGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var inspectingGoal by remember { mutableStateOf<GoalWithStats?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        OliveTopBar(
            title = "Habits & Goals",
            subtitle = "Rate 1–5 stars on daily pages",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = {
                        if (selectedTab == TrackerTab.HABITS) showCreateHabit = true
                        else showCreateGoal = true
                    },
                ) {
                    Icon(
                        imageVector = OliveIcons.Plus,
                        contentDescription = "Add",
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
        )

        // Unified Segmented Tab Switcher
        OliveSegmentedTabs(
            options = TrackerTab.entries.map { it.label },
            selectedIndex = selectedTab.ordinal,
            onSelect = { idx -> selectedTab = TrackerTab.entries[idx] },
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )

        if (selectedTab == TrackerTab.HABITS) {
            if (state.habits.isEmpty()) {
                Box(modifier = Modifier.padding(20.dp)) {
                    OliveEmptyState(
                        icon = OliveIcons.Target,
                        title = "No daily habits yet",
                        message = "Add habits to rate 1–5 stars on every daily page and uncover patterns over time.",
                        actionLabel = "Add Habit",
                        onAction = { showCreateHabit = true },
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.habits, key = { it.habit.id }) { item ->
                        PaperCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = item.habit.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = palette.ink,
                                            )
                                            if (item.currentStreak >= 2) {
                                                Text(
                                                    text = "${item.currentStreak}d streak",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.primary,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(palette.accentTint)
                                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        val statsText = if (item.averageStars != null) {
                                            String.format(
                                                Locale.US,
                                                "Avg %.1f ★ · %d day(s) rated",
                                                item.averageStars,
                                                item.ratedCount,
                                            )
                                        } else {
                                            "Rate daily on pages or directly below"
                                        }
                                        Text(
                                            text = statsText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.mutedInk,
                                        )
                                    }
                                    IconButton(onClick = { renamingHabit = item.habit }) {
                                        Icon(
                                            imageVector = OliveIcons.Edit,
                                            contentDescription = "Rename habit",
                                            tint = palette.mutedInk,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(onClick = { deletingHabit = item.habit }) {
                                        Icon(
                                            imageVector = OliveIcons.Trash,
                                            contentDescription = "Delete habit",
                                            tint = palette.mutedInk,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                // Weekly 7-day dots (completed >=4★, partial 1-3★, pending/missed)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        item.last7Days.forEach { (d, score) ->
                                            val dow = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(1)
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            when {
                                                                score >= 4 -> palette.primary
                                                                score in 1..3 -> palette.primaryMuted.copy(alpha = 0.45f)
                                                                else -> palette.background
                                                            },
                                                        )
                                                        .border(
                                                            width = if (d == state.todayDate) 1.5.dp else 0.8.dp,
                                                            color = if (d == state.todayDate) palette.ink else palette.border,
                                                            shape = CircleShape,
                                                        ),
                                                )
                                                Text(
                                                    text = dow,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (d == state.todayDate) palette.ink else palette.mutedInk,
                                                )
                                            }
                                        }
                                    }
                                }

                                HairlineDivider()
                                // Quick 1-tap Today Habit Completion
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (item.todayRating > 0) "Today · ${item.todayRating}★" else "Rate today",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (item.todayRating > 0) palette.primary else palette.mutedInk,
                                    )
                                    AnimatedStarRatingRow(
                                        rating = item.todayRating,
                                        readOnly = false,
                                        onRate = { stars -> viewModel.rateHabitToday(item.habit.id, stars) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (state.goals.isEmpty()) {
                Box(modifier = Modifier.padding(20.dp)) {
                    OliveEmptyState(
                        icon = OliveIcons.Calendar,
                        title = "No goals set yet",
                        message = "Goals appear only on daily pages between their start and end dates.",
                        actionLabel = "Add Goal",
                        onAction = { showCreateGoal = true },
                    )
                }
            } else {
                val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
                val today2027 = remember { OliveDate2027.todayClampedTo2027() }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.goals, key = { it.goal.id }) { item ->
                        val startD = OliveDate2027.parse2027Date(item.goal.startDateIso)
                        val endD = OliveDate2027.parse2027Date(item.goal.endDateIso)
                        val startLabel = startD.format(dateFmt)
                        val endLabel = endD.format(dateFmt)
                        val statusLabel = when {
                            today2027.isBefore(startD) -> "Upcoming"
                            today2027.isAfter(endD) -> "Completed"
                            else -> "Active"
                        }
                        val isActiveGoal = statusLabel == "Active"
                        PaperCard(
                            borderColor = if (isActiveGoal) palette.primary.copy(alpha = 0.45f) else palette.border,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { inspectingGoal = item },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = item.goal.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = palette.ink,
                                            )
                                            Text(
                                                text = statusLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isActiveGoal) palette.onPrimary else palette.mutedInk,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (isActiveGoal) palette.primary else palette.background)
                                                    .border(0.6.dp, if (isActiveGoal) palette.primary else palette.border, RoundedCornerShape(10.dp))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                            )
                                        }
                                        val stats = item.averageStars?.let {
                                            String.format(Locale.US, " · Avg %.1f ★ (%d/%dd)", it, item.ratedCount, item.spanDays)
                                        } ?: " · ${item.ratedCount}/${item.spanDays}d"
                                        Text(
                                            text = "$startLabel – $endLabel$stats",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.mutedInk,
                                        )
                                    }
                                    IconButton(onClick = { editingGoal = item.goal }) {
                                        Icon(
                                            imageVector = OliveIcons.Edit,
                                            contentDescription = "Edit goal",
                                            tint = palette.mutedInk,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(onClick = { deletingGoal = item.goal }) {
                                        Icon(
                                            imageVector = OliveIcons.Trash,
                                            contentDescription = "Delete goal",
                                            tint = palette.mutedInk,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                // Span coverage progress bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = 8.dp)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(palette.background)
                                        .border(0.5.dp, palette.border, RoundedCornerShape(3.dp)),
                                ) {
                                    if (item.coverageFraction > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(item.coverageFraction)
                                                .height(6.dp)
                                                .background(palette.primary),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateHabit) {
        HabitTitleDialog(
            dialogTitle = "New Habit",
            initialTitle = "",
            confirmLabel = "Add",
            onConfirm = { title ->
                viewModel.createHabit(title)
                showCreateHabit = false
            },
            onDismiss = { showCreateHabit = false },
        )
    }

    val habitToRename = renamingHabit
    if (habitToRename != null) {
        HabitTitleDialog(
            dialogTitle = "Rename Habit",
            initialTitle = habitToRename.title,
            confirmLabel = "Save",
            onConfirm = { title ->
                viewModel.renameHabit(habitToRename.id, title)
                renamingHabit = null
            },
            onDismiss = { renamingHabit = null },
        )
    }

    val habitToDelete = deletingHabit
    if (habitToDelete != null) {
        ConfirmDeleteTrackerDialog(
            title = "Delete habit \"${habitToDelete.title}\"?",
            body = "This removes the habit and its daily star ratings.",
            onConfirm = {
                viewModel.deleteHabit(habitToDelete.id)
                deletingHabit = null
            },
            onDismiss = { deletingHabit = null },
        )
    }

    if (showCreateGoal) {
        val defaultStart = OliveDate2027.todayClampedTo2027()
        val defaultEnd = defaultStart.plusDays(13).coerceAtMost(OliveDate2027.MAX_DATE)
        GoalEditorDialog(
            dialogTitle = "New Goal",
            initialTitle = "",
            initialStart = defaultStart,
            initialEnd = defaultEnd,
            confirmLabel = "Add Goal",
            onConfirm = { title, start, end ->
                viewModel.createGoal(
                    title = title,
                    startDateIso = OliveDate2027.formatIso(start),
                    endDateIso = OliveDate2027.formatIso(end),
                )
                showCreateGoal = false
            },
            onDismiss = { showCreateGoal = false },
        )
    }

    val goalToEdit = editingGoal
    if (goalToEdit != null) {
        GoalEditorDialog(
            dialogTitle = "Edit Goal",
            initialTitle = goalToEdit.title,
            initialStart = OliveDate2027.parse2027Date(goalToEdit.startDateIso),
            initialEnd = OliveDate2027.parse2027Date(goalToEdit.endDateIso),
            confirmLabel = "Save",
            onConfirm = { title, start, end ->
                viewModel.updateGoal(
                    goalId = goalToEdit.id,
                    title = title,
                    startDateIso = OliveDate2027.formatIso(start),
                    endDateIso = OliveDate2027.formatIso(end),
                )
                editingGoal = null
            },
            onDismiss = { editingGoal = null },
        )
    }

    val goalToDelete = deletingGoal
    if (goalToDelete != null) {
        ConfirmDeleteTrackerDialog(
            title = "Delete goal \"${goalToDelete.title}\"?",
            body = "This removes the goal and its daily star ratings.",
            onConfirm = {
                viewModel.deleteGoal(goalToDelete.id)
                deletingGoal = null
            },
            onDismiss = { deletingGoal = null },
        )
    }

    val goalToInspect = inspectingGoal
    if (goalToInspect != null) {
        val liveGoal = state.goals.firstOrNull { it.goal.id == goalToInspect.goal.id } ?: goalToInspect
        val fullFmt = remember { DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()) }
        val startD = OliveDate2027.parse2027Date(liveGoal.goal.startDateIso)
        val endD = OliveDate2027.parse2027Date(liveGoal.goal.endDateIso)
        val pct = (liveGoal.coverageFraction * 100f).toInt()
        val isActiveNow = !state.todayDate.isBefore(startD) && !state.todayDate.isAfter(endD)

        Dialog(onDismissRequest = { inspectingGoal = null }) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.background,
                border = BorderStroke(1.dp, palette.border),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(text = liveGoal.goal.title, style = MaterialTheme.typography.titleLarge, color = palette.ink)
                    Text(
                        text = "${startD.format(fullFmt)} – ${endD.format(fullFmt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedInk,
                    )
                    HairlineDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Coverage", style = MaterialTheme.typography.labelSmall, color = palette.mutedInk)
                            Text("$pct% (${liveGoal.ratedCount}/${liveGoal.spanDays}d)", style = MaterialTheme.typography.titleSmall, color = palette.ink)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Avg Rating", style = MaterialTheme.typography.labelSmall, color = palette.mutedInk)
                            Text(
                                text = liveGoal.averageStars?.let { String.format(Locale.US, "%.1f ★", it) } ?: "—",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.primary,
                            )
                        }
                    }
                    if (isActiveNow) {
                        HairlineDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Update today",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.ink,
                            )
                            AnimatedStarRatingRow(
                                rating = liveGoal.todayRating,
                                readOnly = false,
                                onRate = { stars -> viewModel.rateGoalToday(liveGoal.goal.id, stars) },
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = {
                                inspectingGoal = null
                                editingGoal = liveGoal.goal
                            },
                        ) {
                            Text("Edit", color = palette.primary)
                        }
                        TextButton(onClick = { inspectingGoal = null }) {
                            Text("Close", color = palette.mutedInk)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTrackerState(
    message: String,
    buttonLabel: String,
    onAdd: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mutedInk,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onAdd,
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.primary,
                contentColor = palette.onPrimary,
            ),
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
        ) {
            Text(buttonLabel)
        }
    }
}

@Composable
private fun HabitTitleDialog(
    dialogTitle: String,
    initialTitle: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    var draft by remember(initialTitle) { mutableStateOf(initialTitle) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(text = dialogTitle, style = MaterialTheme.typography.titleMedium, color = palette.ink)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Habit name") },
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

@Composable
private fun GoalEditorDialog(
    dialogTitle: String,
    initialTitle: String,
    initialStart: LocalDate,
    initialEnd: LocalDate,
    confirmLabel: String,
    onConfirm: (title: String, start: LocalDate, end: LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val months = OliveDate2027.ALL_MONTHS
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var startYmIdx by remember {
        mutableIntStateOf(months.indexOf(YearMonth.from(initialStart)).let { if (it >= 0) it else 0 })
    }
    var startDay by remember { mutableIntStateOf(initialStart.dayOfMonth) }
    var endYmIdx by remember {
        mutableIntStateOf(months.indexOf(YearMonth.from(initialEnd)).let { if (it >= 0) it else months.lastIndex })
    }
    var endDay by remember { mutableIntStateOf(initialEnd.dayOfMonth) }

    val startYm = months[startYmIdx]
    val endYm = months[endYmIdx]
    val startMax = startYm.lengthOfMonth()
    val endMax = endYm.lengthOfMonth()
    if (startDay > startMax) startDay = startMax
    if (endDay > endMax) endDay = endMax

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(text = dialogTitle, style = MaterialTheme.typography.titleMedium, color = palette.ink)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Goal title") },
                )
                GoalDateStepper(
                    label = "Start Date",
                    monthIndex = startYmIdx,
                    day = startDay,
                    maxDay = startMax,
                    onMonthIndexChange = { startYmIdx = it },
                    onDayChange = { startDay = it },
                )
                GoalDateStepper(
                    label = "End Date",
                    monthIndex = endYmIdx,
                    day = endDay,
                    maxDay = endMax,
                    onMonthIndexChange = { endYmIdx = it },
                    onDayChange = { endDay = it },
                )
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
                                startYm.atDay(startDay),
                                endYm.atDay(endDay),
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
private fun GoalDateStepper(
    label: String,
    monthIndex: Int,
    day: Int,
    maxDay: Int,
    onMonthIndexChange: (Int) -> Unit,
    onDayChange: (Int) -> Unit,
) {
    val palette = LocalOlivePalette.current
    val months = OliveDate2027.ALL_MONTHS
    val ym = months[monthIndex]
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.mutedInk)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GoalStepperPill(
                text = "${OliveDate2027.shortMonthName(ym)} '${ym.year % 100}",
                onPrev = { onMonthIndexChange(if (monthIndex > 0) monthIndex - 1 else months.lastIndex) },
                onNext = { onMonthIndexChange(if (monthIndex < months.lastIndex) monthIndex + 1 else 0) },
                modifier = Modifier.weight(1f),
            )
            GoalStepperPill(
                text = day.toString(),
                onPrev = { onDayChange(if (day > 1) day - 1 else maxDay) },
                onNext = { onDayChange(if (day < maxDay) day + 1 else 1) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun GoalStepperPill(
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
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "−",
            style = MaterialTheme.typography.titleMedium,
            color = palette.primary,
            modifier = Modifier
                .clickable(onClick = onPrev)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = palette.ink)
        Text(
            text = "+",
            style = MaterialTheme.typography.titleMedium,
            color = palette.primary,
            modifier = Modifier
                .clickable(onClick = onNext)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ConfirmDeleteTrackerDialog(
    title: String,
    body: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = palette.ink)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = body, style = MaterialTheme.typography.bodyMedium, color = palette.mutedInk)
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.mutedInk)
                    }
                    TextButton(onClick = onConfirm) {
                        Text("Delete", color = palette.error)
                    }
                }
            }
        }
    }
}
