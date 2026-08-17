package co.edu.unicauca.teachlog.data.remote.api

import co.edu.unicauca.teachlog.data.remote.dto.ActivityDefinitionDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface ActivityDefinitionsApi {
    @GET("activity-definitions")
    suspend fun getDefinitions(
        @Query("active") active: Boolean = true,
        @Query("search") search: String? = null,
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0,
    ): List<ActivityDefinitionDto>

    @GET("activity-definitions/{id}")
    suspend fun getDefinition(@Path("id") id: String): ActivityDefinitionDto
}
