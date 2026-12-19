package com.olive.diary.ui.search

import com.olive.diary.data.local.entity.CustomPageEntity
import com.olive.diary.data.local.entity.DailyEntryEntity
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.data.local.entity.ReminderEntity
import com.olive.diary.data.model.PageBlock
import com.olive.diary.data.model.PageDocument
import com.olive.diary.ui.components.OliveDate2027
import java.util.Locale

enum class SearchScope(val label: String) {
    ALL("All"),
    DAYS("Days"),
    PAGES("Pages"),
    EXPENSES("Spend"),
    TRACKERS("Trackers"),
}

sealed interface SearchTarget {
    data class DailyPage(val dateIso: String) : SearchTarget
    data class CustomPage(val pageId: Long) : SearchTarget
    data object HabitsGoals : SearchTarget
    data object Reminders : SearchTarget
}

data class SearchHit(
    val id: String,
    val scope: SearchScope,
    val title: String,
    val badge: String,
    val snippet: String,
    val target: SearchTarget,
    val score: Int,
)

/** Pure offline full-text search engine across diary days, custom pages, expenses, trackers, and reminders. */
object OliveSearchEngine {
    private val tagRegex = Regex("#[A-Za-z0-9_]{2,24}")

    fun extractTags(
        dailyEntries: List<DailyEntryEntity>,
        customPages: List<CustomPageEntity>,
    ): List<String> {
        val counts = linkedMapOf<String, Int>()
        fun collect(text: String) {
            tagRegex.findAll(text).forEach { m ->
                val tag = m.value
                counts[tag] = (counts[tag] ?: 0) + 1
            }
        }
        dailyEntries.forEach { entry ->
            val doc = PageDocument.deserialize(entry.content)
            collect(doc.dayTitle)
            doc.blocks.filterIsInstance<PageBlock.TextBlock>().forEach { collect(it.text) }
        }
        customPages.forEach { page ->
            val doc = PageDocument.deserialize(page.content)
            collect(page.title)
            doc.blocks.filterIsInstance<PageBlock.TextBlock>().forEach { collect(it.text) }
        }
        return counts.entries.sortedByDescending { it.value }.map { it.key }.take(12)
    }

