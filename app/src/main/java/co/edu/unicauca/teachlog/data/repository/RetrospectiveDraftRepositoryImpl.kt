package co.edu.unicauca.teachlog.data.repository

import androidx.room.withTransaction
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.RetrospectiveDraftEntity
import co.edu.unicauca.teachlog.data.local.entity.RetrospectivePeriodEntity
import co.edu.unicauca.teachlog.data.local.entity.ActivitySegmentEntity
import co.edu.unicauca.teachlog.data.local.entity.DeviceStateEntity
import co.edu.unicauca.teachlog.data.local.entity.PendingEventEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionEntity
import co.edu.unicauca.teachlog.data.local.EventPayloadCodec
import co.edu.unicauca.teachlog.data.local.model.RetrospectiveDraftWithPeriods
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import co.edu.unicauca.teachlog.domain.model.RetrospectiveDraft
import co.edu.unicauca.teachlog.domain.model.ActivityEvent
import co.edu.unicauca.teachlog.domain.model.CaptureMode
import co.edu.unicauca.teachlog.domain.model.EventSyncState
import co.edu.unicauca.teachlog.domain.model.SessionState
import co.edu.unicauca.teachlog.domain.repository.ConflictingSession
import co.edu.unicauca.teachlog.domain.repository.PreparedRetrospectiveBatch
import co.edu.unicauca.teachlog.domain.repository.RetrospectiveDraftRepository
import co.edu.unicauca.teachlog.domain.repository.SessionTimeOverlapException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

