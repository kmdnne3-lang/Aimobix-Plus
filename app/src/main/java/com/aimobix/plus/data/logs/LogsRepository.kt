package com.aimobix.plus.data.logs

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "connection_logs")
data class ConnectionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    /** CONNECT | DISCONNECT | ERROR | SERVICE */
    val category: String,
    val success: Boolean,
    /** DNS_ONLY | WIREGUARD | - */
    val method: String,
    val serverName: String,
    val durationSec: Long,
    val rxBytes: Long,
    val txBytes: Long,
    val message: String
)

@Dao
interface ConnectionLogDao {

    @Insert
    suspend fun insert(entity: ConnectionLogEntity)

    @Query("SELECT * FROM connection_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ConnectionLogEntity>>

    @Query("SELECT * FROM connection_logs ORDER BY timestamp DESC")
    suspend fun snapshot(): List<ConnectionLogEntity>

    @Query("DELETE FROM connection_logs")
    suspend fun clear()
}

@Database(entities = [ConnectionLogEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): ConnectionLogDao
}

/** Fully local connection reports repository (Room). */
class LogsRepository(context: Context) {

    private val db: AppDatabase = Room.databaseBuilder(
        context.applicationContext,
        AppDatabase::class.java,
        "aimobix_logs.db"
    ).fallbackToDestructiveMigration().build()

    private val dao = db.dao()

    fun observeAll(): Flow<List<ConnectionLogEntity>> = dao.observeAll()

    suspend fun snapshot(): List<ConnectionLogEntity> = dao.snapshot()

    suspend fun add(
        category: String,
        success: Boolean,
        method: String,
        serverName: String = "-",
        durationSec: Long = 0,
        rxBytes: Long = 0,
        txBytes: Long = 0,
        message: String = ""
    ) {
        dao.insert(
            ConnectionLogEntity(
                timestamp = System.currentTimeMillis(),
                category = category,
                success = success,
                method = method,
                serverName = serverName,
                durationSec = durationSec,
                rxBytes = rxBytes,
                txBytes = txBytes,
                message = message
            )
        )
    }

    suspend fun clear() = dao.clear()

    companion object {
        const val CAT_CONNECT = "CONNECT"
        const val CAT_DISCONNECT = "DISCONNECT"
        const val CAT_ERROR = "ERROR"
        const val CAT_SERVICE = "SERVICE"
    }
}
