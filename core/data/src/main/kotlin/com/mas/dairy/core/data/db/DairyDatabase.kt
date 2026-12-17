package com.mas.dairy.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase

/**
 * Base local cifrada con SQLCipher. En la fase 0 solo tiene la bandeja de salida (outbox_local)
 * que usará la sincronización; las tablas de jornadas y recolecciones llegan en la fase 1.
 */
@Database(entities = [OutboxEntity::class], version = 1, exportSchema = true)
abstract class DairyDatabase : RoomDatabase() {
    abstract fun outboxDao(): OutboxDao

    companion object {
        const val NAME = "dairy.db"
    }
}

/** Cambio local pendiente de enviar al servidor. El id es un UUIDv7 generado en el celular. */
@Entity(tableName = "outbox_local")
data class OutboxEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "aggregate_type") val aggregateType: String,
    @ColumnInfo(name = "aggregate_id") val aggregateId: String,
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    @ColumnInfo(name = "created_at_epoch_ms") val createdAtEpochMs: Long,
    @ColumnInfo(name = "attempts") val attempts: Int = 0
)

@Dao
interface OutboxDao {
    @Insert
    suspend fun insert(entity: OutboxEntity)

    @Query("SELECT COUNT(*) FROM outbox_local")
    suspend fun pendingCount(): Int
}
