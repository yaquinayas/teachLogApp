package co.edu.unicauca.teachlog.data.repository

import androidx.room.withTransaction
import co.edu.unicauca.teachlog.data.local.EventPayloadCodec
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.ActivitySegmentEntity
import co.edu.unicauca.teachlog.data.local.entity.DeviceStateEntity
import co.edu.unicauca.teachlog.data.local.entity.PendingEventEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionPauseEntity
import co.edu.unicauca.teachlog.data.local.model.SessionWithDetails
import co.edu.unicauca.teachlog.domain.model.ActivityEvent
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.ActivitySegment
import co.edu.unicauca.teachlog.domain.model.ActivitySession
import co.edu.unicauca.teachlog.domain.model.AcademicGroup
import co.edu.unicauca.teachlog.domain.model.AcademicPeriod
import co.edu.unicauca.teachlog.domain.model.Course
import co.edu.unicauca.teachlog.domain.model.TeachingContext
import co.edu.unicauca.teachlog.domain.model.CaptureMode
import co.edu.unicauca.teachlog.domain.model.ClassificationState
import co.edu.unicauca.teachlog.domain.model.EventSyncState
import co.edu.unicauca.teachlog.domain.model.SessionState
import co.edu.unicauca.teachlog.domain.model.SessionPause
import co.edu.unicauca.teachlog.domain.model.classification
import co.edu.unicauca.teachlog.domain.repository.ActivitySessionRepository
import co.edu.unicauca.teachlog.domain.repository.SessionDiscardResult
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ActivitySessionRepositoryImpl(
    private val database: TeachLogDatabase,
    private val payloadCodec: EventPayloadCodec = EventPayloadCodec(),
    private val uuidFactory: () -> UUID = UUID::randomUUID,
) : ActivitySessionRepository {
    override fun observeActiveSession(teacherId: String): Flow<ActivitySession?> =
        database.sessionDao().observeActiveSession(teacherId).map { it?.toDomain() }

    override fun observePendingClassificationSessions(
        teacherId: String,
    ): Flow<List<ActivitySession>> = database.sessionDao().observeCompletedSessions(teacherId)
        .map { sessions ->
            sessions.map { it.toDomain() }
                .filter { it.classification().state != ClassificationState.CLASSIFIED }
        }

    override suspend fun startLiveSession(
        teacherId: String,
        teachingContextId: UUID,
        activity: ActivityReference,
        startedAt: Instant,
    ): ActivitySession = database.withTransaction {
        require(database.sessionDao().getActiveSession(teacherId) == null) {
            "An active session already exists"
        }
        val deviceState = getOrCreateDeviceState()
        val sessionId = uuidFactory()
        val segmentId = uuidFactory()
        val sessionStarted = ActivityEvent.SessionStarted(CaptureMode.LIVE, teachingContextId)
        val activityStarted = ActivityEvent.ActivityStarted(segmentId, activity.id)

        database.sessionDao().upsertSession(
            SessionEntity(
                id = sessionId.toString(),
                teacherId = teacherId,
                captureMode = CaptureMode.LIVE.name,
                state = SessionState.STARTED.name,
                startedAtEpochMillis = startedAt.toEpochMilli(),
                endedAtEpochMillis = null,
                version = null,
                teachingContextId = teachingContextId.toString(),
            )
        )
        database.sessionDao().upsertSegment(
            ActivitySegmentEntity(
                id = segmentId.toString(),
                sessionId = sessionId.toString(),
                activityDefinitionId = activity.id.toString(),
                activityName = activity.name,
                startedAtEpochMillis = startedAt.toEpochMilli(),
                endedAtEpochMillis = null,
            )
        )
        database.pendingEventDao().insert(
            pendingEvent(
                teacherId = teacherId,
                sessionId = sessionId,
                deviceState = deviceState,
                sequenceNumber = deviceState.nextSequenceNumber,
                occurredAt = startedAt,
                event = sessionStarted,
            )
        )
        database.pendingEventDao().insert(
            pendingEvent(
                teacherId = teacherId,
                sessionId = sessionId,
                deviceState = deviceState,
                sequenceNumber = deviceState.nextSequenceNumber + 1,
                occurredAt = startedAt,
                event = activityStarted,
            )
        )
        database.deviceStateDao().update(
            deviceState.copy(nextSequenceNumber = deviceState.nextSequenceNumber + 2)
        )

        ActivitySession(
            id = sessionId,
            captureMode = CaptureMode.LIVE,
            state = SessionState.STARTED,
            startedAt = startedAt,
            endedAt = null,
            segments = listOf(
                ActivitySegment(
                    id = segmentId,
                    sessionId = sessionId,
                    activity = activity,
                    startedAt = startedAt,
                    endedAt = null,
                )
            ),
            pauses = emptyList(),
            version = null,
            teachingContextId = teachingContextId,
        )
    }

    override suspend fun pauseSession(
        teacherId: String,
        sessionId: UUID,
        occurredAt: Instant,
    ): ActivitySession = database.withTransaction {
        val details = requireOwnedSession(teacherId, sessionId)
        require(details.session.state == SessionState.STARTED.name) {
            "Only a started session can be paused"
        }
        val activeSegment = requireNotNull(details.segments.singleOrNull { it.endedAtEpochMillis == null }) {
            "Started session must have one active segment"
        }
        require(occurredAt.toEpochMilli() > activeSegment.startedAtEpochMillis) {
            "Pause must occur after the active segment start"
        }

        database.sessionDao().upsertSegment(
            activeSegment.copy(endedAtEpochMillis = occurredAt.toEpochMilli())
        )
        database.sessionDao().upsertPause(
            SessionPauseEntity(
                sessionId = sessionId.toString(),
                startedAtEpochMillis = occurredAt.toEpochMilli(),
                endedAtEpochMillis = null,
            )
        )
        database.sessionDao().upsertSession(
            details.session.copy(state = SessionState.PAUSED.name)
        )
        appendEvent(teacherId, sessionId, occurredAt, ActivityEvent.SessionPaused)
        requireOwnedSession(teacherId, sessionId).toDomain()
    }

    override suspend fun resumeSession(
        teacherId: String,
        sessionId: UUID,
        activity: ActivityReference?,
        occurredAt: Instant,
    ): ActivitySession = database.withTransaction {
        val details = requireOwnedSession(teacherId, sessionId)
        require(details.session.state == SessionState.PAUSED.name) {
            "Only a paused session can be resumed"
        }
        val activePause = requireNotNull(details.pauses.singleOrNull { it.endedAtEpochMillis == null }) {
            "Paused session must have one active pause"
        }
        require(occurredAt.toEpochMilli() > activePause.startedAtEpochMillis) {
            "Resume must occur after the pause start"
        }
        val previousSegment = requireNotNull(
            details.segments.maxByOrNull { it.startedAtEpochMillis }
        ) { "A paused session must have a previous activity" }
        val selectedActivity = activity ?: ActivityReference(
            id = UUID.fromString(previousSegment.activityDefinitionId),
            name = previousSegment.activityName,
        )
        val segmentId = uuidFactory()

        database.sessionDao().upsertPause(
            activePause.copy(endedAtEpochMillis = occurredAt.toEpochMilli())
        )
        database.sessionDao().upsertSegment(
            ActivitySegmentEntity(
                id = segmentId.toString(),
                sessionId = sessionId.toString(),
                activityDefinitionId = selectedActivity.id.toString(),
                activityName = selectedActivity.name,
                startedAtEpochMillis = occurredAt.toEpochMilli(),
                endedAtEpochMillis = null,
            )
        )
        database.sessionDao().upsertSession(
            details.session.copy(state = SessionState.STARTED.name)
        )
        appendEvent(
            teacherId = teacherId,
            sessionId = sessionId,
            occurredAt = occurredAt,
            event = ActivityEvent.SessionResumed(
                segmentId = segmentId,
                activityDefinitionId = activity?.id,
            ),
        )
        requireOwnedSession(teacherId, sessionId).toDomain()
    }

    override suspend fun completeSession(
        teacherId: String,
        sessionId: UUID,
        occurredAt: Instant,
    ): ActivitySession = finishSession(
        teacherId = teacherId,
        sessionId = sessionId,
        occurredAt = occurredAt,
        targetState = SessionState.COMPLETED,
        event = ActivityEvent.SessionCompleted,
    )

    override suspend fun cancelSession(
        teacherId: String,
        sessionId: UUID,
        occurredAt: Instant,
        reason: String?,
    ): ActivitySession = finishSession(
        teacherId = teacherId,
        sessionId = sessionId,
        occurredAt = occurredAt,
        targetState = SessionState.CANCELLED,
        event = ActivityEvent.SessionCancelled(reason),
    )

    override suspend fun discardActiveSession(
        teacherId: String,
        sessionId: UUID,
        occurredAt: Instant,
    ): SessionDiscardResult = database.withTransaction {
        val details = requireOwnedSession(teacherId, sessionId)
        require(details.session.state in setOf(SessionState.STARTED.name, SessionState.PAUSED.name)) {
            "Only an active session can be discarded"
        }
        val wasSynchronized = details.session.version != null ||
            database.pendingEventDao().hasSyncedEvents(sessionId.toString())
        if (wasSynchronized) {
            cancelSession(
                teacherId = teacherId,
                sessionId = sessionId,
                occurredAt = occurredAt,
                reason = "Descartada durante recuperación",
            )
            SessionDiscardResult.CANCELLATION_PENDING
        } else {
            database.pendingEventDao().deleteBySession(sessionId.toString())
            check(database.sessionDao().deleteOwnedSession(sessionId.toString(), teacherId) == 1) {
                "Active session was not deleted"
            }
            SessionDiscardResult.DELETED_LOCAL
        }
    }

    private suspend fun finishSession(
        teacherId: String,
        sessionId: UUID,
        occurredAt: Instant,
        targetState: SessionState,
        event: ActivityEvent,
    ): ActivitySession = database.withTransaction {
        val details = requireOwnedSession(teacherId, sessionId)
        require(details.session.state in setOf(SessionState.STARTED.name, SessionState.PAUSED.name)) {
            "Only a started or paused session can be finished"
        }
        require(occurredAt.toEpochMilli() > details.session.startedAtEpochMillis) {
            "Finish must occur after the session start"
        }

        details.segments.singleOrNull { it.endedAtEpochMillis == null }?.let { segment ->
            require(occurredAt.toEpochMilli() > segment.startedAtEpochMillis) {
                "Finish must occur after the active segment start"
            }
            database.sessionDao().upsertSegment(
                segment.copy(endedAtEpochMillis = occurredAt.toEpochMilli())
            )
        }
        details.pauses.singleOrNull { it.endedAtEpochMillis == null }?.let { pause ->
            require(occurredAt.toEpochMilli() > pause.startedAtEpochMillis) {
                "Finish must occur after the active pause start"
            }
            database.sessionDao().upsertPause(
                pause.copy(endedAtEpochMillis = occurredAt.toEpochMilli())
            )
        }
        database.sessionDao().upsertSession(
            details.session.copy(
                state = targetState.name,
                endedAtEpochMillis = occurredAt.toEpochMilli(),
            )
        )
        appendEvent(teacherId, sessionId, occurredAt, event)
        requireOwnedSession(teacherId, sessionId).toDomain()
    }

    private suspend fun appendEvent(
        teacherId: String,
        sessionId: UUID,
        occurredAt: Instant,
        event: ActivityEvent,
    ) {
        val deviceState = getOrCreateDeviceState()
        database.pendingEventDao().insert(
            pendingEvent(
                teacherId = teacherId,
                sessionId = sessionId,
                deviceState = deviceState,
                sequenceNumber = deviceState.nextSequenceNumber,
                occurredAt = occurredAt,
                event = event,
            )
        )
        database.deviceStateDao().update(
            deviceState.copy(nextSequenceNumber = deviceState.nextSequenceNumber + 1)
        )
    }

    private suspend fun requireOwnedSession(
        teacherId: String,
        sessionId: UUID,
    ): SessionWithDetails {
        val details = requireNotNull(database.sessionDao().getSession(sessionId.toString())) {
            "Session not found"
        }
        require(details.session.teacherId == teacherId) { "Session belongs to another teacher" }
        return details
    }

    private fun SessionWithDetails.toDomain(): ActivitySession = ActivitySession(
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
                    id = UUID.fromString(segment.activityDefinitionId),
                    name = segment.activityName,
                ),
                startedAt = Instant.ofEpochMilli(segment.startedAtEpochMillis),
                endedAt = segment.endedAtEpochMillis?.let(Instant::ofEpochMilli),
            )
        },
        pauses = pauses.sortedBy { it.startedAtEpochMillis }.map { pause ->
            SessionPause(
                startedAt = Instant.ofEpochMilli(pause.startedAtEpochMillis),
                endedAt = pause.endedAtEpochMillis?.let(Instant::ofEpochMilli),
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
                UUID.fromString(periodId ?: return null),
                periodCode ?: return null,
                periodLabel ?: return null,
                LocalDate.parse(periodStartDate ?: return null),
                LocalDate.parse(periodEndDate ?: return null),
            ),
            course = Course(
                UUID.fromString(courseId ?: return null),
                courseCode ?: return null,
                courseName ?: return null,
            ),
            group = AcademicGroup(
                UUID.fromString(groupId ?: return null),
                groupCode ?: return null,
                groupName ?: return null,
            ),
        )
    }

    private suspend fun getOrCreateDeviceState(): DeviceStateEntity {
        database.deviceStateDao().get()?.let { return it }

        return DeviceStateEntity(
            deviceId = uuidFactory().toString(),
            nextSequenceNumber = FIRST_SEQUENCE_NUMBER,
        ).also { database.deviceStateDao().insert(it) }
    }

    private fun pendingEvent(
        teacherId: String,
        sessionId: UUID,
        deviceState: DeviceStateEntity,
        sequenceNumber: Long,
        occurredAt: Instant,
        event: ActivityEvent,
    ) = PendingEventEntity(
        id = uuidFactory().toString(),
        teacherId = teacherId,
        sessionId = sessionId.toString(),
        deviceId = deviceState.deviceId,
        sequenceNumber = sequenceNumber,
        occurredAtEpochMillis = occurredAt.toEpochMilli(),
        eventType = payloadCodec.eventType(event),
        payloadJson = payloadCodec.encode(event),
        batchId = null,
        syncState = EventSyncState.PENDING.name,
        attemptCount = 0,
        lastAttemptAtEpochMillis = null,
        lastError = null,
    )

    private companion object {
        const val FIRST_SEQUENCE_NUMBER = 1L
    }
}
