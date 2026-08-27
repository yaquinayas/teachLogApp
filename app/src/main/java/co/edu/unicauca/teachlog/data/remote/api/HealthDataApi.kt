package co.edu.unicauca.teachlog.data.remote.api

import co.edu.unicauca.teachlog.data.remote.dto.HealthBatchRequestDto
import co.edu.unicauca.teachlog.data.remote.dto.HealthBatchResponseDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface HealthDataApi {
    @POST("health-data/batch")
    suspend fun sendBatch(@Body request: HealthBatchRequestDto): Response<HealthBatchResponseDto>
}
