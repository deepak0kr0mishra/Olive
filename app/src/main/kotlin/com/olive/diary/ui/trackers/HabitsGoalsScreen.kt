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
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.theme.LocalOlivePalette
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .navigationBarsPadding(),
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

        // Tab Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TrackerTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                val bg by animateColorAsState(
                    targetValue = if (selected) palette.primary else palette.surfaceCard,
                    animationSpec = tween(160),
                    label = "tab_bg_${tab.name}",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(bg)
                        .border(
                            1.dp,
                            if (selected) palette.primary else palette.border,
                            RoundedCornerShape(8.dp),
                        )
                        .clickable { selectedTab = tab }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) palette.onPrimary else palette.ink,
                    )
                }
            }
        }

        if (selectedTab == TrackerTab.HABITS) {
            if (state.habits.isEmpty()) {
                EmptyTrackerState(
                    message = "No daily habits yet. Add habits to rate 1–5 stars on every 2027 daily page.",
                    buttonLabel = "Add Habit",
                    onAdd = { showCreateHabit = true },
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.habits, key = { it.habit.id }) { item ->
                        PaperCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.habit.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.ink,
                                    )
                                    val statsText = if (item.averageStars != null) {
                                        String.format(
                                            Locale.US,
                                            "Avg %.1f ★ · %d day(s)",
                                            item.averageStars,
                                            item.ratedCount,
                                        )
                                    } else {
                                        "Appears on all 365 daily pages"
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
                        }
                    }
                }
            }
        } else {
            if (state.goals.isEmpty()) {
                EmptyTrackerState(
                    message = "No goals yet. Goals appear only on daily pages between their start and end dates.",
                    buttonLabel = "Add Goal",
                    onAdd = { showCreateGoal = true },
                )
            } else {
                val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.goals, key = { it.goal.id }) { item ->
                        val startLabel = OliveDate2027.parse2027Date(item.goal.startDateIso).format(dateFmt)
                        val endLabel = OliveDate2027.parse2027Date(item.goal.endDateIso).format(dateFmt)
                        PaperCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.goal.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.ink,
                                    )
                                    val stats = item.averageStars?.let {
                                        String.format(Locale.US, " · Avg %.1f ★", it)
                                    }.orEmpty()
                                    Text(
                                        text = "$startLabel – $endLabel, 2027$stats",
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
