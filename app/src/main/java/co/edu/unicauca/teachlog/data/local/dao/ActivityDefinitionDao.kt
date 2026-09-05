package co.edu.unicauca.teachlog.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import co.edu.unicauca.teachlog.data.local.entity.ActivityDefinitionEntity

@Dao
interface ActivityDefinitionDao {
    @Upsert
    suspend fun upsertAll(definitions: List<ActivityDefinitionEntity>)

    @Query(
        "SELECT * FROM activity_definitions WHERE teacherId = :teacherId " +
            "AND teachingContextId = :teachingContextId AND id IN (:ids)"
    )
    suspend fun getByIds(
        teacherId: String,
        teachingContextId: String,
        ids: List<String>,
    ): List<ActivityDefinitionEntity>

    @Query(
        "SELECT * FROM activity_definitions WHERE teacherId = :teacherId " +
            "AND teachingContextId = :teachingContextId " +
            "AND isActive = 1 AND (:search = '' OR code LIKE '%' || :search || '%' " +
            "OR name LIKE '%' || :search || '%') ORDER BY name LIMIT :limit OFFSET :offset"
    )
    suspend fun getActivePage(
        teacherId: String,
        teachingContextId: String,
        search: String,
        limit: Int,
        offset: Int,
    ): List<ActivityDefinitionEntity>

    @Query(
        "SELECT MAX(cachedAtEpochMillis) FROM activity_definitions " +
            "WHERE teacherId = :teacherId AND teachingContextId = :teachingContextId"
    )
    suspend fun getLastCachedAt(
        teacherId: String,
        teachingContextId: String,
    ): Long?

    @Query(
        "SELECT * FROM activity_definitions WHERE teacherId = :teacherId " +
            "AND teachingContextId = :teachingContextId AND isActive = 1 " +
            "AND lastUsedAtEpochMillis IS NOT NULL ORDER BY lastUsedAtEpochMillis DESC LIMIT :limit"
    )
    suspend fun getRecent(
        teacherId: String,
        teachingContextId: String,
        limit: Int,
    ): List<ActivityDefinitionEntity>

    @Query(
        "UPDATE activity_definitions SET lastUsedAtEpochMillis = :usedAtEpochMillis " +
            "WHERE teacherId = :teacherId AND teachingContextId = :teachingContextId " +
            "AND id = :definitionId AND isActive = 1"
    )
    suspend fun markUsed(
        teacherId: String,
        teachingContextId: String,
        definitionId: String,
        usedAtEpochMillis: Long,
    ): Int
}
