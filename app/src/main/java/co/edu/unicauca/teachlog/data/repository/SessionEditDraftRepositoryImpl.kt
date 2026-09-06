package co.edu.unicauca.teachlog.data.repository

import androidx.room.withTransaction
import co.edu.unicauca.teachlog.data.local.EventPayloadCodec
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.DeviceStateEntity
import co.edu.unicauca.teachlog.data.local.entity.DraftActivityPeriodEntity
import co.edu.unicauca.teachlog.data.local.entity.PendingEventEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionEditDraftEntity
import co.edu.unicauca.teachlog.data.local.model.SessionEditDraftWithPeriods
import co.edu.unicauca.teachlog.data.local.model.SessionWithDetails
import co.edu.unicauca.teachlog.data.remote.api.ActivitySessionsApi
import co.edu.unicauca.teachlog.domain.model.ActivityEvent
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import co.edu.unicauca.teachlog.domain.model.EventSyncState
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import co.edu.unicauca.teachlog.domain.model.SessionPause
import co.edu.unicauca.teachlog.domain.model.SessionState
import co.edu.unicauca.teachlog.domain.repository.InvalidSessionEditDraftException
import co.edu.unicauca.teachlog.domain.repository.PreparedEditBatch
import co.edu.unicauca.teachlog.domain.repository.SessionEditDraftRepository
import co.edu.unicauca.teachlog.domain.repository.ConflictingSession
import co.edu.unicauca.teachlog.domain.repository.SessionTimeOverlapException
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.util.UUID

