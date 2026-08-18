package co.edu.unicauca.teachlog.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseFactory {
    fun create(context: Context): TeachLogDatabase =
        Room.databaseBuilder(
            context.applicationContext,
            TeachLogDatabase::class.java,
            DATABASE_NAME,
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()

    private const val DATABASE_NAME = "teachlog.db"

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `activity_definitions` (" +
                    "`teacherId` TEXT NOT NULL, `id` TEXT NOT NULL, `code` TEXT NOT NULL, " +
                    "`name` TEXT NOT NULL, `description` TEXT, `isActive` INTEGER NOT NULL, " +
                    "`updatedAt` TEXT NOT NULL, `cachedAtEpochMillis` INTEGER NOT NULL, " +
                    "`lastUsedAtEpochMillis` INTEGER, PRIMARY KEY(`teacherId`, `id`))"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_activity_definitions_teacherId_isActive_name` " +
                    "ON `activity_definitions` (`teacherId`, `isActive`, `name`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_activity_definitions_teacherId_lastUsedAtEpochMillis` " +
                    "ON `activity_definitions` (`teacherId`, `lastUsedAtEpochMillis`)"
            )
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `pending_events` ADD COLUMN `batchId` TEXT")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_pending_events_batchId` " +
                    "ON `pending_events` (`batchId`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `session_edit_drafts` (" +
                    "`sessionId` TEXT NOT NULL, `teacherId` TEXT NOT NULL, " +
                    "`startedAtEpochMillis` INTEGER NOT NULL, `endedAtEpochMillis` INTEGER NOT NULL, " +
                    "`status` TEXT NOT NULL, `batchId` TEXT, `lastError` TEXT, " +
                    "`updatedAtEpochMillis` INTEGER NOT NULL, PRIMARY KEY(`sessionId`), " +
                    "FOREIGN KEY(`sessionId`) REFERENCES `sessions`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_session_edit_drafts_teacherId` " +
                    "ON `session_edit_drafts` (`teacherId`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_session_edit_drafts_batchId` " +
                    "ON `session_edit_drafts` (`batchId`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `draft_activity_periods` (" +
                    "`id` TEXT NOT NULL, `sessionId` TEXT NOT NULL, " +
                    "`activityDefinitionId` TEXT, `activityName` TEXT, " +
                    "`startedAtEpochMillis` INTEGER NOT NULL, `endedAtEpochMillis` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`id`), FOREIGN KEY(`sessionId`) REFERENCES " +
                    "`session_edit_drafts`(`sessionId`) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_draft_activity_periods_sessionId` " +
                    "ON `draft_activity_periods` (`sessionId`)"
            )
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `retrospective_drafts` (" +
                    "`id` TEXT NOT NULL, `teacherId` TEXT NOT NULL, `zoneId` TEXT NOT NULL, " +
                    "`startedAtEpochMillis` INTEGER NOT NULL, `endedAtEpochMillis` INTEGER NOT NULL, " +
                    "`status` TEXT NOT NULL, `batchId` TEXT, `lastError` TEXT, " +
                    "`updatedAtEpochMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_retrospective_drafts_teacherId` " +
                    "ON `retrospective_drafts` (`teacherId`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_retrospective_drafts_batchId` " +
                    "ON `retrospective_drafts` (`batchId`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `retrospective_periods` (" +
                    "`id` TEXT NOT NULL, `draftId` TEXT NOT NULL, " +
                    "`activityDefinitionId` TEXT, `activityName` TEXT, " +
                    "`startedAtEpochMillis` INTEGER NOT NULL, `endedAtEpochMillis` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`id`), FOREIGN KEY(`draftId`) REFERENCES " +
                    "`retrospective_drafts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_retrospective_periods_draftId` " +
                    "ON `retrospective_periods` (`draftId`)"
            )
        }
    }
}
