package co.edu.unicauca.teachlog.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.repository.ActivitySessionRepositoryImpl
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PendingEventPersistenceTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(TEST_DATABASE_NAME)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(TEST_DATABASE_NAME)
    }

    @Test
    fun pendingEventsSurviveDatabaseCloseAndReopen() = runBlocking {
        val firstDatabase = openDatabase()
        ActivitySessionRepositoryImpl(firstDatabase).startLiveSession(
            teacherId = "teacher-1",
            teachingContextId = UUID.fromString("11111111-1111-4111-8111-111111111111"),
            activity = ActivityReference(UUID.randomUUID(), "Planeación"),
            startedAt = Instant.parse("2026-08-17T13:00:00Z"),
        )
        firstDatabase.close()

        val reopenedDatabase = openDatabase()
        val events = reopenedDatabase.pendingEventDao().getPendingBatch("teacher-1", 50)

        assertEquals(2, events.size)
        assertEquals(listOf("SessionStarted", "ActivityStarted"), events.map { it.eventType })
        assertEquals(listOf("PENDING", "PENDING"), events.map { it.syncState })
        reopenedDatabase.close()
    }

    private fun openDatabase(): TeachLogDatabase = Room.databaseBuilder(
        context,
        TeachLogDatabase::class.java,
        TEST_DATABASE_NAME,
    ).build()

    private companion object {
        const val TEST_DATABASE_NAME = "pending-event-persistence-test.db"
    }
}
