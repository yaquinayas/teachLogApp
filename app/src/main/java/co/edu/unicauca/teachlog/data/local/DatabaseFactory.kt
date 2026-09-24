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
        ).addMigrations(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_10_11,
        ).fallbackToDestructiveMigration(dropAllTables = true).build()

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

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `teaching_contexts` (" +
                    "`teacherId` TEXT NOT NULL, `id` TEXT NOT NULL, " +
                    "`periodId` TEXT NOT NULL, `periodCode` TEXT NOT NULL, " +
                    "`periodLabel` TEXT NOT NULL, `periodStartDate` TEXT NOT NULL, " +
                    "`periodEndDate` TEXT NOT NULL, `courseId` TEXT NOT NULL, " +
                    "`courseCode` TEXT NOT NULL, `courseName` TEXT NOT NULL, " +
                    "`groupId` TEXT NOT NULL, `groupCode` TEXT NOT NULL, " +
                    "`groupName` TEXT NOT NULL, `cachedAtEpochMillis` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`teacherId`, `id`))"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_teaching_contexts_teacherId` " +
                    "ON `teaching_contexts` (`teacherId`)"
            )
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `sessions` ADD COLUMN `teachingContextId` TEXT")
        }
    }

    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `activity_definitions_new` (" +
                    "`teacherId` TEXT NOT NULL, `teachingContextId` TEXT NOT NULL, " +
                    "`id` TEXT NOT NULL, `code` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                    "`description` TEXT, `isActive` INTEGER NOT NULL, " +
                    "`updatedAt` TEXT NOT NULL, `cachedAtEpochMillis` INTEGER NOT NULL, " +
                    "`lastUsedAtEpochMillis` INTEGER, `modelId` TEXT, `modelCode` TEXT, " +
                    "`modelName` TEXT, `categoryId` TEXT, `categoryCode` TEXT, " +
                    "`categoryName` TEXT, PRIMARY KEY(`teacherId`, `teachingContextId`, `id`))"
            )
            db.execSQL(
                "INSERT INTO `activity_definitions_new` (" +
                    "`teacherId`, `teachingContextId`, `id`, `code`, `name`, `description`, " +
                    "`isActive`, `updatedAt`, `cachedAtEpochMillis`, `lastUsedAtEpochMillis`) " +
                    "SELECT `teacherId`, '', `id`, `code`, `name`, `description`, `isActive`, " +
                    "`updatedAt`, `cachedAtEpochMillis`, `lastUsedAtEpochMillis` " +
                    "FROM `activity_definitions`"
            )
            db.execSQL("DROP TABLE `activity_definitions`")
            db.execSQL("ALTER TABLE `activity_definitions_new` RENAME TO `activity_definitions`")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS " +
                    "`index_activity_definitions_teacherId_teachingContextId_isActive_name` " +
                    "ON `activity_definitions` (`teacherId`, `teachingContextId`, `isActive`, `name`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS " +
                    "`index_activity_definitions_teacherId_teachingContextId_lastUsedAtEpochMillis` " +
                    "ON `activity_definitions` (`teacherId`, `teachingContextId`, `lastUsedAtEpochMillis`)"
            )
        }
    }

    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `activity_definitions` ADD COLUMN `categorySortOrder` INTEGER"
            )
            db.execSQL("UPDATE `activity_definitions` SET `cachedAtEpochMillis` = 0")
        }
    }
}
