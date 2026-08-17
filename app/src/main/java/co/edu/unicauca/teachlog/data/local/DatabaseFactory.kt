package co.edu.unicauca.teachlog.data.local

import android.content.Context
import androidx.room.Room

object DatabaseFactory {
    fun create(context: Context): TeachLogDatabase =
        Room.databaseBuilder(
            context.applicationContext,
            TeachLogDatabase::class.java,
            DATABASE_NAME,
        ).build()

    private const val DATABASE_NAME = "teachlog.db"
}
