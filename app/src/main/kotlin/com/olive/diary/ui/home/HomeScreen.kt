package com.olive.diary.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.BuildConfig
import com.olive.diary.data.local.entity.CustomPageEntity
import com.olive.diary.ui.components.HairlineDivider
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.components.ProfileMonogramBadge
import com.olive.diary.ui.theme.LocalOlivePalette
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenDailyEntry: (String) -> Unit,
    onOpenCustomPage: (Long) -> Unit,
    onOpenAllCustomPages: () -> Unit,
    onOpenBookReader: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenHabitsGoals: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfiles: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var showMonthPicker by remember { mutableStateOf(false) }
    var editingPinSlotIndex by remember { mutableStateOf<Int?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshToday()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            OliveDrawerContent(
                profileName = state.activeProfile?.name ?: "Personal",
                onAllCustomPages = {
                    scope.launch { drawerState.close() }
                    onOpenAllCustomPages()
                },
                onBookReader = {
                    scope.launch { drawerState.close() }
                    onOpenBookReader()
                },
                onSearch = {
                    scope.launch { drawerState.close() }
                    onOpenSearch()
                },
                onReminders = {
                    scope.launch { drawerState.close() }
                    onOpenReminders()
                },
                onHabitsGoals = {
                    scope.launch { drawerState.close() }
                    onOpenHabitsGoals()
                },
                onStatistics = {
                    scope.launch { drawerState.close() }
                    onOpenStatistics()
                },
                onProfiles = {
                    scope.launch { drawerState.close() }
                    onOpenProfiles()
                },
                onSettings = {
                    scope.launch { drawerState.close() }
                    onOpenSettings()
                },
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .statusBarsPadding(),
        ) {
            // 1. Top Bar: Menu (left), Olive 2027 (center), Search + Profile icon (right)
            HomeTopBar(
                profileName = state.activeProfile?.name ?: "P",
                onMenuClick = { scope.launch { drawerState.open() } },
                onSearchClick = onOpenSearch,
                onProfileClick = onOpenProfiles,
            )
            HairlineDivider()

            // Main Dashboard: Greeting + Today's Pulse + Monthly Calendar + Shortcuts + 3 Pinned Slots
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val greeting = remember {
                    when (LocalTime.now().hour) {
                        in 4..11 -> "Good morning"
                        in 12..16 -> "Good afternoon"
                        else -> "Good evening"
                    }
                }
                val profileTitle = state.activeProfile?.name ?: "Personal"
                val today2027 = OliveDate2027.todayClampedTo2027(state.todayDate)
                val todayIso = OliveDate2027.formatIso(today2027)

                // Personal Greeting & Date
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$greeting, $profileTitle",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = OliveDate2027.formatTodayBanner(state.todayDate),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedInk,
                        )
                    }
                    if (!state.activeProfile?.googleAccountName.isNullOrBlank()) {
                        Text(
                            text = "Cal Sync On",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surfaceCard)
                                .border(0.8.dp, palette.border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                // Today's Journal Pulse + Write Today CTA
                val snap = state.todaySnapshot
                val todayInteraction = remember { MutableInteractionSource() }
                val todayPressed by todayInteraction.collectIsPressedAsState()
                val todayScale by animateFloatAsState(
                    targetValue = if (todayPressed) 0.98f else 1f,
                    animationSpec = tween(110, easing = FastOutSlowInEasing),
                    label = "today_button_scale",
                )
                PaperCard(
                    cornerRadius = 16.dp,
                    backgroundColor = palette.accentTint,
                    borderColor = palette.primary.copy(alpha = 0.28f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = todayScale
                            scaleY = todayScale
                        },
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (snap.hasWriting) "Today's Entry" else "Fresh Page Ready",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.ink,
                                )
                                Text(
                                    text = if (snap.hasWriting) {
                                        "${snap.wordCount} word(s) written today"
                                    } else {
                                        "Capture thoughts, habits, or expenses"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedInk,
                                )
                            }
                            Button(
                                onClick = { onOpenDailyEntry(todayIso) },
                                interactionSource = todayInteraction,
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary,
                                ),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = if (snap.hasWriting) "Open Today" else "Write Today",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }

                        val hasPills = snap.dayRating != null || snap.habitsTotal > 0 ||
                            snap.goalsTotal > 0 || snap.expenseCount > 0
                        if (hasPills) {
                            HairlineDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                snap.dayRating?.let { r ->
                                    HomePulseChip(label = "Day ★ $r/5", highlighted = true)
                                }
                                if (snap.habitsTotal > 0) {
                                    HomePulseChip(
                                        label = "Habits ${snap.habitsRated}/${snap.habitsTotal}",
                                        highlighted = snap.habitsRated > 0,
                                    )
                                }
                                if (snap.goalsTotal > 0) {
                                    HomePulseChip(
                                        label = "Goals ${snap.goalsRated}/${snap.goalsTotal}",
                                        highlighted = snap.goalsRated > 0,
                                    )
                                }
                                if (snap.expenseCount > 0) {
                                    val amt = if (snap.expenseTotal % 1.0 == 0.0) {
                                        String.format(Locale.getDefault(), "%,.0f", snap.expenseTotal)
                                    } else {
                                        String.format(Locale.getDefault(), "%,.2f", snap.expenseTotal)
                                    }
                                    HomePulseChip(label = "Spend $amt", highlighted = true)
                                }
                            }
                        }
                    }
                }

                // 2. Monthly Calendar Grid inside PaperCard
                PaperCard(
                    cornerRadius = 14.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MonthHeaderBar(
                            selectedMonth = state.selectedMonth,
                            onPreviousMonth = { viewModel.stepMonth(-1) },
                            onNextMonth = { viewModel.stepMonth(1) },
                            onMonthTitleClick = { showMonthPicker = true },
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        AnimatedContent(
                            targetState = state.selectedMonth,
                            transitionSpec = {
                                val forward = targetState >= initialState
                                (slideInHorizontally(
                                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                                    initialOffsetX = { width -> if (forward) width / 8 else -width / 8 },
                                ) + fadeIn(tween(180))) togetherWith
                                    (slideOutHorizontally(
                                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                                        targetOffsetX = { width -> if (forward) -width / 8 else width / 8 },
                                    ) + fadeOut(tween(150)))
                            },
                            label = "calendar_month_transition",
                        ) { targetMonth ->
                            CalendarGrid2027(
                                yearMonth = targetMonth,
                                today2027 = today2027,
                                nonEmptyDateIsos = state.nonEmptyDateIsos,
                                onDateClick = { date ->
                                    onOpenDailyEntry(OliveDate2027.formatIso(date))
                                },
                            )
                        }
                    }
                }

                // Quick Notebook Shortcuts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HomeQuickShortcut(
                        label = "Reader",
                        onClick = onOpenBookReader,
                        modifier = Modifier.weight(1f),
                    )
                    HomeQuickShortcut(
                        label = if (snap.upcomingRemindersCount > 0) {
                            "Reminders (${snap.upcomingRemindersCount})"
                        } else {
                            "Reminders"
                        },
                        onClick = onOpenReminders,
                        modifier = Modifier.weight(1.25f),
                    )
                    HomeQuickShortcut(
                        label = "Search",
                        onClick = onOpenSearch,
                        modifier = Modifier.weight(1f),
                    )
                }

                // 4. Bottom Row: 3 Pinned Page Slots (swipe up or tap handle for All Pages)
                PinnedSlotsRow(
                    pinnedSlots = state.pinnedSlots,
                    onSlotClick = { slotIndex, page ->
                        if (page != null) {
                            onOpenCustomPage(page.id)
                        } else {
                            editingPinSlotIndex = slotIndex
                        }
                    },
                    onSlotLongPress = { slotIndex ->
                        editingPinSlotIndex = slotIndex
                    },
                    onSwipeUpAllPages = onOpenAllCustomPages,
                )
            }
        }
    }

    if (showMonthPicker) {
        MonthPickerDialog2027(
            selectedMonth = state.selectedMonth,
            onSelectMonth = { month ->
                viewModel.selectMonth(month)
                showMonthPicker = false
            },
            onDismiss = { showMonthPicker = false },
        )
    }

    val targetSlot = editingPinSlotIndex
    if (targetSlot != null) {
        PinSlotPickerDialog(
            slotIndex = targetSlot,
            currentPinnedId = state.pinnedSlots.getOrNull(targetSlot)?.id,
            customPages = state.allCustomPages,
            onSelectPage = { pageId ->
                viewModel.pinPageToSlot(targetSlot, pageId)
                editingPinSlotIndex = null
            },
            onManagePages = {
                editingPinSlotIndex = null
                onOpenAllCustomPages()
            },
            onDismiss = { editingPinSlotIndex = null },
        )
    }
}

