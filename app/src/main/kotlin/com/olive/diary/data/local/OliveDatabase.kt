package com.olive.diary.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.olive.diary.data.local.dao.CustomPageDao
import com.olive.diary.data.local.dao.DailyEntryDao
import com.olive.diary.data.local.dao.ExpenseDao
import com.olive.diary.data.local.dao.GoalDao
import com.olive.diary.data.local.dao.HabitDao
import com.olive.diary.data.local.dao.PinnedSlotDao
import com.olive.diary.data.local.dao.ProfileDao
import com.olive.diary.data.local.dao.ReminderDao
import com.olive.diary.data.local.dao.SecretEntryDao
import com.olive.diary.data.local.dao.SecretPageDao
import com.olive.diary.data.local.entity.CustomPageEntity
import com.olive.diary.data.local.entity.DailyEntryEntity
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.GoalRatingEntity
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.data.local.entity.HabitRatingEntity
import com.olive.diary.data.local.entity.PinnedSlotEntity
import com.olive.diary.data.local.entity.ProfileEntity
import com.olive.diary.data.local.entity.ReminderEntity
import com.olive.diary.data.local.entity.SecretEntryEntity
import com.olive.diary.data.local.entity.SecretPageEntity

/** Local Room SQLite database for Olive using Write-Ahead Logging for durability. */
@Database(
    entities = [
        ProfileEntity::class,
        DailyEntryEntity::class,
        CustomPageEntity::class,
        PinnedSlotEntity::class,
        SecretEntryEntity::class,
        SecretPageEntity::class,
        HabitEntity::class,
        HabitRatingEntity::class,
        GoalEntity::class,
        GoalRatingEntity::class,
        ExpenseEntity::class,
        ReminderEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
abstract class OliveDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun dailyEntryDao(): DailyEntryDao
    abstract fun customPageDao(): CustomPageDao
    abstract fun pinnedSlotDao(): PinnedSlotDao
    abstract fun secretEntryDao(): SecretEntryDao
    abstract fun secretPageDao(): SecretPageDao
    abstract fun habitDao(): HabitDao
    abstract fun goalDao(): GoalDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        private const val DATABASE_NAME = "olive_2027.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profiles ADD COLUMN sync_id TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE profiles ADD COLUMN updated_at INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "UPDATE profiles SET sync_id = lower(hex(randomblob(16))), updated_at = created_at",
                )
                db.execSQL("ALTER TABLE custom_pages ADD COLUMN sync_id TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "UPDATE custom_pages SET sync_id = lower(hex(randomblob(16)))",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS secret_pages (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        profile_id INTEGER NOT NULL,
                        title_encrypted_base64 TEXT NOT NULL,
                        content_encrypted_base64 TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL,
                        FOREIGN KEY(profile_id) REFERENCES profiles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_secret_pages_profile_id ON secret_pages(profile_id)",
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS habits (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        profile_id INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        FOREIGN KEY(profile_id) REFERENCES profiles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_habits_profile_id ON habits(profile_id)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS habit_ratings (
                        habit_id INTEGER NOT NULL,
                        profile_id INTEGER NOT NULL,
                        date_iso TEXT NOT NULL,
                        rating INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL,
                        PRIMARY KEY(habit_id, date_iso),
                        FOREIGN KEY(habit_id) REFERENCES habits(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(profile_id) REFERENCES profiles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_habit_ratings_profile_id_date_iso ON habit_ratings(profile_id, date_iso)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS goals (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        profile_id INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        start_date_iso TEXT NOT NULL,
                        end_date_iso TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        FOREIGN KEY(profile_id) REFERENCES profiles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goals_profile_id ON goals(profile_id)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS goal_ratings (
                        goal_id INTEGER NOT NULL,
                        profile_id INTEGER NOT NULL,
                        date_iso TEXT NOT NULL,
                        rating INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL,
                        PRIMARY KEY(goal_id, date_iso),
                        FOREIGN KEY(goal_id) REFERENCES goals(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(profile_id) REFERENCES profiles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_goal_ratings_profile_id_date_iso ON goal_ratings(profile_id, date_iso)",
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS expenses (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        profile_id INTEGER NOT NULL,
                        date_iso TEXT NOT NULL,
                        item TEXT NOT NULL,
                        amount REAL NOT NULL,
                        note TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL,
                        FOREIGN KEY(profile_id) REFERENCES profiles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_expenses_profile_id_date_iso ON expenses(profile_id, date_iso)",
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS reminders (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        profile_id INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        note TEXT NOT NULL,
                        date_iso TEXT NOT NULL,
                        hour INTEGER NOT NULL,
                        minute INTEGER NOT NULL,
                        trigger_at_millis INTEGER NOT NULL,
                        is_enabled INTEGER NOT NULL,
                        created_at INTEGER NOT NULL,
                        FOREIGN KEY(profile_id) REFERENCES profiles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_reminders_profile_id_trigger_at_millis ON reminders(profile_id, trigger_at_millis)",
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profiles ADD COLUMN google_account_name TEXT")
                db.execSQL("ALTER TABLE profiles ADD COLUMN google_calendar_id INTEGER")
                db.execSQL("ALTER TABLE profiles ADD COLUMN google_calendar_name TEXT")
                db.execSQL("ALTER TABLE reminders ADD COLUMN calendar_event_id INTEGER")
            }
        }

        fun build(context: Context): OliveDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                OliveDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
        }
    }
}
