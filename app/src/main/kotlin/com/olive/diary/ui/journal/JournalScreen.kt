package com.olive.diary.ui.journal

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.data.local.entity.CustomPageEntity
import com.olive.diary.data.media.MediaStorage
import com.olive.diary.ui.components.HairlineDivider
import com.olive.diary.ui.components.OliveActionButton
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.components.OliveEmptyState
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveSearchBar
import com.olive.diary.ui.components.OliveSegmentedTabs
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.statistics.formatStatAmount
import com.olive.diary.ui.theme.LocalOlivePalette
import com.olive.diary.ui.theme.OliveMotion
import com.olive.diary.ui.theme.OliveRadii
import com.olive.diary.ui.theme.OliveSpacing
import com.olive.diary.ui.theme.OliveStroke
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class JournalSegment(val label: String) {
    ENTRIES("Entries"),
    PAGES("Custom Pages"),
}

@Composable
fun JournalScreen(
    viewModel: JournalViewModel,
    onOpenDailyEntry: (String) -> Unit,
    onOpenCustomPage: (Long) -> Unit,
    onOpenBookReader: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current

    var segment by rememberSaveable { mutableStateOf(JournalSegment.ENTRIES) }
    var showCreatePageDialog by remember { mutableStateOf(false) }
    var renamingPage by remember { mutableStateOf<CustomPageEntity?>(null) }
    var deletingPage by remember { mutableStateOf<CustomPageEntity?>(null) }
    var pinningPage by remember { mutableStateOf<CustomPageEntity?>(null) }

    val todayIso = remember {
        OliveDate2027.formatIso(OliveDate2027.todayClampedTo2027())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding(),
    ) {
        // Editorial Header + Compact Inline Stats + Quick Reader / Write CTA
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OliveSpacing.xl, vertical = OliveSpacing.md),
            verticalArrangement = Arrangement.spacedBy(OliveSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Journal",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.ink,
                    )
                    Text(
                        text = "${state.totalEntries} entries · ${state.totalWords} words · ${state.longestRunDays}d run",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedInk,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = onOpenBookReader) {
                        Icon(
                            imageVector = OliveIcons.Book,
                            contentDescription = "Book Reader",
                            tint = palette.ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    OliveActionButton(
                        label = if (segment == JournalSegment.ENTRIES) "+ Write" else "+ Page",
                        onClick = {
                            if (segment == JournalSegment.ENTRIES) {
                                onOpenDailyEntry(todayIso)
                            } else {
                                showCreatePageDialog = true
                            }
                        },
                    )
                }
            }

            OliveSegmentedTabs(
                options = JournalSegment.entries.map { it.label },
                selectedIndex = segment.ordinal,
                onSelect = { idx -> segment = JournalSegment.entries[idx] },
            )

            OliveSearchBar(
                query = state.query,
                onQueryChange = viewModel::setQuery,
                placeholder = if (segment == JournalSegment.ENTRIES) {
                    "Filter entries by text or date…"
                } else {
                    "Filter custom pages…"
                },
            )
        }

        HairlineDivider()

        AnimatedContent(
            targetState = segment,
            transitionSpec = {
                fadeIn(tween(OliveMotion.FastMs)) togetherWith fadeOut(tween(OliveMotion.FastMs))
            },
            label = "journal_segment_switch",
        ) { activeSeg ->
            when (activeSeg) {
                JournalSegment.ENTRIES -> {
                    when {
                        state.isLoading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(text = "Opening journal…", color = palette.mutedInk)
                            }
                        }
                        state.memories.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(OliveSpacing.xl),
                                contentAlignment = Alignment.Center,
                            ) {
                                OliveEmptyState(
                                    icon = OliveIcons.Edit,
                                    title = if (state.query.isBlank()) {
                                        "Your 2027 memories live here"
                                    } else {
                                        "No entries match \"${state.query.trim()}\""
                                    },
                                    message = if (state.query.isBlank()) {
                                        "Write thoughts, attach photos, or log your day — every memory flows into this feed."
                                    } else {
                                        "Try another keyword or clear your search filter."
                                    },
                                    actionLabel = if (state.query.isBlank()) "Write Today's Entry" else "Clear Filter",
                                    onAction = {
                                        if (state.query.isBlank()) onOpenDailyEntry(todayIso)
                                        else viewModel.setQuery("")
                                    },
                                )
                            }
                        }
                        else -> {
                            val grouped = remember(state.memories) {
                                state.memories.groupBy { it.yearMonth }
                            }
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = OliveSpacing.xxl),
                            ) {
                                grouped.forEach { (ym, monthMemories) ->
                                    item(key = "header_$ym") {
                                        Text(
                                            text = OliveDate2027.formatMonthYear(ym),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.primary,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(palette.surfaceCard.copy(alpha = 0.45f))
                                                .padding(horizontal = OliveSpacing.xl, vertical = OliveSpacing.sm),
                                        )
                                    }
                                    items(monthMemories, key = { it.dateIso }) { memory ->
                                        EditorialJournalEntryRow(
                                            memory = memory,
                                            mediaStorage = viewModel.mediaStorage,
                                            onClick = { onOpenDailyEntry(memory.dateIso) },
                                        )
                                        HairlineDivider(
                                            modifier = Modifier.padding(horizontal = OliveSpacing.xl),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                JournalSegment.PAGES -> {
                    if (state.pages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(OliveSpacing.xl),
                            contentAlignment = Alignment.Center,
                        ) {
                            OliveEmptyState(
                                icon = OliveIcons.Pages,
                                title = "No custom pages found",
                                message = "Keep running notes, wish lists, or ideas outside your 2027 daily entries.",
                                actionLabel = "Create Page",
                                onAction = { showCreatePageDialog = true },
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = OliveSpacing.xl, vertical = OliveSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(OliveSpacing.md),
                        ) {
                            items(state.pages, key = { it.page.id }) { item ->
                                PaperCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenCustomPage(item.page.id) },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.page.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = palette.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val subtitle = if (item.pinnedSlotIndex != null) {
                                                "Pinned to Home slot ${item.pinnedSlotIndex + 1}"
                                            } else {
                                                "Tap to open"
                                            }
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (item.pinnedSlotIndex != null) palette.primary else palette.mutedInk,
                                            )
                                        }
                                        IconButton(onClick = { pinningPage = item.page }) {
                                            Icon(
                                                imageVector = OliveIcons.Pin,
                                                contentDescription = "Pin to Home",
                                                tint = if (item.pinnedSlotIndex != null) palette.primary else palette.mutedInk,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(onClick = { renamingPage = item.page }) {
                                            Icon(
                                                imageVector = OliveIcons.Edit,
                                                contentDescription = "Rename page",
                                                tint = palette.mutedInk,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(onClick = { deletingPage = item.page }) {
                                            Icon(
                                                imageVector = OliveIcons.Trash,
                                                contentDescription = "Delete page",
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
        }
    }

    if (showCreatePageDialog) {
        JournalPageTitleDialog(
            dialogTitle = "New Custom Page",
            initialValue = "",
            confirmLabel = "Create",
            onConfirm = { title ->
                showCreatePageDialog = false
                viewModel.createPage(title, onCreated = onOpenCustomPage)
            },
            onDismiss = { showCreatePageDialog = false },
        )
    }

    val toRename = renamingPage
    if (toRename != null) {
        JournalPageTitleDialog(
            dialogTitle = "Rename Page",
            initialValue = toRename.title,
            confirmLabel = "Save",
            onConfirm = { newTitle ->
                viewModel.renamePage(toRename.id, newTitle)
                renamingPage = null
            },
            onDismiss = { renamingPage = null },
        )
    }

    val toDelete = deletingPage
    if (toDelete != null) {
        Dialog(onDismissRequest = { deletingPage = null }) {
            Surface(
                shape = RoundedCornerShape(OliveRadii.lg),
                color = palette.background,
                border = BorderStroke(OliveStroke.hairline, palette.border),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(text = "Delete \"${toDelete.title}\"?", style = MaterialTheme.typography.titleMedium, color = palette.ink)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "This removes the custom page and its notes permanently.", style = MaterialTheme.typography.bodyMedium, color = palette.mutedInk)
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { deletingPage = null }) {
                            Text("Cancel", color = palette.mutedInk)
                        }
                        TextButton(onClick = {
                            viewModel.deletePage(toDelete.id)
                            deletingPage = null
                        }) {
                            Text("Delete", color = palette.error)
                        }
                    }
                }
            }
        }
    }

    val toPin = pinningPage
    if (toPin != null) {
        Dialog(onDismissRequest = { pinningPage = null }) {
            Surface(
                shape = RoundedCornerShape(OliveRadii.lg),
                color = palette.background,
                border = BorderStroke(OliveStroke.hairline, palette.border),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(text = "Pin \"${toPin.title}\" to Home", style = MaterialTheme.typography.titleMedium, color = palette.ink)
                    Spacer(modifier = Modifier.height(12.dp))
                    (0..2).forEach { slotIdx ->
                        Text(
                            text = "Home Slot ${slotIdx + 1}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(OliveRadii.sm))
                                .clickable {
                                    viewModel.pinToSlot(slotIdx, toPin.id)
                                    pinningPage = null
                                }
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { pinningPage = null }) {
                            Text("Close", color = palette.mutedInk)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialJournalEntryRow(
    memory: JournalMemoryItem,
    mediaStorage: MediaStorage?,
    onClick: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val dayNameFmt = remember { DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = OliveSpacing.xl, vertical = OliveSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(OliveSpacing.md),
    ) {
        // Editorial Date Header + Compact Metadata
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Warm date pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(OliveRadii.sm))
                        .background(palette.accentTint)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "${OliveDate2027.shortMonthName(memory.yearMonth)} ${memory.date.dayOfMonth}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.primary,
                    )
                }
                Text(
                    text = memory.date.format(dayNameFmt),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.ink,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                memory.dayRating?.let { rating ->
                    Text(
                        text = "★ $rating",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(OliveRadii.xs))
                            .background(palette.surfaceCard)
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
                if (memory.isLocked) {
                    Icon(
                        imageVector = OliveIcons.Lock,
                        contentDescription = "Locked entry",
                        tint = palette.mutedInk,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        // Photo Collage when entry contains images
        if (memory.imageFileNames.isNotEmpty() && mediaStorage != null) {
            JournalImageCollage(
                fileNames = memory.imageFileNames,
                mediaStorage = mediaStorage,
            )
        }

        // Comfortable serif prose excerpt
        if (memory.excerpt.isNotBlank()) {
            Text(
                text = memory.excerpt,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = FontFamily.Serif,
                    fontSize = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp),
                    lineHeight = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp),
                ),
                color = palette.ink,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Quiet metadata footer
        val metaParts = buildList {
            if (memory.wordCount > 0) add("${memory.wordCount} words")
            if (memory.tableCount > 0) add("${memory.tableCount} table(s)")
            if (memory.imageFileNames.isNotEmpty()) add("${memory.imageFileNames.size} photo(s)")
            if (memory.habitRatingsCount > 0) add("${memory.habitRatingsCount} habit(s)")
            if (memory.expenseCount > 0) add("Spend ${formatStatAmount(memory.expenseTotal)}")
        }
        if (metaParts.isNotEmpty()) {
            Text(
                text = metaParts.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedInk,
            )
        }
    }
}

@Composable
private fun JournalImageCollage(
    fileNames: List<String>,
    mediaStorage: MediaStorage,
) {
    val palette = LocalOlivePalette.current
    val shown = fileNames.take(4)
    val extraCount = (fileNames.size - 4).coerceAtLeast(0)

    when (shown.size) {
        1 -> {
            JournalThumbnailImage(
                fileName = shown[0],
                mediaStorage = mediaStorage,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(OliveRadii.md)),
            )
        }
        2 -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(OliveRadii.md)),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                JournalThumbnailImage(
                    fileName = shown[0],
                    mediaStorage = mediaStorage,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(OliveRadii.sm)),
                )
                JournalThumbnailImage(
                    fileName = shown[1],
                    mediaStorage = mediaStorage,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(OliveRadii.sm)),
                )
            }
        }
        3 -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(OliveRadii.md)),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                JournalThumbnailImage(
                    fileName = shown[0],
                    mediaStorage = mediaStorage,
                    modifier = Modifier
                        .weight(1.3f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(OliveRadii.sm)),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    JournalThumbnailImage(
                        fileName = shown[1],
                        mediaStorage = mediaStorage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(OliveRadii.sm)),
                    )
                    JournalThumbnailImage(
                        fileName = shown[2],
                        mediaStorage = mediaStorage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(OliveRadii.sm)),
                    )
                }
            }
        }
        else -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(OliveRadii.md)),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    JournalThumbnailImage(
                        fileName = shown[0],
                        mediaStorage = mediaStorage,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(OliveRadii.sm)),
                    )
                    JournalThumbnailImage(
                        fileName = shown[1],
                        mediaStorage = mediaStorage,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(OliveRadii.sm)),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    JournalThumbnailImage(
                        fileName = shown[2],
                        mediaStorage = mediaStorage,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(OliveRadii.sm)),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(OliveRadii.sm)),
                    ) {
                        JournalThumbnailImage(
                            fileName = shown[3],
                            mediaStorage = mediaStorage,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (extraCount > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.48f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "+$extraCount",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.onPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalThumbnailImage(
    fileName: String,
    mediaStorage: MediaStorage,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    val bitmap by produceState<Bitmap?>(initialValue = null, fileName) {
        value = withContext(Dispatchers.IO) {
            mediaStorage.loadBitmap(fileName)
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "Entry photo",
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(palette.surfaceCard),
        )
    }
}

@Composable
private fun JournalPageTitleDialog(
    dialogTitle: String,
    initialValue: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    var draft by remember(initialValue) { mutableStateOf(initialValue) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(OliveRadii.lg),
            color = palette.background,
            border = BorderStroke(OliveStroke.hairline, palette.border),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(text = dialogTitle, style = MaterialTheme.typography.titleMedium, color = palette.ink)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Page title") },
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.mutedInk)
                    }
                    TextButton(onClick = { onConfirm(draft) }, enabled = draft.trim().isNotEmpty()) {
                        Text(confirmLabel, color = palette.primary)
                    }
                }
            }
        }
    }
}
