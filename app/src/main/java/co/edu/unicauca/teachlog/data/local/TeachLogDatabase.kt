package co.edu.unicauca.teachlog.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import co.edu.unicauca.teachlog.data.local.dao.DeviceStateDao
import co.edu.unicauca.teachlog.data.local.dao.ActivityDefinitionDao
import co.edu.unicauca.teachlog.data.local.dao.PendingEventDao
import co.edu.unicauca.teachlog.data.local.dao.SessionDao
import co.edu.unicauca.teachlog.data.local.dao.SessionEditDraftDao
import co.edu.unicauca.teachlog.data.local.dao.RetrospectiveDraftDao
import co.edu.unicauca.teachlog.data.local.dao.TeachingContextDao
import co.edu.unicauca.teachlog.data.local.dao.HealthSyncDao
import co.edu.unicauca.teachlog.data.local.entity.ActivitySegmentEntity
import co.edu.unicauca.teachlog.data.local.entity.ActivityDefinitionEntity
import co.edu.unicauca.teachlog.data.local.entity.DeviceStateEntity
import co.edu.unicauca.teachlog.data.local.entity.PendingEventEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionPauseEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionEditDraftEntity
import co.edu.unicauca.teachlog.data.local.entity.DraftActivityPeriodEntity
import co.edu.unicauca.teachlog.data.local.entity.RetrospectiveDraftEntity
import co.edu.unicauca.teachlog.data.local.entity.RetrospectivePeriodEntity
import co.edu.unicauca.teachlog.data.local.entity.TeachingContextEntity
import co.edu.unicauca.teachlog.data.local.entity.HealthOutboxEntity
import co.edu.unicauca.teachlog.data.local.entity.HealthSyncStateEntity

@Database(
    entities = [
        SessionEntity::class,
        ActivitySegmentEntity::class,
        SessionPauseEntity::class,
        PendingEventEntity::class,
        DeviceStateEntity::class,
        ActivityDefinitionEntity::class,
        SessionEditDraftEntity::class,
        DraftActivityPeriodEntity::class,
        RetrospectiveDraftEntity::class,
        RetrospectivePeriodEntity::class,
        TeachingContextEntity::class,
        HealthOutboxEntity::class,
        HealthSyncStateEntity::class,
    ],
    version = 10,
    exportSchema = true,
)
abstract class TeachLogDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun pendingEventDao(): PendingEventDao
    abstract fun deviceStateDao(): DeviceStateDao
    abstract fun activityDefinitionDao(): ActivityDefinitionDao
    abstract fun sessionEditDraftDao(): SessionEditDraftDao
    abstract fun retrospectiveDraftDao(): RetrospectiveDraftDao
    abstract fun teachingContextDao(): TeachingContextDao
    abstract fun healthSyncDao(): HealthSyncDao
}