    fun search(
        queryRaw: String,
        scope: SearchScope,
        dailyEntries: List<DailyEntryEntity>,
        customPages: List<CustomPageEntity>,
        expenses: List<ExpenseEntity>,
        habits: List<HabitEntity>,
        goals: List<GoalEntity>,
        reminders: List<ReminderEntity>,
    ): List<SearchHit> {
        val q = queryRaw.trim()
        if (q.isEmpty()) return emptyList()
        val qLower = q.lowercase(Locale.getDefault())
        val terms = qLower.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val results = mutableListOf<SearchHit>()

        if (scope == SearchScope.ALL || scope == SearchScope.DAYS) {
            dailyEntries.forEach { entry ->
                val doc = PageDocument.deserialize(entry.content)
                val body = buildString {
                    if (doc.dayTitle.isNotBlank()) append(doc.dayTitle).append('\n')
                    doc.blocks.forEach { block ->
                        when (block) {
                            is PageBlock.TextBlock -> if (block.text.isNotBlank()) append(block.text).append('\n')
                            is PageBlock.TableBlock -> block.rows.forEach { row ->
                                append(row.joinToString(" | ")).append('\n')
                            }
                            else -> Unit
                        }
                    }
                }.trim()
                val hay = "${entry.dateIso}\n$body"
                val hayLower = hay.lowercase(Locale.getDefault())
                if (terms.all { hayLower.contains(it) }) {
                    val date = OliveDate2027.parse2027Date(entry.dateIso)
                    val titleHit = doc.dayTitle.lowercase(Locale.getDefault()).contains(qLower)
                    results.add(
                        SearchHit(
                            id = "day_${entry.dateIso}",
                            scope = SearchScope.DAYS,
                            title = doc.dayTitle.ifBlank { OliveDate2027.formatEditorTitle(date) },
                            badge = if (doc.dayTitle.isNotBlank()) OliveDate2027.formatEditorTitle(date) else "Daily Page",
                            snippet = buildSnippet(body, qLower),
                            target = SearchTarget.DailyPage(entry.dateIso),
                            score = if (titleHit) 120 else 80,
                        ),
                    )
                }
            }
        }

        if (scope == SearchScope.ALL || scope == SearchScope.PAGES) {
            customPages.forEach { page ->
                val doc = PageDocument.deserialize(page.content)
                val body = buildString {
                    doc.blocks.forEach { block ->
                        when (block) {
                            is PageBlock.TextBlock -> if (block.text.isNotBlank()) append(block.text).append('\n')
                            is PageBlock.TableBlock -> block.rows.forEach { row ->
                                append(row.joinToString(" | ")).append('\n')
                            }
                            else -> Unit
                        }
                    }
                }.trim()
                val hayLower = "${page.title}\n$body".lowercase(Locale.getDefault())
                if (terms.all { hayLower.contains(it) }) {
                    val titleHit = page.title.lowercase(Locale.getDefault()).contains(qLower)
                    results.add(
                        SearchHit(
                            id = "page_${page.id}",
                            scope = SearchScope.PAGES,
                            title = page.title,
                            badge = "Custom Page",
                            snippet = buildSnippet(body.ifEmpty { page.title }, qLower),
                            target = SearchTarget.CustomPage(page.id),
                            score = if (titleHit) 115 else 75,
                        ),
                    )
                }
            }
        }

        if (scope == SearchScope.ALL || scope == SearchScope.EXPENSES) {
            expenses.forEach { exp ->
                val hayLower = "${exp.item} ${exp.note} ${exp.dateIso}".lowercase(Locale.getDefault())
                if (terms.all { hayLower.contains(it) }) {
                    val amt = if (exp.amount % 1.0 == 0.0) "${exp.amount.toLong()}" else String.format(Locale.US, "%.2f", exp.amount)
                    val date = OliveDate2027.parse2027Date(exp.dateIso)
                    results.add(
                        SearchHit(
                            id = "exp_${exp.id}",
                            scope = SearchScope.EXPENSES,
                            title = "${exp.item} · $amt",
                            badge = "Expense · ${OliveDate2027.formatEditorTitle(date)}",
                            snippet = exp.note.ifBlank { "Logged on ${exp.dateIso}" },
                            target = SearchTarget.DailyPage(exp.dateIso),
                            score = 90,
                        ),
                    )
                }
            }
        }

        if (scope == SearchScope.ALL || scope == SearchScope.TRACKERS) {
            habits.forEach { habit ->
                if (terms.all { habit.title.lowercase(Locale.getDefault()).contains(it) }) {
                    results.add(
                        SearchHit(
                            id = "habit_${habit.id}",
                            scope = SearchScope.TRACKERS,
                            title = habit.title,
                            badge = "Habit",
                            snippet = "Daily 1–5★ habit tracker",
                            target = SearchTarget.HabitsGoals,
                            score = 85,
                        ),
                    )
                }
            }
            goals.forEach { goal ->
                if (terms.all { "${goal.title} ${goal.startDateIso} ${goal.endDateIso}".lowercase(Locale.getDefault()).contains(it) }) {
                    results.add(
                        SearchHit(
                            id = "goal_${goal.id}",
                            scope = SearchScope.TRACKERS,
                            title = goal.title,
                            badge = "Goal · ${goal.startDateIso} – ${goal.endDateIso}",
                            snippet = "Date-bounded goal tracker",
                            target = SearchTarget.HabitsGoals,
                            score = 85,
                        ),
                    )
                }
            }
            reminders.forEach { rem ->
                if (terms.all { "${rem.title} ${rem.note} ${rem.dateIso}".lowercase(Locale.getDefault()).contains(it) }) {
                    results.add(
                        SearchHit(
                            id = "rem_${rem.id}",
                            scope = SearchScope.TRACKERS,
                            title = rem.title,
                            badge = "Reminder · ${rem.dateIso}",
                            snippet = rem.note.ifBlank { String.format(Locale.US, "%02d:%02d", rem.hour, rem.minute) },
                            target = SearchTarget.Reminders,
                            score = 85,
                        ),
                    )
                }
            }
        }

        return results.sortedWith(compareByDescending<SearchHit> { it.score }.thenByDescending { it.id })
    }

    private fun buildSnippet(text: String, qLower: String): String {
        val compact = text.replace(Regex("\\s+"), " ").trim()
        if (compact.isEmpty()) return ""
        val idx = compact.lowercase(Locale.getDefault()).indexOf(qLower)
        if (idx < 0) return compact.take(110)
        val start = (idx - 35).coerceAtLeast(0)
        val end = (idx + qLower.length + 75).coerceAtMost(compact.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < compact.length) "…" else ""
        return "$prefix${compact.substring(start, end)}$suffix"
    }
}
