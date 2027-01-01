package com.olive.diary.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.local.entity.CustomPageEntity
import com.olive.diary.data.local.entity.DailyEntryEntity
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.local.entity.HabitRatingEntity
import com.olive.diary.data.media.MediaStorage
import com.olive.diary.data.model.PageBlock
import com.olive.diary.data.model.PageDocument
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.ui.components.OliveDate2027
import com.olive.diary.ui.custompages.CustomPageListItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class JournalMemoryItem(
    val date: LocalDate,
    val dateIso: String,
    val yearMonth: YearMonth,
    val excerpt: String,
    val wordCount: Int,
    val tableCount: Int,
    val imageFileNames: List<String>,
    val dayRating: Int?,
    val isLocked: Boolean,
    val habitRatingsCount: Int,
    val expenseTotal: Double,
    val expenseCount: Int,
)

data class JournalUiState(
    val isLoading: Boolean = true,
    val memories: List<JournalMemoryItem> = emptyList(),
    val pages: List<CustomPageListItem> = emptyList(),
    val totalEntries: Int = 0,
    val totalWords: Int = 0,
    val longestRunDays: Int = 0,
    val query: String = "",
)

/** ViewModel feeding the editorial Apple Journal-style memory feed, collage media, and custom pages tab. */
@OptIn(ExperimentalCoroutinesApi::class)
class JournalViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    val mediaStorage: MediaStorage? = repository.mediaStorage

    private val profileIdFlow = repository.activeProfileId.filterNotNull()
    private val _query = MutableStateFlow("")

    private val baseDataFlow = profileIdFlow.flatMapLatest { profileId ->
        combine(
            repository.observeDailyEntries(profileId),
            repository.observeCustomPages(profileId),
            repository.observePinnedSlots(profileId),
            repository.observeAllHabitRatings(profileId),
            repository.observeAllExpenses(profileId),
        ) { entries, pages, pinnedSlots, habitRatings, expenses ->
            @Suppress("UNCHECKED_CAST")
            val typedEntries = entries as List<DailyEntryEntity>
            @Suppress("UNCHECKED_CAST")
            val typedPages = pages as List<CustomPageEntity>
            @Suppress("UNCHECKED_CAST")
            val typedPins = pinnedSlots as List<CustomPageEntity?>
            @Suppress("UNCHECKED_CAST")
            val typedHabitRatings = habitRatings as List<HabitRatingEntity>
            @Suppress("UNCHECKED_CAST")
            val typedExpenses = expenses as List<ExpenseEntity>

            val habitCountByDate = typedHabitRatings.groupBy { it.dateIso }.mapValues { it.value.size }
            val expensesByDate = typedExpenses.groupBy { it.dateIso }

            val allDatesWithDocs = mutableSetOf<LocalDate>()
            val parsedMemories = typedEntries.mapNotNull { entry ->
                val doc = PageDocument.deserialize(entry.content)
                if (!doc.hasMeaningfulContent()) return@mapNotNull null
                val date = OliveDate2027.parse2027Date(entry.dateIso)
                allDatesWithDocs += date
                val excerptText = doc.blocks
                    .filterIsInstance<PageBlock.TextBlock>()
                    .mapNotNull { it.text.trim().takeIf { t -> t.isNotEmpty() } }
                    .joinToString("\n")
                    .ifBlank { doc.dayTitle }
                val images = doc.imageFileNames()
                val tables = doc.blocks.count { it is PageBlock.TableBlock }
                val dayExpenses = expensesByDate[entry.dateIso].orEmpty()
                JournalMemoryItem(
                    date = date,
                    dateIso = entry.dateIso,
                    yearMonth = YearMonth.from(date),
                    excerpt = excerptText,
                    wordCount = doc.wordCount(),
                    tableCount = tables,
                    imageFileNames = images,
                    dayRating = doc.dayRating,
                    isLocked = doc.isLocked,
                    habitRatingsCount = habitCountByDate[entry.dateIso] ?: 0,
                    expenseTotal = dayExpenses.sumOf { it.amount },
                    expenseCount = dayExpenses.size,
                )
            }.sortedByDescending { it.date }

            val sortedDates = allDatesWithDocs.sorted()
            var longestRun = 0
            var run = 0
            var prev: LocalDate? = null
            for (d in sortedDates) {
                run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
                if (run > longestRun) longestRun = run
                prev = d
            }

            val pinnedById = mutableMapOf<Long, Int>()
            typedPins.forEachIndexed { idx, p ->
                if (p != null) pinnedById[p.id] = idx
            }
            val customPageItems = typedPages.map { p ->
                CustomPageListItem(page = p, pinnedSlotIndex = pinnedById[p.id])
            }

            JournalUiState(
                isLoading = false,
                memories = parsedMemories,
                pages = customPageItems,
                totalEntries = parsedMemories.size,
                totalWords = parsedMemories.sumOf { it.wordCount },
                longestRunDays = longestRun,
            )
        }
    }

    val uiState: StateFlow<JournalUiState> = combine(baseDataFlow, _query) { base, q ->
        val trimmed = q.trim().lowercase()
        if (trimmed.isEmpty()) {
            base.copy(query = q)
        } else {
            base.copy(
                query = q,
                memories = base.memories.filter { m ->
                    m.excerpt.lowercase().contains(trimmed) || m.dateIso.contains(trimmed)
                },
                pages = base.pages.filter { p ->
                    p.page.title.lowercase().contains(trimmed)
                },
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = JournalUiState(),
    )

    fun setQuery(q: String) {
        _query.value = q
    }

    fun createPage(title: String, onCreated: (Long) -> Unit) {
        val profileId = repository.activeProfileId.value ?: return
        viewModelScope.launch {
            val id = repository.createCustomPage(profileId, title)
            onCreated(id)
        }
    }

    fun renamePage(pageId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameCustomPage(pageId, newTitle)
        }
    }

    fun deletePage(pageId: Long) {
        viewModelScope.launch {
            repository.deleteCustomPage(pageId)
        }
    }

    fun pinToSlot(slotIndex: Int, pageId: Long) {
        val profileId = repository.activeProfileId.value ?: return
        viewModelScope.launch {
            repository.pinPageToSlot(profileId, slotIndex, pageId)
        }
    }

    class Factory(private val repository: OliveRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return JournalViewModel(repository) as T
        }
    }
}
