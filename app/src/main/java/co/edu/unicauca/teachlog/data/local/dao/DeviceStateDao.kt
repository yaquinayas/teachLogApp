package co.edu.unicauca.teachlog.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import co.edu.unicauca.teachlog.data.local.entity.DeviceStateEntity

@Dao
interface DeviceStateDao {
    @Query("SELECT * FROM device_state WHERE singletonId = 1")
    suspend fun get(): DeviceStateEntity?

    @Insert
    suspend fun insert(state: DeviceStateEntity)

    @Update
    suspend fun update(state: DeviceStateEntity)
}