@Composable
private fun HomeTopBar(
    profileName: String,
    onMenuClick: () -> Unit,
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 12.dp),
    ) {
        IconButton(
            onClick = onMenuClick,
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Icon(
                imageVector = OliveIcons.Menu,
                contentDescription = "Menu",
                tint = palette.ink,
                modifier = Modifier.size(22.dp),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.align(Alignment.Center),
        ) {
            Text(
                text = "Olive 2027",
                style = MaterialTheme.typography.titleMedium,
                color = palette.ink,
            )
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedInk,
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = onSearchClick,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = OliveIcons.Search,
                    contentDescription = "Search",
                    tint = palette.mutedInk,
                    modifier = Modifier.size(19.dp),
                )
            }
            ProfileMonogramBadge(
                name = profileName,
                onClick = onProfileClick,
            )
        }
    }
}

@Composable
private fun HomePulseChip(
    label: String,
    highlighted: Boolean,
) {
    val palette = LocalOlivePalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlighted) palette.primary.copy(alpha = 0.12f) else palette.background)
            .border(
                0.8.dp,
                if (highlighted) palette.primary.copy(alpha = 0.45f) else palette.border,
                RoundedCornerShape(8.dp),
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) palette.primary else palette.mutedInk,
            maxLines = 1,
        )
    }
}

