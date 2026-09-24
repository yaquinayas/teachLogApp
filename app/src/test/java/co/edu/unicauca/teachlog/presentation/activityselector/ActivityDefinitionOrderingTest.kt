package co.edu.unicauca.teachlog.presentation.activityselector

import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.model.ActivityTaxonomyReference
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Test

class ActivityDefinitionOrderingTest {
    @Test
    fun `orders numbered categories from one to five and unnumbered last`() {
        val activities = listOf(
            activity("Sin orden", "GENERAL", null),
            activity("Actividad cinco", "EVALUATION", 5),
            activity("Actividad dos", "DESIGN", 2),
            activity("Actividad uno", "ANALYSIS", 1),
            activity("Actividad cuatro", "IMPLEMENTATION", 4),
            activity("Actividad tres", "DEVELOPMENT", 3),
        )

        assertEquals(
            listOf(
                "Actividad uno",
                "Actividad dos",
                "Actividad tres",
                "Actividad cuatro",
                "Actividad cinco",
                "Sin orden",
            ),
            activities.groupedByCategory().flatMap { group -> group.activities }.map { it.name },
        )
    }

    @Test
    fun `groups activities of the same category and orders their names`() {
        val category = ActivityTaxonomyReference(
            UUID.randomUUID(),
            "DEVELOPMENT",
            "Desarrollo",
            3,
        )
        val activities = listOf(
            activity("Programar", category),
            activity("Construir", category),
        )

        val groups = activities.groupedByCategory()

        assertEquals(1, groups.size)
        assertEquals("Desarrollo", groups.single().categoryName)
        assertEquals(listOf("Construir", "Programar"), groups.single().activities.map { it.name })
    }

    private fun activity(name: String, categoryCode: String, sortOrder: Int?) = ActivityDefinition(
        id = UUID.randomUUID(),
        code = name,
        name = name,
        description = "Descripción de $name",
        isActive = true,
        category = ActivityTaxonomyReference(UUID.randomUUID(), categoryCode, name, sortOrder),
    )

    private fun activity(name: String, category: ActivityTaxonomyReference) = ActivityDefinition(
        id = UUID.randomUUID(),
        code = name,
        name = name,
        description = "Descripción de $name",
        isActive = true,
        category = category,
    )
}
