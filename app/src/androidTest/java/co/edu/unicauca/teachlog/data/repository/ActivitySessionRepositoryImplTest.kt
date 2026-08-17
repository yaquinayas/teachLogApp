package co.edu.unicauca.teachlog.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivitySessionRepositoryImplTest {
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
    fun startLiveSessionPersistsSessionSegmentAndOrderedEvents() = runBlocking {
        val repository = ActivitySessionRepositoryImpl(database)
        val activity = ActivityReference(UUID.randomUUID(), "Planeación")
        val startedAt = Instant.parse("2026-08-17T13:00:00Z")

        val session = repository.startLiveSession("teacher-1", activity, startedAt)

        val stored = database.sessionDao().getSession(session.id.toString())
        val events = database.pendingEventDao().getPendingBatch("teacher-1", 50)
        val deviceState = database.deviceStateDao().get()

        assertNotNull(stored)
        assertEquals(1, stored?.segments?.size)
        assertEquals(activity.id.toString(), stored?.segments?.single()?.activityDefinitionId)
        assertEquals(listOf("SessionStarted", "ActivityStarted"), events.map { it.eventType })
        assertEquals(listOf(1L, 2L), events.map { it.sequenceNumber })
        assertEquals(3L, deviceState?.nextSequenceNumber)
    }
}
