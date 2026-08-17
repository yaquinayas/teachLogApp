package co.edu.unicauca.teachlog.data.local.model

import androidx.room.Embedded
import androidx.room.Relation
import co.edu.unicauca.teachlog.data.local.entity.ActivitySegmentEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionPauseEntity

data class SessionWithDetails(
    @Embedded val session: SessionEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionId")
    val segments: List<ActivitySegmentEntity>,
    @Relation(parentColumn = "id", entityColumn = "sessionId")
    val pauses: List<SessionPauseEntity>,
)
