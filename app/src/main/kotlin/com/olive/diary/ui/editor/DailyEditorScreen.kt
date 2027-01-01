package com.olive.diary.ui.editor

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.olive.diary.data.calendar.CalendarEventItem
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.ui.components.AnimatedStarRatingRow
import com.olive.diary.ui.components.DayRatingWheelDialog
import com.olive.diary.ui.components.HairlineDivider
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.components.RichPaperEditorBody
import com.olive.diary.ui.components.RotaryAmountWheel
import com.olive.diary.ui.components.SaveStatus
import com.olive.diary.ui.theme.LocalOlivePalette
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DailyEditorScreen(
    repository: OliveRepository,
    initialDateIso: String,
    onBack: () -> Unit,
    onOpenHabitsGoals: () -> Unit,
) {
    val activeProfileId by repository.activeProfileId.collectAsStateWithLifecycle()
    val startIndex = remember(initialDateIso) {
        OliveDate2027.dayIndex(OliveDate2027.parse2027Date(initialDateIso))
    }
    val pagerState = rememberPagerState(
        initialPage = startIndex,
        pageCount = { OliveDate2027.TOTAL_DAYS },
    )
    val scope = rememberCoroutineScope()

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        beyondViewportPageCount = 1,
    ) { pageIndex ->
        val pageDate = remember(pageIndex) { OliveDate2027.dateAtIndex(pageIndex) }
        val pageDateIso = remember(pageDate) { OliveDate2027.formatIso(pageDate) }
        val pageVm: DailyEditorViewModel = viewModel(
            key = "daily_pager_${activeProfileId ?: 0L}_$pageDateIso",
            factory = DailyEditorViewModel.Factory(repository, pageDateIso),
        )
        val isCurrentPage = pagerState.currentPage == pageIndex

        DailyEditorPagePane(
            viewModel = pageVm,
            isCurrentPage = isCurrentPage,
            canGoPrev = pageIndex > 0,
            canGoNext = pageIndex < OliveDate2027.TOTAL_DAYS - 1,
            onStepDay = { delta ->
                val target = (pageIndex + delta).coerceIn(0, OliveDate2027.TOTAL_DAYS - 1)
                scope.launch { pagerState.animateScrollToPage(target) }
            },
            onBack = onBack,
            onOpenHabitsGoals = onOpenHabitsGoals,
        )
    }
}

