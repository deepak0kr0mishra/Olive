package com.olive.diary.ui.editor

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.ui.components.AnimatedStarRatingRow
import com.olive.diary.ui.components.HairlineDivider
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.components.RichPaperEditorBody
import com.olive.diary.ui.components.SaveStatusLabel
import com.olive.diary.ui.theme.LocalOlivePalette
import kotlinx.coroutines.launch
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
    var showLockWarningDialog by remember { mutableStateOf(false) }
    var trackersExpanded by remember { mutableStateOf(true) }
    var expensesExpanded by remember { mutableStateOf(false) }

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
                if (!state.isLoading) {
                    val hasExpenses = state.expenses.isNotEmpty()
                    val expensePillLabel = if (hasExpenses) {
                        "Expenses · ${formatExpenseAmount(state.dailyExpenseTotal)}"
                    } else {
                        "+ Expenses"
                    }
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (expensesExpanded) palette.primary else palette.surfaceCard,
                            )
                            .border(
                                1.dp,
                                if (expensesExpanded || hasExpenses) palette.primary else palette.border,
                                RoundedCornerShape(14.dp),
                            )
                            .clickable { expensesExpanded = !expensesExpanded }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = expensePillLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = if (expensesExpanded) palette.onPrimary else palette.ink,
                            maxLines = 1,
                        )
                    }
                }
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
            // Subtle Prev / Swipe / Next day navigation strip at top of page
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceCard.copy(alpha = 0.45f))
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = canGoPrev) {
                            viewModel.flushSave()
                            onStepDay(-1)
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = OliveIcons.ChevronLeft,
                        contentDescription = "Previous day",
                        tint = if (canGoPrev) palette.ink else palette.border,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "Prev Day",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (canGoPrev) palette.ink else palette.border,
                    )
                }
                Text(
                    text = "Swipe page ⇄",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedInk,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = canGoNext) {
                            viewModel.flushSave()
                            onStepDay(1)
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Next Day",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (canGoNext) palette.ink else palette.border,
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = OliveIcons.ChevronRight,
                        contentDescription = "Next day",
                        tint = if (canGoNext) palette.ink else palette.border,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            HairlineDivider()

            AnimatedVisibility(
                visible = expensesExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                DailyExpensesCard(
                    expenses = state.expenses,
                    totalAmount = state.dailyExpenseTotal,
                    readOnly = isLocked,
                    onAddExpense = viewModel::addExpense,
                    onUpdateExpense = viewModel::updateExpense,
                    onDeleteExpense = viewModel::deleteExpense,
                    onClose = { expensesExpanded = false },
                )
            }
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

@Composable
private fun DailyExpensesCard(
    expenses: List<ExpenseEntity>,
    totalAmount: Double,
    readOnly: Boolean,
    onAddExpense: (item: String, amount: Double, note: String) -> Unit,
    onUpdateExpense: (expenseId: Long, item: String, amount: Double, note: String) -> Unit,
    onDeleteExpense: (expenseId: Long) -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    var itemText by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<Long?>(null) }

    val parsedAmount = amountText.trim().toDoubleOrNull()
    val canSubmit = !readOnly && itemText.trim().isNotEmpty() && parsedAmount != null && parsedAmount > 0.0

    fun resetForm() {
        itemText = ""
        amountText = ""
        noteText = ""
        editingId = null
    }

    PaperCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        cornerRadius = 12.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink,
                    )
                    Text(
                        text = "${expenses.size} item(s) · Total ${formatExpenseAmount(totalAmount)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                    )
                }
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.mutedInk,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            if (!readOnly) {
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
                        placeholder = { Text("0.00") },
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
                            val amt = parsedAmount ?: return@Button
                            val currentEditId = editingId
                            if (currentEditId == null) {
                                onAddExpense(itemText, amt, noteText)
                            } else {
                                onUpdateExpense(currentEditId, itemText, amt, noteText)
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 190.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    expenses.forEach { expense ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.background)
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
