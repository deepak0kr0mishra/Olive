package com.olive.diary.ui.search

import com.olive.diary.data.local.entity.CustomPageEntity
import com.olive.diary.data.local.entity.DailyEntryEntity
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.data.local.entity.ReminderEntity
import com.olive.diary.data.model.PageBlock
import com.olive.diary.data.model.PageDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineTest {
    @Test
    fun search_matchesDaysPagesExpensesTrackersAndExtractsTags() {
        val dailyEntries = listOf(
            DailyEntryEntity(
                id = 1,
                profileId = 1,
                dateIso = "2027-02-10",
                content = PageDocument.serialize(
                    PageDocument(
                        dayTitle = "Kyoto Trip Planning",
                        blocks = listOf(
                            PageBlock.TextBlock(id = "1", text = "Booked flight and #travel journal"),
                            PageBlock.TableBlock(id = "2", rows = listOf(listOf("Hotel", "Confirmed"))),
                        ),
                    ),
                ),
                updatedAt = 100L,
            ),
        )
        val customPages = listOf(
            CustomPageEntity(
                id = 7,
                profileId = 1,
                title = "Reading List",
                content = PageDocument.serialize(
                    PageDocument(blocks = listOf(PageBlock.TextBlock(id = "p1", text = "Design of Everyday Things #travel"))),
                ),
                createdAt = 10L,
                updatedAt = 20L,
            ),
        )
        val expenses = listOf(
            ExpenseEntity(1, 1, "2027-02-10", "Train Ticket", 1500.0, "Kyoto express", 10L, 10L),
        )
        val habits = listOf(HabitEntity(1, 1, "Meditation", 10L))
        val goals = listOf(GoalEntity(1, 1, "Finish Kyoto Album", "2027-02-01", "2027-02-28", 10L))
        val reminders = listOf(
            ReminderEntity(1, 1, "Pack passport", "Before Kyoto flight", "2027-02-09", 9, 0, 999L, true, 10L),
        )

        val tags = OliveSearchEngine.extractTags(dailyEntries, customPages)
        assertEquals(listOf("#travel"), tags)

        val kyotoAll = OliveSearchEngine.search(
            queryRaw = "Kyoto",
            scope = SearchScope.ALL,
            dailyEntries = dailyEntries,
            customPages = customPages,
            expenses = expenses,
            habits = habits,
            goals = goals,
            reminders = reminders,
        )
        // Should match DailyPage ("Kyoto Trip Planning"), Expense ("Train Ticket"), Goal ("Finish Kyoto Album"), Reminder ("Pack passport")
        assertEquals(4, kyotoAll.size)
        assertTrue(kyotoAll.any { it.target == SearchTarget.DailyPage("2027-02-10") })
        assertTrue(kyotoAll.any { it.target == SearchTarget.HabitsGoals })
        assertTrue(kyotoAll.any { it.target == SearchTarget.Reminders })

        val pagesOnly = OliveSearchEngine.search(
            queryRaw = "#travel",
            scope = SearchScope.PAGES,
            dailyEntries = dailyEntries,
            customPages = customPages,
            expenses = expenses,
            habits = habits,
            goals = goals,
            reminders = reminders,
        )
        assertEquals(1, pagesOnly.size)
        assertEquals(SearchTarget.CustomPage(7L), pagesOnly.single().target)
    }
}
