package co.edu.unicauca.teachlog.data.remote.api

import co.edu.unicauca.teachlog.data.remote.dto.FormDto
import co.edu.unicauca.teachlog.data.remote.dto.SubmitResponseDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface FormsApi {
/*
    @GET("forms/api/today")
    suspend fun getTodayForm(): FormDto */

    @GET("forms/95f48595-f408-4dcc-923a-f17c72ea843b/last_version")
    suspend fun getTodayForm(): FormDto

    @POST("forms/79a11ae7-1ea2-4c5b-a857-2dc13adc6231/versions/c3a4971a-f97c-4e0e-9237-4f8c4dd7c70c/responses1")
    suspend fun submitResponse(
        @Body request: SubmitResponseDto
    )
}