class RetrospectiveDraftRepositoryImpl(
    private val database: TeachLogDatabase,
    private val clock: Clock = Clock.systemUTC(),
    private val payloadCodec: EventPayloadCodec = EventPayloadCodec(),
    private val uuidFactory: () -> UUID = UUID::randomUUID,
) : RetrospectiveDraftRepository {
    override suspend fun save(teacherId: String, draft: RetrospectiveDraft) {
        ZoneId.of(draft.zoneId)
        database.withTransaction {
            database.retrospectiveDraftDao().upsertDraft(
                RetrospectiveDraftEntity(
                    id = draft.id.toString(),
                    teacherId = teacherId,
                    zoneId = draft.zoneId,
                    startedAtEpochMillis = draft.startedAt.toEpochMilli(),
                    endedAtEpochMillis = draft.endedAt.toEpochMilli(),
                    status = STATUS_DRAFT,
                    batchId = null,
                    lastError = null,
                    updatedAtEpochMillis = clock.millis(),
                )
            )
            database.retrospectiveDraftDao().deletePeriods(draft.id.toString())
            database.retrospectiveDraftDao().upsertPeriods(
                draft.periods.map { period ->
                    RetrospectivePeriodEntity(
                        id = period.id.toString(),
                        draftId = draft.id.toString(),
                        activityDefinitionId = period.activity?.id?.toString(),
                        activityName = period.activity?.name,
                        startedAtEpochMillis = period.startedAt.toEpochMilli(),
                        endedAtEpochMillis = period.endedAt.toEpochMilli(),
                    )
                }
            )
        }
    }

    override suspend fun get(teacherId: String, draftId: UUID): RetrospectiveDraft? =
        database.retrospectiveDraftDao().getDraft(draftId.toString())
            ?.takeIf { it.draft.teacherId == teacherId }
            ?.toDomain()

    override suspend fun prepareSubmission(
        teacherId: String,
        draftId: UUID,
    ): PreparedRetrospectiveBatch = database.withTransaction {
        val stored = requireNotNull(database.retrospectiveDraftDao().getDraft(draftId.toString())) {
            "Retrospective draft not found"
        }
        require(stored.draft.teacherId == teacherId) { "Draft belongs to another teacher" }
        require(stored.draft.status != STATUS_PREPARED) { "Draft already has a prepared batch" }
        val draft = stored.toDomain()
        require(draft.canSubmit) { "Retrospective draft is not fully classified" }

        database.sessionDao().findOverlap(
            teacherId = teacherId,
            excludedSessionId = draft.id.toString(),
            startedAtEpochMillis = draft.startedAt.toEpochMilli(),
            endedAtEpochMillis = draft.endedAt.toEpochMilli(),
        )?.let { conflict ->
            throw SessionTimeOverlapException(
                ConflictingSession(
                    sessionId = UUID.fromString(conflict.id),
                    startedAt = Instant.ofEpochMilli(conflict.startedAtEpochMillis),
                    endedAt = conflict.endedAtEpochMillis?.let(Instant::ofEpochMilli),
                )
            )
        }

        val events = buildList {
            add(draft.startedAt to ActivityEvent.SessionStarted(CaptureMode.RETROSPECTIVE))
            draft.periods.sortedBy { it.startedAt }.forEach { period ->
                add(
                    period.startedAt to ActivityEvent.ActivityStarted(
                        segmentId = period.id,
                        activityDefinitionId = requireNotNull(period.activity).id,
                    )
                )
            }
            add(draft.endedAt to ActivityEvent.SessionCompleted)
        }
        require(events.size <= MAX_BATCH_SIZE) { "Retrospective session exceeds atomic batch size" }

        database.sessionDao().upsertSession(
            SessionEntity(
                id = draft.id.toString(),
                teacherId = teacherId,
                captureMode = CaptureMode.RETROSPECTIVE.name,
                state = SessionState.COMPLETED.name,
                startedAtEpochMillis = draft.startedAt.toEpochMilli(),
                endedAtEpochMillis = draft.endedAt.toEpochMilli(),
                version = null,
            )
        )
        database.sessionDao().deleteSegments(draft.id.toString())
        draft.periods.forEach { period ->
            database.sessionDao().upsertSegment(
                ActivitySegmentEntity(
                    id = period.id.toString(),
                    sessionId = draft.id.toString(),
                    activityDefinitionId = requireNotNull(period.activity).id.toString(),
                    activityName = period.activity.name,
                    startedAtEpochMillis = period.startedAt.toEpochMilli(),
                    endedAtEpochMillis = period.endedAt.toEpochMilli(),
                )
            )
        }

        val batchId = uuidFactory()
        val device = getOrCreateDeviceState()
        events.forEachIndexed { index, (occurredAt, event) ->
            database.pendingEventDao().insert(
                PendingEventEntity(
                    id = uuidFactory().toString(),
                    teacherId = teacherId,
                    sessionId = draft.id.toString(),
                    deviceId = device.deviceId,
                    sequenceNumber = device.nextSequenceNumber + index,
                    occurredAtEpochMillis = occurredAt.toEpochMilli(),
                    eventType = payloadCodec.eventType(event),
                    payloadJson = payloadCodec.encode(event),
                    batchId = batchId.toString(),
                    syncState = EventSyncState.PENDING.name,
                    attemptCount = 0,
                    lastAttemptAtEpochMillis = null,
                    lastError = null,
                )
            )
        }
        database.deviceStateDao().update(
            device.copy(nextSequenceNumber = device.nextSequenceNumber + events.size)
        )
        database.retrospectiveDraftDao().upsertDraft(
            stored.draft.copy(
                status = STATUS_PREPARED,
                batchId = batchId.toString(),
                lastError = null,
                updatedAtEpochMillis = clock.millis(),
            )
        )
        PreparedRetrospectiveBatch(batchId, events.size)
    }

    private suspend fun getOrCreateDeviceState(): DeviceStateEntity {
        database.deviceStateDao().get()?.let { return it }
        return DeviceStateEntity(
            deviceId = uuidFactory().toString(),
            nextSequenceNumber = FIRST_SEQUENCE_NUMBER,
        ).also { database.deviceStateDao().insert(it) }
    }

    private fun RetrospectiveDraftWithPeriods.toDomain() = RetrospectiveDraft(
        id = UUID.fromString(draft.id),
        zoneId = draft.zoneId,
        startedAt = Instant.ofEpochMilli(draft.startedAtEpochMillis),
        endedAt = Instant.ofEpochMilli(draft.endedAtEpochMillis),
        periods = periods.map { period ->
            DraftActivityPeriod(
                id = UUID.fromString(period.id),
                activity = period.activityDefinitionId?.let {
                    ActivityReference(UUID.fromString(it), period.activityName)
                },
                startedAt = Instant.ofEpochMilli(period.startedAtEpochMillis),
                endedAt = Instant.ofEpochMilli(period.endedAtEpochMillis),
            )
        }.sortedBy { it.startedAt },
    )

    private companion object {
        const val STATUS_DRAFT = "DRAFT"
        const val STATUS_PREPARED = "PREPARED"
        const val MAX_BATCH_SIZE = 50
        const val FIRST_SEQUENCE_NUMBER = 1L
    }
}
