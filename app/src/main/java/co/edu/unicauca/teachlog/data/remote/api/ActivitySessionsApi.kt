package co.edu.unicauca.teachlog.data.remote.api

import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionDetailDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionSummaryDto
import kotlinx.serialization.json.JsonElement
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.Response

interface ActivitySessionsApi {
    @GET("activity-sessions")
    suspend fun getSessions(
        @Query("started_from") startedFrom: String? = null,
        @Query("started_to") startedTo: String? = null,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
    ): List<ActivitySessionSummaryDto>

    @GET("activity-sessions/{session_id}")
    suspend fun getSession(
        @Path("session_id") sessionId: String,
    ): ActivitySessionDetailDto

    @GET("activity-sessions/active")
    suspend fun getActiveSession(): Response<JsonElement>
}
