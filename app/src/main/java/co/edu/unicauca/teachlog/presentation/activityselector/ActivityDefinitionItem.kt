package co.edu.unicauca.teachlog.presentation.activityselector

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.edu.unicauca.teachlog.domain.model.ActivityDefinition

@Composable
internal fun ActivityDefinitionItem(
    activity: ActivityDefinition,
    selected: Boolean?,
    onSelect: (ActivityDefinition) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect(activity) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected != null) {
            RadioButton(selected = selected, onClick = { onSelect(activity) })
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = if (selected == null) 0.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(activity.name, style = MaterialTheme.typography.titleSmall)
            activity.description?.takeIf { it.isNotBlank() }?.let { description ->
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun ActivityCategorySection(
    group: ActivityCategoryGroup,
    selectedActivityId: java.util.UUID?,
    showSelection: Boolean,
    onSelect: (ActivityDefinition) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = group.categoryName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider(modifier = Modifier.weight(1f))
        }
        group.activities.forEach { activity ->
            ActivityDefinitionItem(
                activity = activity,
                selected = if (showSelection) selectedActivityId == activity.id else null,
                onSelect = onSelect,
            )
        }
    }
}

internal data class ActivityCategoryGroup(
    val categoryId: java.util.UUID?,
    val categoryName: String,
    val sortOrder: Int,
    val activities: List<ActivityDefinition>,
)

internal fun List<ActivityDefinition>.groupedByCategory(): List<ActivityCategoryGroup> =
    groupBy { it.category?.id }
        .map { (categoryId, activities) ->
            val category = activities.firstNotNullOfOrNull { it.category }
            ActivityCategoryGroup(
                categoryId = categoryId,
                categoryName = category?.name ?: "Categoría no disponible",
                sortOrder = category?.sortOrder ?: Int.MAX_VALUE,
                activities = activities.sortedWith(
                    compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                ),
            )
        }
        .sortedWith(
            compareBy<ActivityCategoryGroup> { it.sortOrder }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.categoryName }
        )
