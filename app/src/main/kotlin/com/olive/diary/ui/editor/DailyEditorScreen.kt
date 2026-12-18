package com.olive.diary.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.ui.components.AnimatedStarRatingRow
import com.olive.diary.ui.components.HairlineDivider
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.RichPaperEditorBody
import com.olive.diary.ui.components.SaveStatusLabel
import com.olive.diary.ui.theme.LocalOlivePalette
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DailyEditorScreen(
    viewModel: DailyEditorViewModel,
    onBack: () -> Unit,
    onOpenHabitsGoals: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current
    var showLockWarningDialog by remember { mutableStateOf(false) }
    var trackersExpanded by remember { mutableStateOf(true) }

    val navigateBack = {
        viewModel.flushSave()
        onBack()
    }

    BackHandler(onBack = navigateBack)

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        viewModel.flushSave()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.flushSave()
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.flushSave() }
    }

    val isLocked = state.document.isLocked

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        OliveTopBar(
            title = state.formattedDate,
            subtitle = if (isLocked) {
                "Locked · ${state.document.wordCount()} words"
            } else {
                "${state.document.wordCount()} words"
            },
            onBack = navigateBack,
            actions = {
                SaveStatusLabel(status = state.saveStatus)
                if (!state.isLoading) {
                    if (isLocked) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = OliveIcons.Lock,
                                contentDescription = "Page locked",
                                tint = palette.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        IconButton(onClick = { showLockWarningDialog = true }) {
                            Icon(
                                imageVector = OliveIcons.Lock,
                                contentDescription = "Lock page",
                                tint = palette.mutedInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            },
        )

        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = "Opening page…", color = palette.mutedInk)
            }
        } else {
            RichPaperEditorBody(
                document = state.document,
                onDocumentChange = viewModel::onDocumentChange,
                mediaStorage = viewModel.mediaStorage,
                readOnly = isLocked,
                showDailyHeader = true,
                middleContent = {
                    DailyTrackersSection(
                        habits = state.habits,
                        activeGoals = state.activeGoals,
                        expanded = trackersExpanded,
                        readOnly = isLocked,
                        onToggleExpanded = { trackersExpanded = !trackersExpanded },
                        onRateHabit = viewModel::rateHabit,
                        onRateGoal = viewModel::rateGoal,
                        onManageTrackers = {
                            viewModel.flushSave()
                            onOpenHabitsGoals()
                        },
                    )
                },
                placeholder = "Write about today…",
            )
        }
    }

    if (showLockWarningDialog) {
        Dialog(onDismissRequest = { showLockWarningDialog = false }) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.background,
                border = BorderStroke(1.dp, palette.border),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Lock this day's page?",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Once locked, this page cannot be edited again. You will not be able to change the title, day rating, habits, goals, writing, tables, images, or page style.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedInk,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { showLockWarningDialog = false }) {
                            Text("Cancel", color = palette.mutedInk)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                showLockWarningDialog = false
                                viewModel.lockPagePermanently()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary,
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        ) {
                            Text("Lock Page")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyTrackersSection(
    habits: List<DailyHabitItem>,
    activeGoals: List<DailyGoalItem>,
    expanded: Boolean,
    readOnly: Boolean,
    onToggleExpanded: () -> Unit,
    onRateHabit: (Long, Int?) -> Unit,
    onRateGoal: (Long, Int?) -> Unit,
    onManageTrackers: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val hasAny = habits.isNotEmpty() || activeGoals.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surfaceCard.copy(alpha = 0.55f))
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = hasAny, onClick = onToggleExpanded)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (hasAny) {
                        "Habits & Goals (${habits.size + activeGoals.size})"
                    } else {
                        "Habits & Goals"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink,
                )
                if (hasAny) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (expanded) "Hide" else "Show",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                    )
                }
            }
            if (!readOnly) {
                Text(
                    text = "Manage",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onManageTrackers)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = expanded && hasAny,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            val shortFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (habits.isNotEmpty()) {
                    Text(
                        text = "HABITS",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                    )
                    habits.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            )
                            AnimatedStarRatingRow(
                                rating = item.rating,
                                readOnly = readOnly,
                                onRate = { stars -> onRateHabit(item.habitId, stars) },
                            )
                        }
                    }
                }

                if (habits.isNotEmpty() && activeGoals.isNotEmpty()) {
                    HairlineDivider(modifier = Modifier.padding(vertical = 2.dp))
                }

                if (activeGoals.isNotEmpty()) {
                    Text(
                        text = "ACTIVE GOALS",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                    )
                    activeGoals.forEach { goal ->
                        val startLabel = OliveDate2027.parse2027Date(goal.startDateIso).format(shortFmt)
                        val endLabel = OliveDate2027.parse2027Date(goal.endDateIso).format(shortFmt)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            ) {
                                Text(
                                    text = goal.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$startLabel – $endLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.mutedInk,
                                )
                            }
                            AnimatedStarRatingRow(
                                rating = goal.rating,
                                readOnly = readOnly,
                                onRate = { stars -> onRateGoal(goal.goalId, stars) },
                            )
                        }
                    }
                }
            }
        }
    }
}