@Composable
private fun DailyEditorPagePane(
    viewModel: DailyEditorViewModel,
    isCurrentPage: Boolean,
    canGoPrev: Boolean,
    canGoNext: Boolean,
    onStepDay: (Int) -> Unit,
    onBack: () -> Unit,
    onOpenHabitsGoals: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current
    val context = LocalContext.current
    var showLockWarningDialog by remember { mutableStateOf(false) }
    var showDayRatingDialog by remember { mutableStateOf(false) }
    var showExpensesDialog by remember { mutableStateOf(false) }
    var trackersExpanded by remember { mutableStateOf(false) }
    var calendarExpanded by remember { mutableStateOf(false) }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.READ_CALENDAR] == true &&
            result[Manifest.permission.WRITE_CALENDAR] == true
        if (granted) {
            viewModel.refreshGoogleCalendarEvents()
            calendarExpanded = true
        }
    }

    val navigateBack = {
        viewModel.flushSave()
        onBack()
    }

    BackHandler(enabled = isCurrentPage, onBack = navigateBack)

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
            viewModel.flushSave()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshGoogleCalendarEvents()
        viewModel.requestBackgroundCalendarSync()
    }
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
    val saveSuffix = when (state.saveStatus) {
        SaveStatus.SAVING -> " · Saving…"
        SaveStatus.SAVED -> " · Saved"
        SaveStatus.IDLE -> ""
    }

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
                "${state.document.wordCount()} words$saveSuffix"
            },
            onBack = navigateBack,
            actions = {
                if (!state.isLoading) {
                    val hasExpenses = state.expenses.isNotEmpty()
                    val expensePillLabel = if (hasExpenses) {
                        "Exp · ${formatExpenseAmount(state.dailyExpenseTotal)}"
                    } else {
                        "+ Exp"
                    }
                    // 1. Expense button
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (hasExpenses) palette.primaryMuted.copy(alpha = 0.2f) else palette.surfaceCard)
                            .border(
                                1.dp,
                                if (hasExpenses) palette.primary else palette.border,
                                RoundedCornerShape(14.dp),
                            )
                            .clickable { showExpensesDialog = true }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = expensePillLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = if (hasExpenses) palette.primary else palette.ink,
                            maxLines = 1,
                        )
                    }

                    // 2. Day Rating button right in the middle between Expense and Lock
                    val dayRating = state.document.dayRating
                    val ratingPillLabel = if (dayRating != null) "★ $dayRating/5" else "★ Rate"
                    Box(
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (dayRating != null) palette.primary else palette.surfaceCard)
                            .border(
                                1.dp,
                                if (dayRating != null) palette.primary else palette.border,
                                RoundedCornerShape(14.dp),
                            )
                            .clickable(enabled = !isLocked) { showDayRatingDialog = true }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = ratingPillLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = if (dayRating != null) palette.onPrimary else palette.ink,
                            maxLines = 1,
                        )
                    }

                    // 3. Lock button
                    if (isLocked) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp),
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
            // Single compact strip: Prev day | collapsed Trackers / Agenda toggles | Next day
            val trackerCount = state.habits.size + state.activeGoals.size
            val hasLinkedCalendar = state.linkedCalendarAccount != null
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceCard.copy(alpha = 0.4f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = {
                        viewModel.flushSave()
                        onStepDay(-1)
                    },
                    enabled = canGoPrev,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = OliveIcons.ChevronLeft,
                        contentDescription = "Previous day",
                        tint = if (canGoPrev) palette.ink else palette.border,
                        modifier = Modifier.size(16.dp),
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactSubbarPill(
                        label = if (trackerCount > 0) "Trackers ($trackerCount)" else "Trackers",
                        active = trackersExpanded,
                        onClick = {
                            if (trackerCount > 0) {
                                trackersExpanded = !trackersExpanded
                            } else if (!isLocked) {
                                viewModel.flushSave()
                                onOpenHabitsGoals()
                            }
                        },
                    )
                    if (hasLinkedCalendar) {
                        CompactSubbarPill(
                            label = if (state.hasCalendarPermission) {
                                "Agenda (${state.calendarEvents.size})"
                            } else {
                                "Agenda"
                            },
                            active = calendarExpanded,
                            onClick = {
                                if (!state.hasCalendarPermission) {
                                    calendarPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.READ_CALENDAR,
                                            Manifest.permission.WRITE_CALENDAR,
                                        ),
                                    )
                                } else {
                                    calendarExpanded = !calendarExpanded
                                    if (calendarExpanded) {
                                        viewModel.refreshGoogleCalendarEvents()
                                        viewModel.requestBackgroundCalendarSync()
                                    }
                                }
                            },
                        )
                    }
                }

                IconButton(
                    onClick = {
                        viewModel.flushSave()
                        onStepDay(1)
                    },
                    enabled = canGoNext,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = OliveIcons.ChevronRight,
                        contentDescription = "Next day",
                        tint = if (canGoNext) palette.ink else palette.border,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            HairlineDivider()

            RichPaperEditorBody(
                document = state.document,
                onDocumentChange = viewModel::onDocumentChange,
                mediaStorage = viewModel.mediaStorage,
                readOnly = isLocked,
                showDailyHeader = false,
                middleContent = {
                    if (trackersExpanded || (hasLinkedCalendar && calendarExpanded)) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (hasLinkedCalendar && calendarExpanded) {
                                DailyGoogleCalendarSection(
                                    calendarName = state.linkedCalendarName ?: state.linkedCalendarAccount!!,
                                    events = state.calendarEvents,
                                    hasPermission = state.hasCalendarPermission,
                                    expanded = true,
                                    readOnly = isLocked,
                                    onToggleExpanded = { calendarExpanded = false },
                                    onAddEvent = {
                                        val intent = viewModel.googleCalendarSyncManager?.buildInsertEventIntent(
                                            dateIso = state.dateIso,
                                            title = state.document.dayTitle,
                                        )
                                        if (intent != null) {
                                            runCatching { context.startActivity(intent) }
                                        }
                                    },
                                    onOpenEvent = { item ->
                                        val intent = viewModel.googleCalendarSyncManager?.buildViewEventIntent(
                                            eventId = item.eventId,
                                            startMillis = item.startMillis,
                                        )
                                        if (intent != null) {
                                            runCatching { context.startActivity(intent) }
                                        }
                                    },
                                )
                                if (trackersExpanded) HairlineDivider()
                            }
                            if (trackersExpanded) {
                                DailyTrackersSection(
                                    habits = state.habits,
                                    activeGoals = state.activeGoals,
                                    expanded = true,
                                    readOnly = isLocked,
                                    onToggleExpanded = { trackersExpanded = false },
                                    onRateHabit = viewModel::rateHabit,
                                    onRateGoal = viewModel::rateGoal,
                                    onManageTrackers = {
                                        viewModel.flushSave()
                                        onOpenHabitsGoals()
                                    },
                                )
                            }
                        }
                    }
                },
                placeholder = "Write about today…",
            )
        }
    }

    if (showDayRatingDialog && !isLocked) {
        DayRatingWheelDialog(
            initialRating = state.document.dayRating,
            onSave = { selected ->
                viewModel.setDayRating(selected)
                showDayRatingDialog = false
            },
            onDismiss = { showDayRatingDialog = false },
        )
    }

    if (showExpensesDialog) {
        DailyExpensesDialog(
            expenses = state.expenses,
            totalAmount = state.dailyExpenseTotal,
            readOnly = isLocked,
            onAddExpense = viewModel::addExpense,
            onUpdateExpense = viewModel::updateExpense,
            onDeleteExpense = viewModel::deleteExpense,
            onDismiss = { showExpensesDialog = false },
        )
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

@Composable
private fun CompactSubbarPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) palette.primary else palette.background)
            .border(1.dp, if (active) palette.primary else palette.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = if (active) palette.onPrimary else palette.ink,
            maxLines = 1,
        )
    }
}

