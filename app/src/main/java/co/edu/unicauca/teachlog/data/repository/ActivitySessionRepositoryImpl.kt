package co.edu.unicauca.teachlog.data.repository

import androidx.room.withTransaction
import co.edu.unicauca.teachlog.data.local.EventPayloadCodec
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.ActivitySegmentEntity
import co.edu.unicauca.teachlog.data.local.entity.DeviceStateEntity
import co.edu.unicauca.teachlog.data.local.entity.PendingEventEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionEntity
import co.edu.unicauca.teachlog.domain.model.ActivityEvent
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.ActivitySegment
import co.edu.unicauca.teachlog.domain.model.ActivitySession
import co.edu.unicauca.teachlog.domain.model.CaptureMode
import co.edu.unicauca.teachlog.domain.model.EventSyncState
import co.edu.unicauca.teachlog.domain.model.SessionState
import co.edu.unicauca.teachlog.domain.repository.ActivitySessionRepository
import java.time.Instant
import java.util.UUID

class ActivitySessionRepositoryImpl(
    private val database: TeachLogDatabase,
    private val payloadCodec: EventPayloadCodec = EventPayloadCodec(),
    private val uuidFactory: () -> UUID = UUID::randomUUID,
) : ActivitySessionRepository {
    override suspend fun startLiveSession(
        teacherId: String,
        activity: ActivityReference,
        startedAt: Instant,
    ): ActivitySession = database.withTransaction {
        val deviceState = getOrCreateDeviceState()
        val sessionId = uuidFactory()
        val segmentId = uuidFactory()
        val sessionStarted = ActivityEvent.SessionStarted(CaptureMode.LIVE)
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
        syncState = EventSyncState.PENDING.name,
        attemptCount = 0,
        lastAttemptAtEpochMillis = null,
        lastError = null,
    )

    private companion object {
        const val FIRST_SEQUENCE_NUMBER = 1L
    }
}
