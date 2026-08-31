package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActivitySessionDtoTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `detalle acepta periodo resumido con name y sin fechas`() {
        val detail = json.decodeFromString<ActivitySessionDetailDto>(
            """
            {
              "id": "10f11593-5c15-4c12-81fb-58bd14a937e7",
              "teacher_id": "11111111-1111-4111-8111-111111111111",
              "teaching_context_id": "22222222-2222-4222-8222-222222222222",
              "period": {
                "id": "33333333-3333-4333-8333-333333333333",
                "code": "2026A",
                "name": "Primer periodo 2026"
              },
              "state": "Completed",
              "capture_mode": "LIVE",
              "started_at": "2026-08-17T13:00:00Z",
              "ended_at": "2026-08-17T14:00:00Z",
              "version": 1
            }
            """.trimIndent()
        )

        assertEquals("Primer periodo 2026", detail.period?.displayName)
        assertNull(detail.period?.start_date)
        assertNull(detail.period?.end_date)
    }
}
