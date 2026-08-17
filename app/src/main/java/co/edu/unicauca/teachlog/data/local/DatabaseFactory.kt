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
        ).addMigrations(MIGRATION_1_2).build()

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
}
