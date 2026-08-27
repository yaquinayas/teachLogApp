package co.edu.unicauca.teachlog.presentation.suggestion

import co.edu.unicauca.teachlog.domain.model.ActivitySuggestion
import co.edu.unicauca.teachlog.domain.model.ActivityTaxonomyReference
import co.edu.unicauca.teachlog.domain.model.TeachingContext
import java.util.UUID

enum class SuggestionMode { FORM, LIST }

data class SuggestionState(
    val mode: SuggestionMode = SuggestionMode.FORM,
    val name: String = "",
    val description: String = "",
    val editingId: UUID? = null,
    val teachingContexts: List<TeachingContext> = emptyList(),
    val selectedTeachingContext: TeachingContext? = null,
    val categories: List<ActivityTaxonomyReference> = emptyList(),
    val selectedCategory: ActivityTaxonomyReference? = null,
    val isLoadingOptions: Boolean = true,
    val suggestions: List<ActivitySuggestion> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val hasMore: Boolean = false,
    val message: String? = null,
)