@Composable
private fun DailyExpensesDialog(
    expenses: List<ExpenseEntity>,
    totalAmount: Double,
    readOnly: Boolean,
    onAddExpense: (item: String, amount: Double, note: String) -> Unit,
    onUpdateExpense: (expenseId: Long, item: String, amount: Double, note: String) -> Unit,
    onDeleteExpense: (expenseId: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    var itemText by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<Long?>(null) }

    val parsedAmount = amountText.trim().toDoubleOrNull() ?: 0.0
    val canSubmit = !readOnly && itemText.trim().isNotEmpty() && parsedAmount > 0.0

    fun resetForm() {
        itemText = ""
        amountText = ""
        noteText = ""
        editingId = null
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Daily Expenses",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                        )
                        Text(
                            text = "${expenses.size} item(s) · Total ${formatExpenseAmount(totalAmount)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Done", color = palette.mutedInk)
                    }
                }

                if (!readOnly) {
                    // Rotating Amount Wheel synced with Amount text input
                    RotaryAmountWheel(
                        amount = parsedAmount,
                        onAmountChange = { nextAmt ->
                            amountText = formatExpenseAmountRaw(nextAmt)
                        },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = itemText,
                            onValueChange = { itemText = it },
                            singleLine = true,
                            label = { Text("Item") },
                            placeholder = { Text("Coffee, Lunch…") },
                            modifier = Modifier.weight(1.3f),
                        )
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() || it == '.' }
                                if (filtered.count { it == '.' } <= 1) {
                                    amountText = filtered
                                }
                            },
                            singleLine = true,
                            label = { Text("Amount") },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(0.9f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            singleLine = true,
                            label = { Text("Note (optional)") },
                            modifier = Modifier.weight(1f),
                        )
                        if (editingId != null) {
                            TextButton(onClick = ::resetForm) {
                                Text("Cancel", color = palette.mutedInk)
                            }
                        }
                        Button(
                            onClick = {
                                val currentEditId = editingId
                                if (currentEditId == null) {
                                    onAddExpense(itemText, parsedAmount, noteText)
                                } else {
                                    onUpdateExpense(currentEditId, itemText, parsedAmount, noteText)
                                }
                                resetForm()
                            },
                            enabled = canSubmit,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary,
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(if (editingId == null) "+ Add" else "Save")
                        }
                    }
                }

                if (expenses.isEmpty()) {
                    Text(
                        text = "No expenses logged for this day yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedInk,
                    )
                } else {
                    HairlineDivider()
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        expenses.forEach { expense ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surfaceCard.copy(alpha = 0.6f))
                                    .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                                    .clickable(enabled = !readOnly) {
                                        editingId = expense.id
                                        itemText = expense.item
                                        amountText = formatExpenseAmountRaw(expense.amount)
                                        noteText = expense.note
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = expense.item,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = palette.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (expense.note.isNotBlank()) {
                                        Text(
                                            text = expense.note,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.mutedInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Text(
                                    text = formatExpenseAmount(expense.amount),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.primary,
                                )
                                if (!readOnly) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = {
                                            if (editingId == expense.id) resetForm()
                                            onDeleteExpense(expense.id)
                                        },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = OliveIcons.Trash,
                                            contentDescription = "Delete expense",
                                            tint = palette.mutedInk,
                                            modifier = Modifier.size(15.dp),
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
}

private fun formatExpenseAmount(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        String.format(Locale.getDefault(), "%,.0f", amount)
    } else {
        String.format(Locale.getDefault(), "%,.2f", amount)
    }
}

private fun formatExpenseAmountRaw(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        amount.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", amount)
    }
}

@Composable
private fun DailyGoogleCalendarSection(
    calendarName: String,
    events: List<CalendarEventItem>,
    hasPermission: Boolean,
    expanded: Boolean,
    readOnly: Boolean,
    onToggleExpanded: () -> Unit,
    onAddEvent: () -> Unit,
    onOpenEvent: (CalendarEventItem) -> Unit,
) {
    val palette = LocalOlivePalette.current
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    val zone = remember { ZoneId.systemDefault() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surfaceCard.copy(alpha = 0.4f))
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleExpanded)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (hasPermission) {
                        "Google Calendar (${events.size})"
                    } else {
                        "Google Calendar (Tap to allow)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hasPermission) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (expanded) "Hide" else "Show",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                    )
                }
            }
            if (hasPermission && !readOnly) {
                Text(
                    text = "+ Event",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onAddEvent)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = expanded && hasPermission,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = calendarName,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Auto-synced",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                    )
                }
                if (events.isEmpty()) {
                    Text(
                        text = "No Google Calendar events scheduled on this day.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedInk,
                    )
                } else {
                    events.forEach { ev ->
                        val timeText = if (ev.allDay) {
                            "All day"
                        } else {
                            val start = Instant.ofEpochMilli(ev.startMillis).atZone(zone).toLocalTime().format(timeFmt)
                            val end = Instant.ofEpochMilli(ev.endMillis).atZone(zone).toLocalTime().format(timeFmt)
                            "$start – $end"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.background)
                                .border(0.8.dp, palette.border, RoundedCornerShape(8.dp))
                                .clickable { onOpenEvent(ev) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ev.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (ev.location.isNotBlank()) "$timeText · ${ev.location}" else timeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
