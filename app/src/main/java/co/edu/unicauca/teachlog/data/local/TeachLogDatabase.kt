package co.edu.unicauca.teachlog.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import co.edu.unicauca.teachlog.data.local.dao.DeviceStateDao
import co.edu.unicauca.teachlog.data.local.dao.ActivityDefinitionDao
import co.edu.unicauca.teachlog.data.local.dao.PendingEventDao
import co.edu.unicauca.teachlog.data.local.dao.SessionDao
import co.edu.unicauca.teachlog.data.local.entity.ActivitySegmentEntity
import co.edu.unicauca.teachlog.data.local.entity.ActivityDefinitionEntity
import co.edu.unicauca.teachlog.data.local.entity.DeviceStateEntity
import co.edu.unicauca.teachlog.data.local.entity.PendingEventEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionPauseEntity

@Database(
    entities = [
        SessionEntity::class,
        ActivitySegmentEntity::class,
        SessionPauseEntity::class,
        PendingEventEntity::class,
        DeviceStateEntity::class,
        ActivityDefinitionEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class TeachLogDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun pendingEventDao(): PendingEventDao
    abstract fun deviceStateDao(): DeviceStateDao
    abstract fun activityDefinitionDao(): ActivityDefinitionDao
}
