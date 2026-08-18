package co.edu.unicauca.teachlog.data.local.model

import androidx.room.Embedded
import androidx.room.Relation
import co.edu.unicauca.teachlog.data.local.entity.RetrospectiveDraftEntity
import co.edu.unicauca.teachlog.data.local.entity.RetrospectivePeriodEntity

data class RetrospectiveDraftWithPeriods(
    @Embedded val draft: RetrospectiveDraftEntity,
    @Relation(parentColumn = "id", entityColumn = "draftId")
    val periods: List<RetrospectivePeriodEntity>,
)
