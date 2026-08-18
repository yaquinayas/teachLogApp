package co.edu.unicauca.teachlog.data.repository

import androidx.room.withTransaction
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.RetrospectiveDraftEntity
import co.edu.unicauca.teachlog.data.local.entity.RetrospectivePeriodEntity
import co.edu.unicauca.teachlog.data.local.model.RetrospectiveDraftWithPeriods
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import co.edu.unicauca.teachlog.domain.model.RetrospectiveDraft
import co.edu.unicauca.teachlog.domain.repository.RetrospectiveDraftRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

class RetrospectiveDraftRepositoryImpl(
    private val database: TeachLogDatabase,
    private val clock: Clock = Clock.systemUTC(),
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
    }
}
