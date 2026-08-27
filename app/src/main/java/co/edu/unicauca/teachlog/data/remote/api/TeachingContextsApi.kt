package co.edu.unicauca.teachlog.data.remote.api

import co.edu.unicauca.teachlog.data.remote.dto.TeachingContextsResponseDto
import retrofit2.http.GET

interface TeachingContextsApi {
    @GET("users/me/teaching-contexts")
    suspend fun getTeachingContexts(): TeachingContextsResponseDto
}
