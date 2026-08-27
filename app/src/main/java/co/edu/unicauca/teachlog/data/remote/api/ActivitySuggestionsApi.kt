package co.edu.unicauca.teachlog.data.remote.api

import co.edu.unicauca.teachlog.data.remote.dto.ActivitySuggestionDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySuggestionRequestDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySuggestionUpdateRequestDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ActivitySuggestionsApi {
    @POST("activity-suggestions")
    suspend fun create(@Body request: ActivitySuggestionRequestDto): ActivitySuggestionDto

    @GET("activity-suggestions")
    suspend fun getSuggestions(
        @Query("status") status: String? = null,
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0,
    ): List<ActivitySuggestionDto>

    @GET("activity-suggestions/{id}")
    suspend fun getSuggestion(@Path("id") id: String): ActivitySuggestionDto

    @PATCH("activity-suggestions/{id}")
    suspend fun update(
        @Path("id") id: String,
        @Body request: ActivitySuggestionUpdateRequestDto,
    ): ActivitySuggestionDto

    @DELETE("activity-suggestions/{id}")
    suspend fun delete(@Path("id") id: String)
}
