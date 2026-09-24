package co.edu.unicauca.teachlog.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.remote.api.ActivityDefinitionsApi
import co.edu.unicauca.teachlog.data.remote.dto.ActivityDefinitionDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivityTaxonomyDto
import co.edu.unicauca.teachlog.data.remote.dto.ContextualActivityDefinitionsPageDto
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
    fun cachedPageCanBeReadWithoutCallingBackend() = runBlocking {
        val api = FakeActivityDefinitionsApi(listOf(DEFINITION))
        val repository = repository(api)
        repository.loadPage(TEACHER_ID, teachingContextId = CONTEXT_ID)
        api.lastTeachingContextId = null

        val cached = repository.getCachedPage(
            TEACHER_ID,
            teachingContextId = CONTEXT_ID,
        )

        assertEquals(listOf("Planeación"), cached.map { it.name })
        assertEquals(3, cached.single().category?.sortOrder)
        assertNull(api.lastTeachingContextId)
        assertEquals(
            Instant.parse("2026-08-17T13:00:00Z").toEpochMilli(),
            repository.getCacheLastUpdatedAt(TEACHER_ID, CONTEXT_ID),
        )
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

    @Test
    fun contextualPageUsesContextEndpointAndIsolatedCache() = runBlocking {
        val api = FakeActivityDefinitionsApi(listOf(DEFINITION))
        val repository = repository(api)

        val remote = repository.loadPage(TEACHER_ID, teachingContextId = CONTEXT_ID)
        api.failure = IOException("offline")
        val cached = repository.loadPage(TEACHER_ID, teachingContextId = CONTEXT_ID)
        val otherContext = repository.loadPage(TEACHER_ID, teachingContextId = OTHER_CONTEXT_ID)

        assertEquals(remote, cached)
        assertEquals(emptyList<Any>(), otherContext)
        assertEquals(CONTEXT_ID, api.lastTeachingContextId)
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
        var lastTeachingContextId: String? = null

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

        override suspend fun getContextualDefinitions(
            teachingContextId: String,
            categoryId: String?,
            search: String?,
            limit: Int,
            offset: Int,
        ): ContextualActivityDefinitionsPageDto {
            failure?.let { throw it }
            lastTeachingContextId = teachingContextId
            lastSearch = search
            lastLimit = limit
            lastOffset = offset
            return ContextualActivityDefinitionsPageDto(definitions, limit, offset)
        }
    }

    private companion object {
        const val TEACHER_ID = "teacher-1"
        const val CONTEXT_ID = "11111111-1111-4111-8111-111111111111"
        const val OTHER_CONTEXT_ID = "22222222-2222-4222-8222-222222222222"
        val DEFINITION = ActivityDefinitionDto(
            id = "dddddddd-dddd-4ddd-8ddd-dddddddddddd",
            code = "COURSE_PLANNING",
            name = "Planeación",
            description = null,
            active = true,
            updated_at = "2026-08-17T12:00:00Z",
            category = ActivityTaxonomyDto(
                id = "cccccccc-cccc-4ccc-8ccc-cccccccccccc",
                code = "DEVELOPMENT",
                name = "Desarrollo",
                sort_order = 3,
            ),
        )
    }
}
