package co.edu.unicauca.teachlog.data.remote.api

import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionDetailDto
import retrofit2.http.GET
import retrofit2.http.Query

interface ActivitySessionsApi {
    @GET("activity-sessions")
    suspend fun getSessions(
        @Query("started_from") startedFrom: String,
        @Query("started_to") startedTo: String,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
    ): List<ActivitySessionDetailDto>

    @GET("activity-sessions/active")
    suspend fun getActiveSession(): ActivitySessionDetailDto?
}
