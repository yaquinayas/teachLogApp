package co.edu.unicauca.teachlog.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.remote.api.TeachingContextsApi
import co.edu.unicauca.teachlog.data.remote.dto.AcademicGroupDto
import co.edu.unicauca.teachlog.data.remote.dto.AcademicPeriodDto
import co.edu.unicauca.teachlog.data.remote.dto.CourseDto
import co.edu.unicauca.teachlog.data.remote.dto.TeachingContextDto
import co.edu.unicauca.teachlog.data.remote.dto.TeachingContextsResponseDto
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TeachingContextRepositoryImplTest {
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
    fun remoteContextsAreCachedPerTeacherAndUsedOffline() = runBlocking {
        val api = FakeTeachingContextsApi(listOf(CONTEXT))
        val repository = TeachingContextRepositoryImpl(
            database = database,
            api = api,
            clock = Clock.fixed(Instant.parse("2026-08-23T12:00:00Z"), ZoneOffset.UTC),
        )

        val remote = repository.getSelectableContexts(TEACHER_ID)
        api.failure = IOException("offline")
        val cached = repository.getSelectableContexts(TEACHER_ID)
        val anotherTeacher = repository.getSelectableContexts("another-teacher")

        assertEquals(remote, cached)
        assertEquals("Programación I", remote.single().course.name)
        assertEquals("Grupo A", remote.single().group.name)
        assertEquals(emptyList<Any>(), anotherTeacher)
    }

    @Test
    fun cachedContextsAndTimestampCanBeReadWithoutCallingBackend() = runBlocking {
        val api = FakeTeachingContextsApi(listOf(CONTEXT))
        val repository = TeachingContextRepositoryImpl(
            database = database,
            api = api,
            clock = Clock.fixed(Instant.parse("2026-08-23T12:00:00Z"), ZoneOffset.UTC),
        )
        repository.getSelectableContexts(TEACHER_ID)
        val callsAfterRefresh = api.calls

        val cached = repository.getCachedSelectableContexts(TEACHER_ID)

        assertEquals(listOf("Programación I"), cached.map { it.course.name })
        assertEquals(callsAfterRefresh, api.calls)
        assertEquals(
            Instant.parse("2026-08-23T12:00:00Z").toEpochMilli(),
            repository.getCacheLastUpdatedAt(TEACHER_ID),
        )
    }

    private class FakeTeachingContextsApi(
        private val contexts: List<TeachingContextDto>,
    ) : TeachingContextsApi {
        var failure: Throwable? = null
        var calls: Int = 0

        override suspend fun getTeachingContexts(): TeachingContextsResponseDto {
            calls += 1
            failure?.let { throw it }
            return TeachingContextsResponseDto(contexts)
        }
    }

    private companion object {
        const val TEACHER_ID = "teacher-1"
        val CONTEXT = TeachingContextDto(
            id = "11111111-1111-4111-8111-111111111111",
            period = AcademicPeriodDto(
                id = "22222222-2222-4222-8222-222222222222",
                code = "2026A",
                label = "Primer periodo 2026",
                start_date = "2026-01-01",
                end_date = "2026-12-31",
            ),
            course = CourseDto(
                id = "33333333-3333-4333-8333-333333333333",
                code = "PROG_I",
                name = "Programación I",
            ),
            group = AcademicGroupDto(
                id = "44444444-4444-4444-8444-444444444444",
                code = "A",
                name = "Grupo A",
            ),
        )
    }
}
