package co.edu.unicauca.teachlog.data.repository

import androidx.room.withTransaction
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.ActivitySegmentEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionPauseEntity
import co.edu.unicauca.teachlog.data.local.model.SessionWithDetails
import co.edu.unicauca.teachlog.data.remote.api.ActivitySessionsApi
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionDetailDto
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.ActivitySegment
import co.edu.unicauca.teachlog.domain.model.ActivitySession
import co.edu.unicauca.teachlog.domain.model.AcademicGroup
import co.edu.unicauca.teachlog.domain.model.AcademicPeriod
import co.edu.unicauca.teachlog.domain.model.Course
import co.edu.unicauca.teachlog.domain.model.TeachingContext
import co.edu.unicauca.teachlog.domain.model.CaptureMode
import co.edu.unicauca.teachlog.domain.model.SessionPause
import co.edu.unicauca.teachlog.domain.model.SessionState
import co.edu.unicauca.teachlog.domain.model.SessionSyncState
import co.edu.unicauca.teachlog.domain.repository.SessionHistoryPage
import co.edu.unicauca.teachlog.domain.repository.LocalSessionHistory
import co.edu.unicauca.teachlog.domain.repository.SessionHistoryRepository
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class SessionHistoryRepositoryImpl(
    private val database: TeachLogDatabase,
    private val api: ActivitySessionsApi,
) : SessionHistoryRepository {
    override fun observeLocalHistory(teacherId: String): Flow<LocalSessionHistory> =
        combine(
            database.sessionDao().observeHistory(teacherId),
            database.pendingEventDao().observeByTeacher(teacherId),
        ) { storedSessions, events ->
            val statesBySession = events.groupBy { it.sessionId }
                .mapValues { (_, sessionEvents) ->
                    sessionEvents.map { it.syncState }.toDisplayState()
                }
            val sessions = storedSessions.map { it.toDomain() }
            LocalSessionHistory(
                sessions = sessions,
                syncStates = sessions.associate { session ->
                    session.id to statesBySession[session.id.toString()]
                },
            )
        }

    override suspend fun loadPage(teacherId: String, offset: Int): SessionHistoryPage {
        val remote = try {
            api.getSessions(limit = PAGE_SIZE, offset = offset)
        } catch (_: IOException) {
            null
        }
        remote?.forEach { summary ->
            if (!database.pendingEventDao().hasProtectedChanges(summary.id)) {
                try {
                    importDetail(teacherId, api.getSession(summary.id))
                } catch (_: IOException) {
                    // La página local sigue disponible y se completará en el siguiente reintento.
                }
            }
        }
        val sessions = database.sessionDao().getHistoryPage(teacherId, PAGE_SIZE, offset)
            .map { it.toDomain() }
        val syncStates = sessions.associate { session ->
            session.id to database.pendingEventDao().getSyncStates(session.id.toString()).toDisplayState()
        }
        val localHasMore = database.sessionDao().countByTeacher(teacherId) > offset + sessions.size
        return SessionHistoryPage(
            sessions = sessions,
            syncStates = syncStates,
            hasMore = localHasMore || remote?.size == PAGE_SIZE,
        )
    }

    override suspend fun refreshDetail(
        teacherId: String,
        sessionId: String,
    ): ActivitySession {
        if (!database.pendingEventDao().hasProtectedChanges(sessionId)) {
            try {
                importDetail(teacherId, api.getSession(sessionId))
            } catch (_: IOException) {
                // Se permite editar la copia local cuando no hay conectividad.
            }
        }
        return requireNotNull(database.sessionDao().getSession(sessionId)) {
            "Session not found"
        }.also {
            require(it.session.teacherId == teacherId) { "Session belongs to another teacher" }
        }.toDomain()
    }

    private suspend fun importDetail(
        teacherId: String,
        remote: ActivitySessionDetailDto,
    ) {
        require(remote.teacher_id == teacherId) { "Remote session belongs to another teacher" }
        database.withTransaction {
            database.sessionDao().upsertSession(
                SessionEntity(
                    id = remote.id,
                    teacherId = teacherId,
                    captureMode = remote.capture_mode.uppercase(),
                    state = remote.state.uppercase(),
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
    }

    private fun reconstructPauses(remote: ActivitySessionDetailDto): List<SessionPauseEntity> {
        val result = mutableListOf<SessionPauseEntity>()
        var startedAt: Long? = null
        remote.events.sortedBy { Instant.parse(it.occurred_at) }.forEach { event ->
            when (event.event_type) {
                "SessionPaused" -> startedAt = Instant.parse(event.occurred_at).toEpochMilli()
                "SessionResumed" -> startedAt?.let { start ->
                    result += SessionPauseEntity(
                        sessionId = remote.id,
                        startedAtEpochMillis = start,
                        endedAtEpochMillis = Instant.parse(event.occurred_at).toEpochMilli(),
                    )
                    startedAt = null
                }
                "SessionCompleted", "SessionCancelled" -> startedAt?.let { start ->
                    result += SessionPauseEntity(
                        sessionId = remote.id,
                        startedAtEpochMillis = start,
                        endedAtEpochMillis = Instant.parse(event.occurred_at).toEpochMilli(),
                    )
                    startedAt = null
                }
            }
        }
        startedAt?.let { result += SessionPauseEntity(remote.id, it, null) }
        return result
    }

    private fun SessionWithDetails.toDomain() = ActivitySession(
        id = UUID.fromString(session.id),
        captureMode = CaptureMode.valueOf(session.captureMode),
        state = SessionState.valueOf(session.state),
        startedAt = Instant.ofEpochMilli(session.startedAtEpochMillis),
        endedAt = session.endedAtEpochMillis?.let(Instant::ofEpochMilli),
        segments = segments.sortedBy { it.startedAtEpochMillis }.map { segment ->
            ActivitySegment(
                id = UUID.fromString(segment.id),
                sessionId = UUID.fromString(segment.sessionId),
                activity = ActivityReference(
                    UUID.fromString(segment.activityDefinitionId),
                    segment.activityName,
                ),
                startedAt = Instant.ofEpochMilli(segment.startedAtEpochMillis),
                endedAt = segment.endedAtEpochMillis?.let(Instant::ofEpochMilli),
            )
        },
        pauses = pauses.sortedBy { it.startedAtEpochMillis }.map { pause ->
            SessionPause(
                Instant.ofEpochMilli(pause.startedAtEpochMillis),
                pause.endedAtEpochMillis?.let(Instant::ofEpochMilli),
            )
        },
        version = session.version,
        teachingContextId = session.teachingContextId?.let(UUID::fromString),
        teachingContext = session.toTeachingContext(),
    )

    private fun SessionEntity.toTeachingContext(): TeachingContext? {
        val contextId = teachingContextId ?: return null
        return TeachingContext(
            id = UUID.fromString(contextId),
            period = AcademicPeriod(
                id = UUID.fromString(periodId ?: return null),
                code = periodCode ?: return null,
                label = periodLabel ?: return null,
                startDate = LocalDate.parse(periodStartDate ?: return null),
                endDate = LocalDate.parse(periodEndDate ?: return null),
            ),
            course = Course(
                id = UUID.fromString(courseId ?: return null),
                code = courseCode ?: return null,
                name = courseName ?: return null,
            ),
            group = AcademicGroup(
                id = UUID.fromString(groupId ?: return null),
                code = groupCode ?: return null,
                name = groupName ?: return null,
            ),
        )
    }

    private fun List<String>.toDisplayState(): SessionSyncState? = when {
        any { it == "ERROR" } -> SessionSyncState.ERROR
        any { it == "PENDING" || it == "SYNCING" } -> SessionSyncState.PENDING
        isNotEmpty() && all { it == "SYNCED" } -> SessionSyncState.SYNCED
        else -> null
    }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
