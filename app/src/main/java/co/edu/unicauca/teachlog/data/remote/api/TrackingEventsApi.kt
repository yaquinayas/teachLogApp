package co.edu.unicauca.teachlog.data.remote.api

import co.edu.unicauca.teachlog.data.remote.dto.EventBatchRequestDto
import co.edu.unicauca.teachlog.data.remote.dto.EventBatchResponseDto
import retrofit2.http.Body
import retrofit2.http.POST

interface TrackingEventsApi {
    @POST("activity-events/batch")
    suspend fun sendBatch(
        @Body request: EventBatchRequestDto,
    ): EventBatchResponseDto
}
