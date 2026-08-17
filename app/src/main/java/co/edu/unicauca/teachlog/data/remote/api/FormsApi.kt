package co.edu.unicauca.teachlog.data.remote.api

import co.edu.unicauca.teachlog.data.remote.dto.FormDto
import co.edu.unicauca.teachlog.data.remote.dto.SubmitResponseDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface FormsApi {
/*
    @GET("forms/api/today")
    suspend fun getTodayForm(): FormDto */

    @GET("forms/{form_id}/last_version")
    suspend fun getTodayForm(
        @Path("form_id") formId: String,
    ): FormDto

    @POST("forms/{form_id}/versions/{version_id}/saveresponse")
    suspend fun submitResponse(
        @Path("form_id") formId: String,
        @Path("version_id") versionId: String,
        @Body request: SubmitResponseDto
    )
}
