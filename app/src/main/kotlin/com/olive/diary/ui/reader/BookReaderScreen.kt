package com.olive.diary.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.ui.components.HairlineDivider
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.components.RichPaperEditorBody
import com.olive.diary.ui.theme.LocalOlivePalette
import kotlinx.coroutines.launch
import java.time.YearMonth
import kotlin.math.absoluteValue

@Composable
fun BookReaderScreen(
    viewModel: BookReaderViewModel,
    onBack: () -> Unit,
    onEditDate: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current
    val scope = rememberCoroutineScope()

    var writtenOnly by remember { mutableStateOf(true) }

    val displayedPages = remember(state.pages, writtenOnly) {
        if (writtenOnly) {
            state.pages.filter { it.hasContent }
        } else {
            state.pages
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .navigationBarsPadding(),
    ) {
        OliveTopBar(
            title = "Book Reader",
            subtitle = if (state.isLoading) {
                "Opening notebook…"
            } else {
                "${displayedPages.size} page(s) · Swipe to flip"
            },
            onBack = onBack,
            actions = {
                Box(
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (writtenOnly) palette.primary else palette.surfaceCard)
                        .border(
                            1.dp,
                            if (writtenOnly) palette.primary else palette.border,
                            RoundedCornerShape(14.dp),
                        )
                        .clickable { writtenOnly = !writtenOnly }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = if (writtenOnly) "Written Only" else "All 427 Days",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (writtenOnly) palette.onPrimary else palette.ink,
                    )
                }
            },
        )

        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = "Opening journal…", color = palette.mutedInk)
            }
        } else if (displayedPages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                PaperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "No written pages yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                        )
                        Text(
                            text = "Start writing on any daily page, or switch to \"All 427 Days\" above to browse blank pages.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.mutedInk,
                        )
                    }
                }
            }
        } else {
            val today = remember { OliveDate2027.todayClampedTo2027() }
            val startIdx = remember(displayedPages.size, writtenOnly) {
                val idx = displayedPages.indexOfLast { !it.date.isAfter(today) }
                if (idx >= 0) idx else 0
            }
            val pagerState = rememberPagerState(
                initialPage = startIdx.coerceIn(0, displayedPages.lastIndex),
                pageCount = { displayedPages.size },
            )

            // Quick Month Chapter Jump Bar
            val activeMonthsInBook = remember(displayedPages) {
                displayedPages.map { YearMonth.from(it.date) }.distinct()
            }
            val currentYm = displayedPages.getOrNull(pagerState.currentPage)?.let { YearMonth.from(it.date) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                activeMonthsInBook.forEach { ym ->
                    val selected = ym == currentYm
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) palette.primary else palette.surfaceCard)
                            .border(1.dp, if (selected) palette.primary else palette.border, RoundedCornerShape(14.dp))
                            .clickable {
                                val target = displayedPages.indexOfFirst { YearMonth.from(it.date) == ym }
                                if (target >= 0) {
                                    scope.launch { pagerState.animateScrollToPage(target) }
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "${OliveDate2027.shortMonthName(ym)} '${ym.year % 100}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) palette.onPrimary else palette.ink,
                        )
                    }
                }
            }

            // Horizontal Paper-Flip Book Pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                beyondViewportPageCount = 1,
            ) { pageIndex ->
                val page = displayedPages[pageIndex]
                val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction)
                    .absoluteValue.coerceIn(0f, 1f)

                PaperCard(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .graphicsLayer {
                            val scale = 1f - (0.035f * pageOffset)
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - (0.28f * pageOffset)
                        },
                    cornerRadius = 12.dp,
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Book leaf header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = page.formattedDate,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.ink,
                                )
                                val sub = buildList {
                                    if (page.wordCount > 0) add("${page.wordCount} words")
                                    page.document.dayRating?.let { add("Day $it/5") }
                                    if (page.document.isLocked) add("Locked")
                                }.joinToString(" · ").ifEmpty { "Empty leaf" }
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.mutedInk,
                                )
                            }
                            Text(
                                text = "Edit →",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onEditDate(page.dateIso) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }

                        if (page.habitSummary.isNotBlank() || page.goalSummary.isNotBlank() || page.expenseSummary.isNotBlank()) {
                            HairlineDivider()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                if (page.habitSummary.isNotBlank()) {
                                    Text(
                                        text = "Habits: ${page.habitSummary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.mutedInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (page.goalSummary.isNotBlank()) {
                                    Text(
                                        text = "Goals: ${page.goalSummary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.mutedInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (page.expenseSummary.isNotBlank()) {
                                    Text(
                                        text = "Spend: ${page.expenseSummary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        HairlineDivider()

                        RichPaperEditorBody(
                            document = page.document,
                            onDocumentChange = {},
                            mediaStorage = viewModel.mediaStorage,
                            readOnly = true,
                            showDailyHeader = true,
                            placeholder = "Nothing written on this page.",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Bottom Book Footer Navigation
            HairlineDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.background)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val canPrev = pagerState.currentPage > 0
                val canNext = pagerState.currentPage < displayedPages.lastIndex
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = canPrev) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = OliveIcons.ChevronLeft,
                        contentDescription = "Previous page",
                        tint = if (canPrev) palette.ink else palette.border,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Prev",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (canPrev) palette.ink else palette.border,
                    )
                }

                Text(
                    text = "Page ${pagerState.currentPage + 1} of ${displayedPages.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.mutedInk,
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = canNext) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Next",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (canNext) palette.ink else palette.border,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = OliveIcons.ChevronRight,
                        contentDescription = "Next page",
                        tint = if (canNext) palette.ink else palette.border,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
