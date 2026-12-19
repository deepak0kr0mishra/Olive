package com.olive.diary.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.olive.diary.data.local.entity.DailyEntryEntity
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.GoalRatingEntity
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.data.local.entity.HabitRatingEntity
import com.olive.diary.data.media.MediaStorage
import com.olive.diary.data.model.PageBlock
import com.olive.diary.data.model.PageDocument
import com.olive.diary.data.model.PaperStyle
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.ui.components.OliveDate2027
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class BookPageEntry(
    val date: LocalDate,
    val dateIso: String,
    val formattedDate: String,
    val document: PageDocument,
    val wordCount: Int,
    val habitSummary: String,
    val goalSummary: String,
    val expenseSummary: String,
    val hasContent: Boolean,
)

data class BookReaderUiState(
    val isLoading: Boolean = true,
    val pages: List<BookPageEntry> = emptyList(),
)

/** ViewModel feeding the Book Reader ("Year as a Book") chronological flip view. */
@OptIn(ExperimentalCoroutinesApi::class)
class BookReaderViewModel(
    private val repository: OliveRepository,
) : ViewModel() {

    val mediaStorage: MediaStorage? = repository.mediaStorage

    private val profileIdFlow = repository.activeProfileId.filterNotNull()

    val uiState: StateFlow<BookReaderUiState> = combine(
        profileIdFlow.flatMapLatest { repository.observeDailyEntries(it) },
        profileIdFlow.flatMapLatest { repository.observeHabits(it) },
        profileIdFlow.flatMapLatest { repository.observeAllHabitRatings(it) },
        profileIdFlow.flatMapLatest { repository.observeGoals(it) },
        profileIdFlow.flatMapLatest { repository.observeAllGoalRatings(it) },
        profileIdFlow.flatMapLatest { repository.observeAllExpenses(it) },
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val entries = values[0] as List<DailyEntryEntity>
        @Suppress("UNCHECKED_CAST")
        val habits = values[1] as List<HabitEntity>
        @Suppress("UNCHECKED_CAST")
        val habitRatings = values[2] as List<HabitRatingEntity>
        @Suppress("UNCHECKED_CAST")
        val goals = values[3] as List<GoalEntity>
        @Suppress("UNCHECKED_CAST")
        val goalRatings = values[4] as List<GoalRatingEntity>
        @Suppress("UNCHECKED_CAST")
        val expenses = values[5] as List<ExpenseEntity>

        val entryByIso = entries.associateBy { it.dateIso }
        val habitNameById = habits.associate { it.id to it.title }
        val goalNameById = goals.associate { it.id to it.title }
        val hRatingsByIso = habitRatings.groupBy { it.dateIso }
        val gRatingsByIso = goalRatings.groupBy { it.dateIso }
        val expensesByIso = expenses.groupBy { it.dateIso }

        val pages = (0 until OliveDate2027.TOTAL_DAYS).map { idx ->
            val date = OliveDate2027.dateAtIndex(idx)
            val dateIso = OliveDate2027.formatIso(date)
            val raw = entryByIso[dateIso]?.content
            val doc = if (raw.isNullOrEmpty()) {
                PageDocument(paperStyle = PaperStyle.RULED)
            } else {
                PageDocument.deserialize(raw)
            }
            val words = doc.wordCount()
            val hasDocContent = !raw.isNullOrEmpty() && (
                doc.dayTitle.isNotBlank() ||
                    doc.dayRating != null ||
                    doc.blocks.any { b ->
                        when (b) {
                            is PageBlock.TextBlock -> b.text.isNotBlank()
                            is PageBlock.TableBlock,
                            is PageBlock.ImageBlock,
                            is PageBlock.DividerBlock,
                            -> true
                        }
                    }
                )
            val hList = hRatingsByIso[dateIso].orEmpty()
            val gList = gRatingsByIso[dateIso].orEmpty()
            val eList = expensesByIso[dateIso].orEmpty()

            val habitText = if (hList.isEmpty()) "" else {
                hList.joinToString(" · ") { r ->
                    val name = habitNameById[r.habitId] ?: "Habit"
                    "$name ${r.rating}★"
                }
            }
            val goalText = if (gList.isEmpty()) "" else {
                gList.joinToString(" · ") { r ->
                    val name = goalNameById[r.goalId] ?: "Goal"
                    "$name ${r.rating}★"
                }
            }
            val expenseText = if (eList.isEmpty()) "" else {
                val sum = eList.sumOf { it.amount }
                val fmtSum = if (sum % 1.0 == 0.0) "${sum.toLong()}" else String.format("%.2f", sum)
                "${eList.size} expense(s) · $fmtSum"
            }

            BookPageEntry(
                date = date,
                dateIso = dateIso,
                formattedDate = OliveDate2027.formatEditorTitle(date),
                document = doc,
                wordCount = words,
                habitSummary = habitText,
                goalSummary = goalText,
                expenseSummary = expenseText,
                hasContent = hasDocContent || hList.isNotEmpty() || gList.isNotEmpty() || eList.isNotEmpty(),
            )
        }

        BookReaderUiState(
            isLoading = false,
            pages = pages,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BookReaderUiState(),
    )

    class Factory(private val repository: OliveRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BookReaderViewModel(repository) as T
        }
    }
}
