package co.edu.unicauca.teachlog.domain.model

import java.time.Instant
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionEditDraftTest {
    @Test
    fun fromSessionCreatesEditablePeriodsForUnclassifiedActiveTime() {
        val sessionId = UUID.randomUUID()
        val session = ActivitySession(
            id = sessionId,
            captureMode = CaptureMode.LIVE,
            state = SessionState.COMPLETED,
            startedAt = at("08:00:00"),
            endedAt = at("10:00:00"),
            segments = listOf(
                ActivitySegment(
                    id = UUID.randomUUID(),
                    sessionId = sessionId,
                    activity = ActivityReference(UUID.randomUUID(), "Planeación"),
                    startedAt = at("08:00:00"),
                    endedAt = at("09:00:00"),
                )
            ),
            pauses = emptyList(),
            version = 1,
        )

        val draft = SessionEditDraft.from(session)

        assertEquals(2, draft.periods.size)
        assertNull(draft.periods.last().activity)
        assertEquals(at("09:00:00"), draft.periods.last().startedAt)
        assertEquals(at("10:00:00"), draft.periods.last().endedAt)
    }
    private val sessionId = UUID.randomUUID()
    private val activity = ActivityReference(UUID.randomUUID(), "Planeación")

    @Test
    fun fullyClassifiedPeriodsAroundPauseAreValid() {
        val draft = draft(
            periods = listOf(
                period("13:00:00", "14:00:00"),
                period("14:15:00", "15:00:00"),
            ),
            pauses = listOf(pause("14:00:00", "14:15:00")),
        )

        assertTrue(draft.validateForSubmission().isEmpty())
    }

    @Test
    fun activeGapPreventsSubmission() {
        val errors = draft(
            periods = listOf(
                period("13:00:00", "13:45:00"),
                period("14:00:00", "15:00:00"),
            )
        ).validateForSubmission()

        assertEquals(setOf(DraftValidationError.UNCLASSIFIED_TIME), errors)
    }

    @Test
    fun nullActivityPreventsSubmissionEvenWhenTimeIsCovered() {
        val errors = draft(
            periods = listOf(period("13:00:00", "15:00:00", selectedActivity = null))
        ).validateForSubmission()

        assertEquals(setOf(DraftValidationError.UNCLASSIFIED_PERIOD), errors)
    }

    @Test
    fun overlappingPeriodsAreRejected() {
        val errors = draft(
            periods = listOf(
                period("13:00:00", "14:15:00"),
                period("14:00:00", "15:00:00"),
            )
        ).validateForSubmission()

        assertTrue(DraftValidationError.PERIOD_OVERLAP in errors)
    }

    @Test
    fun periodCannotCoverPause() {
        val errors = draft(
            periods = listOf(period("13:00:00", "15:00:00")),
            pauses = listOf(pause("14:00:00", "14:15:00")),
        ).validateForSubmission()

        assertTrue(DraftValidationError.PERIOD_OVERLAPS_PAUSE in errors)
    }

    @Test
    fun splitKeepsFirstIdAndCreatesContiguousSecondPeriod() {
        val originalId = UUID.randomUUID()
        val newId = UUID.randomUUID()
        val result = draft(
            periods = listOf(period("13:00:00", "15:00:00", id = originalId))
        ).splitPeriod(originalId, at("14:00:00"), newId)

        assertEquals(listOf(originalId, newId), result.periods.map { it.id })
        assertEquals(result.periods[0].endedAt, result.periods[1].startedAt)
        assertTrue(result.validateForSubmission().isEmpty())
    }

    @Test
    fun replacementDistributionPreservesOriginalBoundaries() {
        val originalId = UUID.randomUUID()
        val secondId = UUID.randomUUID()
        val original = period("13:00:00", "14:00:00", id = originalId)

        val result = draft(periods = listOf(original, period("14:00:00", "15:00:00")))
            .replacePeriodDistribution(
                originalId,
                listOf(
                    original.copy(endedAt = at("13:30:00")),
                    period("13:30:00", "14:00:00", id = secondId),
                ),
            )

        assertEquals(3, result.periods.size)
        assertEquals(listOf(originalId, secondId), result.periods.take(2).map { it.id })
        assertTrue(result.validateForSubmission().isEmpty())
    }

    @Test
    fun periodOutsideEditedSessionRangeIsRejected() {
        val errors = draft(
            periods = listOf(period("13:00:00", "15:00:00"))
        ).updateSessionRange(at("13:30:00"), at("15:00:00"))
            .validateForSubmission()

        assertTrue(DraftValidationError.PERIOD_OUTSIDE_SESSION in errors)
    }

    private fun draft(
        periods: List<DraftActivityPeriod>,
        pauses: List<SessionPause> = emptyList(),
    ) = SessionEditDraft(
        sessionId = sessionId,
        startedAt = at("13:00:00"),
        endedAt = at("15:00:00"),
        periods = periods,
        pauses = pauses,
    )

    private fun period(
        start: String,
        end: String,
        selectedActivity: ActivityReference? = activity,
        id: UUID = UUID.randomUUID(),
    ) = DraftActivityPeriod(id, selectedActivity, at(start), at(end))

    private fun pause(start: String, end: String) = SessionPause(at(start), at(end))

    private fun at(time: String): Instant = Instant.parse("2026-08-17T${time}Z")
}
