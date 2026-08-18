package co.edu.unicauca.teachlog.data.local.model

import androidx.room.Embedded
import androidx.room.Relation
import co.edu.unicauca.teachlog.data.local.entity.DraftActivityPeriodEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionEditDraftEntity

data class SessionEditDraftWithPeriods(
    @Embedded val draft: SessionEditDraftEntity,
    @Relation(
        parentColumn = "sessionId",
        entityColumn = "sessionId",
    )
    val periods: List<DraftActivityPeriodEntity>,
)
