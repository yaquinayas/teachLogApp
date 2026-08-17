package co.edu.unicauca.teachlog.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.remote.api.ActivityDefinitionsApi
import co.edu.unicauca.teachlog.data.remote.dto.ActivityDefinitionDto
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivityDefinitionRepositoryImplTest {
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
    fun remotePageIsCachedAndUsedWhenNetworkFails() = runBlocking {
        val api = FakeActivityDefinitionsApi(listOf(DEFINITION))
        val repository = repository(api)

        val remote = repository.loadPage(TEACHER_ID)
        api.failure = IOException("offline")
        val cached = repository.loadPage(TEACHER_ID)
        val anotherTeacher = repository.loadPage("another-teacher")

        assertEquals(listOf("Planeación"), remote.map { it.name })
        assertEquals(remote, cached)
        assertEquals(emptyList<Any>(), anotherTeacher)
        assertEquals(20, api.lastLimit)
        assertEquals(0, api.lastOffset)
    }

    @Test
    fun recentUsageSurvivesCatalogRefresh() = runBlocking {
        val api = FakeActivityDefinitionsApi(listOf(DEFINITION))
        val repository = repository(api)
        repository.loadPage(TEACHER_ID)
        repository.markUsed(
            TEACHER_ID,
            DEFINITION.id,
            Instant.parse("2026-08-17T14:00:00Z"),
        )

        repository.loadPage(TEACHER_ID)
        val recent = repository.getRecent(TEACHER_ID)

        assertEquals(listOf(DEFINITION.id), recent.map { it.id.toString() })
    }

    @Test
    fun oneCharacterDoesNotTriggerRemoteSearch() = runBlocking {
        val api = FakeActivityDefinitionsApi(listOf(DEFINITION))

        repository(api).loadPage(TEACHER_ID, search = "p")

        assertNull(api.lastSearch)
    }

    private fun repository(api: FakeActivityDefinitionsApi) =
        ActivityDefinitionRepositoryImpl(
            database = database,
            api = api,
            clock = Clock.fixed(Instant.parse("2026-08-17T13:00:00Z"), ZoneOffset.UTC),
        )

    private class FakeActivityDefinitionsApi(
        var definitions: List<ActivityDefinitionDto>,
    ) : ActivityDefinitionsApi {
        var failure: Throwable? = null
        var lastSearch: String? = null
        var lastLimit: Int? = null
        var lastOffset: Int? = null

        override suspend fun getDefinitions(
            active: Boolean,
            search: String?,
            limit: Int,
            offset: Int,
        ): List<ActivityDefinitionDto> {
            failure?.let { throw it }
            lastSearch = search
            lastLimit = limit
            lastOffset = offset
            return definitions
        }

        override suspend fun getDefinition(id: String): ActivityDefinitionDto =
            definitions.single { it.id == id }
    }

    private companion object {
        const val TEACHER_ID = "teacher-1"
        val DEFINITION = ActivityDefinitionDto(
            id = "dddddddd-dddd-4ddd-8ddd-dddddddddddd",
            code = "COURSE_PLANNING",
            name = "Planeación",
            description = null,
            active = true,
            updated_at = "2026-08-17T12:00:00Z",
        )
    }
}
