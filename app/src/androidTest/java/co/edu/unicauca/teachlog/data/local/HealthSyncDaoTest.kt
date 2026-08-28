package co.edu.unicauca.teachlog.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.local.entity.HealthOutboxEntity
import co.edu.unicauca.teachlog.data.local.entity.HealthSyncStateEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HealthSyncDaoTest {
    private lateinit var database: TeachLogDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TeachLogDatabase::class.java,
        ).build()
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun pendingTokenIsConfirmedOnlyAfterItsOutboxIsEmpty() = runBlocking {
        val dao = database.healthSyncDao()
        dao.enqueueWithPendingToken(state(), listOf(operation()))

        assertFalse(dao.confirmPendingTokenIfComplete(TEACHER_ID, DATA_TYPE, 100L))
        assertEquals(TOKEN, dao.getState(TEACHER_ID, DATA_TYPE)?.pendingChangesToken)

        dao.deleteConfirmed(listOf(OPERATION_ID))

        assertTrue(dao.confirmPendingTokenIfComplete(TEACHER_ID, DATA_TYPE, 200L))
        val confirmed = dao.getState(TEACHER_ID, DATA_TYPE)
        assertEquals(TOKEN, confirmed?.confirmedChangesToken)
        assertEquals(null, confirmed?.pendingChangesToken)
        assertEquals(true, confirmed?.initialSyncComplete)
        assertEquals(200L, confirmed?.lastSuccessfulSyncEpochMillis)
    }

    @Test
    fun confirmingOneTeacherDoesNotAdvanceAnotherTeachersToken() = runBlocking {
        val dao = database.healthSyncDao()
        dao.enqueueWithPendingToken(state(), emptyList())
        dao.enqueueWithPendingToken(
            state().copy(teacherId = OTHER_TEACHER_ID),
            listOf(operation().copy(id = "operation-2", teacherId = OTHER_TEACHER_ID)),
        )

        assertTrue(dao.confirmPendingTokenIfComplete(TEACHER_ID, DATA_TYPE, 300L))
        assertFalse(dao.confirmPendingTokenIfComplete(OTHER_TEACHER_ID, DATA_TYPE, 300L))
        assertEquals(TOKEN, dao.getState(TEACHER_ID, DATA_TYPE)?.confirmedChangesToken)
        assertEquals(TOKEN, dao.getState(OTHER_TEACHER_ID, DATA_TYPE)?.pendingChangesToken)
    }

    @Test
    fun expiringConfirmedTokenPreservesExistingOutbox() = runBlocking {
        val dao = database.healthSyncDao()
        dao.upsertState(
            state().copy(
                confirmedChangesToken = TOKEN,
                pendingChangesToken = null,
                initialSyncComplete = true,
            )
        )
        dao.upsertOperations(listOf(operation().copy(pendingChangesToken = "older-token")))

        dao.markChangesTokenExpired(TEACHER_ID, DATA_TYPE)

        val expired = dao.getState(TEACHER_ID, DATA_TYPE)
        assertEquals(null, expired?.confirmedChangesToken)
        assertEquals(null, expired?.pendingChangesToken)
        assertFalse(requireNotNull(expired).initialSyncComplete)
        assertEquals("CHANGES_TOKEN_EXPIRED", expired.lastError)
        assertEquals(listOf(OPERATION_ID), dao.getPending(TEACHER_ID, 10).map { it.id })
    }

    private fun state() = HealthSyncStateEntity(
        teacherId = TEACHER_ID,
        dataType = DATA_TYPE,
        confirmedChangesToken = null,
        pendingChangesToken = TOKEN,
        initialSyncComplete = false,
        lastSuccessfulSyncEpochMillis = null,
        lastError = null,
    )

    private fun operation() = HealthOutboxEntity(
        id = OPERATION_ID,
        teacherId = TEACHER_ID,
        dataType = DATA_TYPE,
        operation = "UPSERT",
        healthConnectRecordId = "record-1",
        payloadJson = "{}",
        pendingChangesToken = TOKEN,
        syncState = "PENDING",
        attemptCount = 0,
        createdAtEpochMillis = 1L,
        lastAttemptAtEpochMillis = null,
        lastError = null,
    )

    private companion object {
        const val TEACHER_ID = "teacher-1"
        const val OTHER_TEACHER_ID = "teacher-2"
        const val DATA_TYPE = "STEPS"
        const val TOKEN = "changes-token"
        const val OPERATION_ID = "operation-1"
    }
}