class SessionEditDraftRepositoryImpl(
    private val database: TeachLogDatabase,
    private val clock: Clock = Clock.systemUTC(),
    private val payloadCodec: EventPayloadCodec = EventPayloadCodec(),
    private val uuidFactory: () -> UUID = UUID::randomUUID,
    private val activitySessionsApi: ActivitySessionsApi? = null,
) : SessionEditDraftRepository {
    override suspend fun saveDraft(teacherId: String, draft: SessionEditDraft) {
        database.withTransaction {
            requireCompletedOwnedSession(teacherId, draft.sessionId)
            database.sessionEditDraftDao().upsertDraft(
                SessionEditDraftEntity(
                    sessionId = draft.sessionId.toString(),
                    teacherId = teacherId,
                    startedAtEpochMillis = draft.startedAt.toEpochMilli(),
                    endedAtEpochMillis = draft.endedAt.toEpochMilli(),
                    status = STATUS_DRAFT,
                    batchId = null,
                    lastError = null,
                    updatedAtEpochMillis = clock.millis(),
                )
            )
            database.sessionEditDraftDao().deletePeriods(draft.sessionId.toString())
            database.sessionEditDraftDao().upsertPeriods(
                draft.periods.map { period -> period.toEntity(draft.sessionId) }
            )
        }
    }

    override suspend fun getDraft(teacherId: String, sessionId: UUID): SessionEditDraft? =
        database.withTransaction {
            val session = requireCompletedOwnedSession(teacherId, sessionId)
            database.sessionEditDraftDao().getDraft(sessionId.toString())
                ?.takeIf { it.draft.teacherId == teacherId }
                ?.toDomain(session)
        }

    override suspend fun discardDraft(teacherId: String, sessionId: UUID) = database.withTransaction {
        val stored = database.sessionEditDraftDao().getDraft(sessionId.toString())
            ?: return@withTransaction
        require(stored.draft.teacherId == teacherId) { "Draft belongs to another teacher" }
        require(stored.draft.status == STATUS_DRAFT) { "Prepared draft cannot be discarded" }
        database.sessionEditDraftDao().deleteDraft(sessionId.toString())
    }

    override suspend fun prepareSubmission(
        teacherId: String,
        sessionId: UUID,
    ): PreparedEditBatch? {
        val previewOriginal = requireCompletedOwnedSession(teacherId, sessionId)
        val previewStored = requireNotNull(
            database.sessionEditDraftDao().getDraft(sessionId.toString())
        ) { "Session edit draft not found" }
        require(previewStored.draft.teacherId == teacherId) { "Draft belongs to another teacher" }
        require(previewStored.draft.status != STATUS_PREPARED) { "Draft already has a prepared batch" }
        val preview = previewStored.toDomain(previewOriginal)
        val previewErrors = preview.validateForSubmission()
        if (previewErrors.isNotEmpty()) throw InvalidSessionEditDraftException(previewErrors)
        findOverlap(teacherId, preview)?.let { throw SessionTimeOverlapException(it) }

        return database.withTransaction {
        val original = requireCompletedOwnedSession(teacherId, sessionId)
        val storedDraft = requireNotNull(database.sessionEditDraftDao().getDraft(sessionId.toString())) {
            "Session edit draft not found"
        }
        require(storedDraft.draft.teacherId == teacherId) { "Draft belongs to another teacher" }
        require(storedDraft.draft.status != STATUS_PREPARED) { "Draft already has a prepared batch" }
        val draft = storedDraft.toDomain(original)
        val validationErrors = draft.validateForSubmission()
        if (validationErrors.isNotEmpty()) throw InvalidSessionEditDraftException(validationErrors)

        val events = buildEvents(original, draft)
        if (events.isEmpty()) {
            database.sessionEditDraftDao().deleteDraft(sessionId.toString())
            return@withTransaction null
        }
        require(events.size <= MAX_BATCH_SIZE) { "Session edit exceeds the maximum atomic batch size" }

        val batchId = uuidFactory()
        val deviceState = getOrCreateDeviceState()
        val occurredAt = clock.instant()
        events.forEachIndexed { index, event ->
            database.pendingEventDao().insert(
                PendingEventEntity(
                    id = uuidFactory().toString(),
                    teacherId = teacherId,
                    sessionId = sessionId.toString(),
                    deviceId = deviceState.deviceId,
                    sequenceNumber = deviceState.nextSequenceNumber + index,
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
            deviceState.copy(nextSequenceNumber = deviceState.nextSequenceNumber + events.size)
        )
        database.sessionEditDraftDao().upsertDraft(
            storedDraft.draft.copy(
                status = STATUS_PREPARED,
                batchId = batchId.toString(),
                lastError = null,
                updatedAtEpochMillis = clock.millis(),
            )
        )
        PreparedEditBatch(batchId, events.size)
        }
    }

    private suspend fun findOverlap(
        teacherId: String,
        draft: SessionEditDraft,
    ): ConflictingSession? {
        database.sessionDao().findOverlap(
            teacherId = teacherId,
            excludedSessionId = draft.sessionId.toString(),
            startedAtEpochMillis = draft.startedAt.toEpochMilli(),
            endedAtEpochMillis = draft.endedAt.toEpochMilli(),
        )?.let { conflict ->
            return ConflictingSession(
                sessionId = UUID.fromString(conflict.id),
                startedAt = Instant.ofEpochMilli(conflict.startedAtEpochMillis),
                endedAt = conflict.endedAtEpochMillis?.let(Instant::ofEpochMilli),
            )
        }

        val api = activitySessionsApi ?: return null
        var offset = 0
        while (true) {
            val page = try {
                api.getSessions(
                    startedFrom = draft.startedAt.toString(),
                    startedTo = draft.endedAt.toString(),
                    limit = REMOTE_PAGE_SIZE,
                    offset = offset,
                )
            } catch (_: IOException) {
                return null
            }
            page.firstOrNull { remote ->
                remote.id != draft.sessionId.toString() &&
                    !remote.state.equals(SessionState.CANCELLED.name, ignoreCase = true) &&
                    Instant.parse(remote.started_at) < draft.endedAt &&
                    (remote.ended_at == null || Instant.parse(remote.ended_at) > draft.startedAt)
            }?.let { remote ->
                return ConflictingSession(
                    sessionId = UUID.fromString(remote.id),
                    startedAt = Instant.parse(remote.started_at),
                    endedAt = remote.ended_at?.let(Instant::parse),
                )
            }
            if (page.size < REMOTE_PAGE_SIZE) return null
            offset += REMOTE_PAGE_SIZE
        }
    }

    private fun buildEvents(
        original: SessionWithDetails,
        draft: SessionEditDraft,
    ): List<ActivityEvent> {
        val originalById = original.segments.associateBy { it.id }
        val draftById = draft.periods.associateBy { it.id.toString() }
        val rangeChanged = original.session.startedAtEpochMillis != draft.startedAt.toEpochMilli() ||
            original.session.endedAtEpochMillis != draft.endedAt.toEpochMilli()
        val deletedBeforeRangeChange = original.segments.filter { segment ->
            segment.id !in draftById || rangeChanged &&
                (segment.startedAtEpochMillis < draft.startedAt.toEpochMilli() ||
                    requireNotNull(segment.endedAtEpochMillis) > draft.endedAt.toEpochMilli())
        }
        val deletedIds = deletedBeforeRangeChange.mapTo(hashSetOf()) { it.id }

        return buildList {
            deletedBeforeRangeChange.forEach { segment ->
                add(ActivityEvent.ActivityDeleted(UUID.fromString(segment.id)))
            }
            if (rangeChanged) {
                add(ActivityEvent.SessionEdited(draft.startedAt, draft.endedAt))
            }
            draft.periods.forEach { period ->
                val originalPeriod = originalById[period.id.toString()]
                val changed = originalPeriod == null ||
                    period.id.toString() in deletedIds ||
                    originalPeriod.activityDefinitionId != period.activity?.id.toString() ||
                    originalPeriod.startedAtEpochMillis != period.startedAt.toEpochMilli() ||
                    originalPeriod.endedAtEpochMillis != period.endedAt.toEpochMilli()
                if (changed) {
                    add(
                        ActivityEvent.ActivityEdited(
                            segmentId = period.id,
                            activityDefinitionId = requireNotNull(period.activity).id,
                            startedAt = period.startedAt,
                            endedAt = period.endedAt,
                        )
                    )
                }
            }
        }
    }

    private suspend fun requireCompletedOwnedSession(
        teacherId: String,
        sessionId: UUID,
    ): SessionWithDetails {
        val session = requireNotNull(database.sessionDao().getSession(sessionId.toString())) {
            "Session not found"
        }
        require(session.session.teacherId == teacherId) { "Session belongs to another teacher" }
        require(session.session.state == SessionState.COMPLETED.name) { "Only completed sessions can be edited" }
        return session
    }

    private suspend fun getOrCreateDeviceState(): DeviceStateEntity {
        database.deviceStateDao().get()?.let { return it }
        return DeviceStateEntity(
            deviceId = uuidFactory().toString(),
            nextSequenceNumber = FIRST_SEQUENCE_NUMBER,
        ).also { database.deviceStateDao().insert(it) }
    }

    private fun DraftActivityPeriod.toEntity(sessionId: UUID) = DraftActivityPeriodEntity(
        id = id.toString(),
        sessionId = sessionId.toString(),
        activityDefinitionId = activity?.id?.toString(),
        activityName = activity?.name,
        startedAtEpochMillis = startedAt.toEpochMilli(),
        endedAtEpochMillis = endedAt.toEpochMilli(),
    )

    private fun SessionEditDraftWithPeriods.toDomain(session: SessionWithDetails) = SessionEditDraft(
        sessionId = UUID.fromString(draft.sessionId),
        startedAt = Instant.ofEpochMilli(draft.startedAtEpochMillis),
        endedAt = Instant.ofEpochMilli(draft.endedAtEpochMillis),
        periods = periods.map { period ->
            DraftActivityPeriod(
                id = UUID.fromString(period.id),
                activity = period.activityDefinitionId?.let { activityId ->
                    ActivityReference(UUID.fromString(activityId), period.activityName)
                },
                startedAt = Instant.ofEpochMilli(period.startedAtEpochMillis),
                endedAt = Instant.ofEpochMilli(period.endedAtEpochMillis),
            )
        }.sortedBy { it.startedAt },
        pauses = session.pauses.map { pause ->
            SessionPause(
                startedAt = Instant.ofEpochMilli(pause.startedAtEpochMillis),
                endedAt = pause.endedAtEpochMillis?.let(Instant::ofEpochMilli),
            )
        },
    )

    private companion object {
        const val STATUS_DRAFT = "DRAFT"
        const val STATUS_PREPARED = "PREPARED"
        const val MAX_BATCH_SIZE = 50
        const val FIRST_SEQUENCE_NUMBER = 1L
        const val REMOTE_PAGE_SIZE = 100
    }
}
