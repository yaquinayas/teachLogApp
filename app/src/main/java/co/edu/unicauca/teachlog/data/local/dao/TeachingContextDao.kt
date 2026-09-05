package co.edu.unicauca.teachlog.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import co.edu.unicauca.teachlog.data.local.entity.TeachingContextEntity

@Dao
interface TeachingContextDao {
    @Upsert
    suspend fun upsertAll(contexts: List<TeachingContextEntity>)

    @Query("DELETE FROM teaching_contexts WHERE teacherId = :teacherId")
    suspend fun deleteByTeacher(teacherId: String)

    @Query(
        "SELECT * FROM teaching_contexts WHERE teacherId = :teacherId " +
            "ORDER BY periodStartDate DESC, courseName, groupName"
    )
    suspend fun getByTeacher(teacherId: String): List<TeachingContextEntity>

    @Query("SELECT MAX(cachedAtEpochMillis) FROM teaching_contexts WHERE teacherId = :teacherId")
    suspend fun getLastCachedAt(teacherId: String): Long?
}
