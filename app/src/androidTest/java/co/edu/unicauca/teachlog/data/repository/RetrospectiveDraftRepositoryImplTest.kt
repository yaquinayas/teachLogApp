package co.edu.unicauca.teachlog.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import co.edu.unicauca.teachlog.domain.model.RetrospectiveDraft
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RetrospectiveDraftRepositoryImplTest {
    private lateinit var database: TeachLogDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TeachLogDatabase::class.java,
        ).build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun draftSurvivesRepositoryRoundTripAndIsIsolatedByTeacher() = runBlocking {
        val repository = RetrospectiveDraftRepositoryImpl(database)
        val draft = retrospectiveDraft()

        repository.save("teacher-1", draft)

        assertEquals(draft, repository.get("teacher-1", draft.id))
        assertNull(repository.get("teacher-2", draft.id))
    }

    private fun retrospectiveDraft(): RetrospectiveDraft {
        val start = Instant.parse("2026-08-17T13:00:00Z")
        val end = Instant.parse("2026-08-17T15:00:00Z")
        return RetrospectiveDraft(
            id = UUID.randomUUID(),
            zoneId = "America/Bogota",
            startedAt = start,
            endedAt = end,
            periods = listOf(
                DraftActivityPeriod(
                    id = UUID.randomUUID(),
                    activity = ActivityReference(UUID.randomUUID(), "Planeación"),
                    startedAt = start,
                    endedAt = end,
                )
            ),
        )
    }
}