@Composable
private fun HomeQuickShortcut(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceCard)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MonthHeaderBar(
    selectedMonth: YearMonth,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onMonthTitleClick: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val canPrev = OliveDate2027.canStepMonth(selectedMonth, -1)
    val canNext = OliveDate2027.canStepMonth(selectedMonth, 1)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(
            onClick = onPreviousMonth,
            enabled = canPrev,
        ) {
            Icon(
                imageVector = OliveIcons.ChevronLeft,
                contentDescription = "Previous month",
                tint = if (canPrev) palette.ink else palette.border,
                modifier = Modifier.size(20.dp),
            )
        }

        Surface(
            onClick = onMonthTitleClick,
            shape = RoundedCornerShape(8.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Text(
                text = OliveDate2027.formatMonthYear(selectedMonth),
                style = MaterialTheme.typography.titleLarge,
                color = palette.ink,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        IconButton(
            onClick = onNextMonth,
            enabled = canNext,
        ) {
            Icon(
                imageVector = OliveIcons.ChevronRight,
                contentDescription = "Next month",
                tint = if (canNext) palette.ink else palette.border,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CalendarGrid2027(
    yearMonth: YearMonth,
    today2027: LocalDate,
    nonEmptyDateIsos: Set<String>,
    onDateClick: (LocalDate) -> Unit,
) {
    val palette = LocalOlivePalette.current
    val cells = remember(yearMonth) { OliveDate2027.monthGridCells(yearMonth) }
    val weekdayLabels = listOf("S", "M", "T", "W", "T", "F", "S")

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.surfaceCard,
        border = BorderStroke(1.dp, palette.border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayLabels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            val rows = cells.chunked(7)
            rows.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    week.forEach { date ->
                        if (date == null) {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                            )
                        } else {
                            val dateIso = OliveDate2027.formatIso(date)
                            val hasEntry = nonEmptyDateIsos.contains(dateIso)
                            val isToday = date == today2027
                            CalendarDayCell(
                                dayOfMonth = date.dayOfMonth,
                                hasEntry = hasEntry,
                                isToday = isToday,
                                onClick = { onDateClick(date) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayOfMonth: Int,
    hasEntry: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    val shape = RoundedCornerShape(8.dp)
    val borderMod = if (isToday) {
        Modifier.border(1.dp, palette.primary, shape)
    } else {
        Modifier
    }
    val bgColor = if (isToday) {
        palette.background
    } else {
        Color.Transparent
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(shape)
            .background(bgColor)
            .then(borderMod)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isToday || hasEntry) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = if (isToday) palette.primary else palette.ink,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(if (hasEntry) palette.primaryMuted else Color.Transparent),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedSlotsRow(
    pinnedSlots: List<CustomPageEntity?>,
    onSlotClick: (Int, CustomPageEntity?) -> Unit,
    onSlotLongPress: (Int) -> Unit,
    onSwipeUpAllPages: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val swipeThresholdPx = with(LocalDensity.current) { 38.dp.toPx() }
    val maxPullPx = with(LocalDensity.current) { 64.dp.toPx() }
    val currentOnSwipeUp by rememberUpdatedState(onSwipeUpAllPages)

    var rawDragOffsetY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val animatedOffsetY by animateFloatAsState(
        targetValue = if (isDragging) rawDragOffsetY else 0f,
        animationSpec = tween(durationMillis = if (isDragging) 0 else 200, easing = FastOutSlowInEasing),
        label = "pinned_tray_pull_offset",
    )
    val pastThreshold = rawDragOffsetY <= -swipeThresholdPx
    val handleColor by animateColorAsState(
        targetValue = if (pastThreshold) palette.primary else palette.mutedInk,
        animationSpec = tween(140),
        label = "handle_text_color",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(0, animatedOffsetY.roundToInt()) }
            .pointerInput(swipeThresholdPx, maxPullPx) {
                var totalDragY = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        totalDragY = 0f
                        rawDragOffsetY = 0f
                        isDragging = true
                    },
                    onDragEnd = {
                        val shouldOpen = totalDragY <= -swipeThresholdPx
                        isDragging = false
                        rawDragOffsetY = 0f
                        totalDragY = 0f
                        if (shouldOpen) {
                            currentOnSwipeUp()
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                        rawDragOffsetY = 0f
                        totalDragY = 0f
                    },
                    onVerticalDrag = { _, dragAmount ->
                        totalDragY += dragAmount
                        rawDragOffsetY = totalDragY.coerceIn(-maxPullPx, 0f)
                    },
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onSwipeUpAllPages)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(if (pastThreshold) palette.primary else palette.border),
            )
            Text(
                text = if (pastThreshold) "Release for All Pages" else "All Pages",
                style = MaterialTheme.typography.labelSmall,
                color = handleColor,
            )
            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(if (pastThreshold) palette.primary else palette.border),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (slotIndex in 0..2) {
                val page = pinnedSlots.getOrNull(slotIndex)
                val shape = RoundedCornerShape(10.dp)
                val cardInteraction = remember { MutableInteractionSource() }
                val cardPressed by cardInteraction.collectIsPressedAsState()
                val cardScale by animateFloatAsState(
                    targetValue = if (cardPressed) 0.97f else 1f,
                    animationSpec = tween(90, easing = FastOutSlowInEasing),
                    label = "pinned_slot_scale_$slotIndex",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(68.dp)
                        .graphicsLayer {
                            scaleX = cardScale
                            scaleY = cardScale
                        }
                        .clip(shape)
                        .background(palette.surfaceCard)
                        .border(1.dp, palette.border, shape)
                        .combinedClickable(
                            interactionSource = cardInteraction,
                            indication = androidx.compose.material3.ripple(),
                            onClick = { onSlotClick(slotIndex, page) },
                            onLongClick = { onSlotLongPress(slotIndex) },
                        )
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = page?.title ?: "Pin page",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (page != null) palette.ink else palette.mutedInk,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun OliveDrawerContent(
    profileName: String,
    onAllCustomPages: () -> Unit,
    onBookReader: () -> Unit,
    onSearch: () -> Unit,
    onReminders: () -> Unit,
    onHabitsGoals: () -> Unit,
    onStatistics: () -> Unit,
    onProfiles: () -> Unit,
    onSettings: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    ModalDrawerSheet(
        modifier = Modifier
            .width(280.dp)
            .fillMaxHeight(),
        drawerContainerColor = palette.background,
        drawerContentColor = palette.ink,
        drawerTonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 20.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                Text(
                    text = "Olive 2027",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$profileName · v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedInk,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            HairlineDivider()
            Spacer(modifier = Modifier.height(12.dp))

            DrawerNavRow(
                label = "All Pages",
                onClick = onAllCustomPages,
            )
            DrawerNavRow(
                label = "Book Reader",
                onClick = onBookReader,
            )
            DrawerNavRow(
                label = "Search",
                onClick = onSearch,
            )
            DrawerNavRow(
                label = "Reminders",
                onClick = onReminders,
            )
            DrawerNavRow(
                label = "Habits & Goals",
                onClick = onHabitsGoals,
            )
            DrawerNavRow(
                label = "Statistics",
                onClick = onStatistics,
            )
            DrawerNavRow(
                label = "Profiles",
                onClick = onProfiles,
            )
            DrawerNavRow(
                label = "Settings & Backup",
                onClick = onSettings,
            )
        }
    }
}

@Composable
private fun DrawerNavRow(
    label: String,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalOlivePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.ink,
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
private fun MonthPickerDialog2027(
    selectedMonth: YearMonth,
    onSelectMonth: (YearMonth) -> Unit,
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
                    text = "Dec 2026 – Jan 2028",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(12.dp))

                // December 2026
                MonthPillItem(
                    label = "December 2026",
                    selected = selectedMonth == OliveDate2027.MIN_MONTH,
                    onClick = { onSelectMonth(OliveDate2027.MIN_MONTH) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "2027",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedInk,
                )
                Spacer(modifier = Modifier.height(6.dp))
                val months = (1..12).chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    months.forEach { rowMonths ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowMonths.forEach { monthNum ->
                                val ym = YearMonth.of(OliveDate2027.YEAR, monthNum)
                                MonthPillItem(
                                    label = OliveDate2027.shortMonthName(monthNum),
                                    selected = selectedMonth == ym,
                                    onClick = { onSelectMonth(ym) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                // January 2028
                MonthPillItem(
                    label = "January 2028",
                    selected = selectedMonth == OliveDate2027.MAX_MONTH,
                    onClick = { onSelectMonth(OliveDate2027.MAX_MONTH) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun MonthPillItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) palette.primary else palette.surfaceCard,
        border = BorderStroke(
            1.dp,
            if (selected) palette.primary else palette.border,
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.onPrimary else palette.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 10.dp),
        )
    }
}

@Composable
private fun PinSlotPickerDialog(
    slotIndex: Int,
    currentPinnedId: Long?,
    customPages: List<CustomPageEntity>,
    onSelectPage: (Long) -> Unit,
    onManagePages: () -> Unit,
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
                    text = "Pin to Slot ${slotIndex + 1}",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (customPages.isEmpty()) {
                    Text(
                        text = "No custom pages yet. Create one first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedInk,
                    )
                } else {
                    customPages.forEach { page ->
                        val isCurrent = page.id == currentPinnedId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectPage(page.id) }
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = page.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isCurrent) palette.primary else palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isCurrent) {
                                Icon(
                                    imageVector = OliveIcons.Check,
                                    contentDescription = "Pinned",
                                    tint = palette.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                HairlineDivider()
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(onClick = onManagePages) {
                        Text("Manage Pages", color = palette.primary)
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.mutedInk)
                    }
                }
            }
        }
    }
}
