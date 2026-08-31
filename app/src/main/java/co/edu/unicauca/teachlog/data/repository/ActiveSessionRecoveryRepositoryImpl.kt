package co.edu.unicauca.teachlog.data.repository

import androidx.room.withTransaction
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.ActivitySegmentEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionPauseEntity
import co.edu.unicauca.teachlog.data.remote.api.ActivitySessionsApi
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionDetailDto
import co.edu.unicauca.teachlog.domain.model.SessionState
import co.edu.unicauca.teachlog.domain.repository.ActiveSessionRecoveryRepository
import java.io.IOException
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.decodeFromJsonElement
import retrofit2.HttpException

class ActiveSessionRecoveryRepositoryImpl(
    private val database: TeachLogDatabase,
    private val api: ActivitySessionsApi,
) : ActiveSessionRecoveryRepository {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun canStartNewSession(teacherId: String): Boolean {
        if (database.sessionDao().getActiveSession(teacherId) != null) return false

        val response = try {
            api.getActiveSession()
        } catch (_: IOException) {
            return true
        } catch (error: HttpException) {
            if (error.code() == HTTP_NOT_FOUND) return true
            throw error
        }
        if (response.code() == HTTP_NOT_FOUND) return true
        if (!response.isSuccessful) throw HttpException(response)
        val body = response.body() ?: return true
        if (body == JsonNull) return true
        val remote = json.decodeFromJsonElement<ActivitySessionDetailDto>(body)

        require(remote.teacher_id == teacherId) { "Active session belongs to another teacher" }
        import(remote)
        return false
    }

    private suspend fun import(remote: ActivitySessionDetailDto) = database.withTransaction {
        val state = SessionState.valueOf(remote.state.uppercase())
        require(state == SessionState.STARTED || state == SessionState.PAUSED) {
            "Active endpoint returned a closed session"
        }
        database.sessionDao().upsertSession(
            SessionEntity(
                id = remote.id,
                teacherId = remote.teacher_id,
                captureMode = remote.capture_mode.uppercase(),
                state = state.name,
                startedAtEpochMillis = Instant.parse(remote.started_at).toEpochMilli(),
                endedAtEpochMillis = remote.ended_at?.let(Instant::parse)?.toEpochMilli(),
                version = remote.version,
                teachingContextId = remote.teaching_context_id,
                periodId = remote.period?.id,
                periodCode = remote.period?.code,
                periodLabel = remote.period?.displayName,
                periodStartDate = remote.period?.start_date,
                periodEndDate = remote.period?.end_date,
                courseId = remote.course?.id,
                courseCode = remote.course?.code,
                courseName = remote.course?.name,
                groupId = remote.group?.id,
                groupCode = remote.group?.code,
                groupName = remote.group?.name,
            )
        )
        database.sessionDao().deleteSegments(remote.id)
        database.sessionDao().deletePauses(remote.id)
        remote.segments.forEach { segment ->
            database.sessionDao().upsertSegment(
                ActivitySegmentEntity(
                    id = segment.id,
                    sessionId = remote.id,
                    activityDefinitionId = segment.activity_definition_id,
                    activityName = segment.activity_name,
                    startedAtEpochMillis = Instant.parse(segment.started_at).toEpochMilli(),
                    endedAtEpochMillis = segment.ended_at?.let(Instant::parse)?.toEpochMilli(),
                )
            )
        }
        reconstructPauses(remote).forEach { pause ->
            database.sessionDao().upsertPause(pause)
        }
    }

    private fun reconstructPauses(remote: ActivitySessionDetailDto): List<SessionPauseEntity> {
        val pauses = mutableListOf<SessionPauseEntity>()
        var pauseStart: Long? = null
        remote.events.sortedBy { Instant.parse(it.occurred_at) }.forEach { event ->
            when (event.event_type) {
                "SessionPaused" -> pauseStart = Instant.parse(event.occurred_at).toEpochMilli()
                "SessionResumed" -> pauseStart?.let { startedAt ->
                    pauses += SessionPauseEntity(
                        sessionId = remote.id,
                        startedAtEpochMillis = startedAt,
                        endedAtEpochMillis = Instant.parse(event.occurred_at).toEpochMilli(),
                    )
                    pauseStart = null
                }
            }
        }
        pauseStart?.let {
            pauses += SessionPauseEntity(remote.id, it, endedAtEpochMillis = null)
        }
        return pauses
    }

    private companion object {
        const val HTTP_NOT_FOUND = 404
    }
}
