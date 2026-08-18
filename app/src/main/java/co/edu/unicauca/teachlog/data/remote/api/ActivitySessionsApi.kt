package co.edu.unicauca.teachlog.data.remote.api

import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionDetailDto
import retrofit2.http.GET

interface ActivitySessionsApi {
    @GET("activity-sessions/active")
    suspend fun getActiveSession(): ActivitySessionDetailDto?
}
