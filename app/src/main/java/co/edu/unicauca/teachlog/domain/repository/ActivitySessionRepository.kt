package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.ActivitySession
import java.time.Instant

interface ActivitySessionRepository {
    suspend fun startLiveSession(
        teacherId: String,
        activity: ActivityReference,
        startedAt: Instant,
    ): ActivitySession
}
