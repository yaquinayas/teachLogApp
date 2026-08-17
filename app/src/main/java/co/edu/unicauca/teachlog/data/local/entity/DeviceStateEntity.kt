package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "device_state")
data class DeviceStateEntity(
    @PrimaryKey val singletonId: Int = SINGLETON_ID,
    val deviceId: String,
    val nextSequenceNumber: Long,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
