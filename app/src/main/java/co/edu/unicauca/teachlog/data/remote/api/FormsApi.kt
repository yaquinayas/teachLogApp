package co.edu.unicauca.teachlog.data.remote.api

import co.edu.unicauca.teachlog.data.remote.dto.FormDto
import retrofit2.http.GET

interface FormsApi {
/*
    @GET("forms/api/today")
    suspend fun getTodayForm(): FormDto */

    @GET("forms/95f48595-f408-4dcc-923a-f17c72ea843b/last_version")
    suspend fun getTodayForm(): FormDto
}