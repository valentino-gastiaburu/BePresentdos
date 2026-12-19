package com.enfoca.app.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "intention")
data class IntentionEntity(
    @PrimaryKey val packageName: String,
    val maxOpensPerDay: Int,
    val minutesPerOpen: Int,
    val enabled: Boolean,
)

/** Una apertura permitida. El contador diario es COUNT(*) del dayKey de hoy. */
@Entity(
    tableName = "open_event",
    indices = [Index(value = ["packageName", "dayKey"])],
)
data class OpenEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val startedAt: Long,
    val allowedUntil: Long,
    val dayKey: String,
    val source: String = SOURCE_INTENTION,
) {
    companion object {
        const val SOURCE_INTENTION = "INTENTION"
    }
}

data class PackageCount(val packageName: String, val count: Int)
data class PackageAllowance(val packageName: String, val allowedUntil: Long)

@Dao
interface IntentionDao {
    @Query("SELECT * FROM intention ORDER BY packageName")
    fun observeAll(): Flow<List<IntentionEntity>>

    @Upsert
    suspend fun upsert(entity: IntentionEntity)

    @Query("DELETE FROM intention WHERE packageName = :packageName")
    suspend fun delete(packageName: String)
}

@Dao
interface OpenEventDao {
    @Insert
    suspend fun insert(event: OpenEventEntity)

    @Query("SELECT COUNT(*) FROM open_event WHERE packageName = :packageName AND dayKey = :dayKey")
    suspend fun countForDay(packageName: String, dayKey: String): Int

    @Query("SELECT MAX(allowedUntil) FROM open_event WHERE packageName = :packageName")
    suspend fun latestAllowanceUntil(packageName: String): Long?

    @Query("SELECT packageName, COUNT(*) AS count FROM open_event WHERE dayKey = :dayKey GROUP BY packageName")
    fun observeCounts(dayKey: String): Flow<List<PackageCount>>

    @Query(
        "SELECT packageName, MAX(allowedUntil) AS allowedUntil FROM open_event " +
            "WHERE allowedUntil > :now GROUP BY packageName",
    )
    suspend fun activeAllowances(now: Long): List<PackageAllowance>
}

@Database(entities = [IntentionEntity::class, OpenEventEntity::class], version = 1, exportSchema = false)
abstract class EnfocaDatabase : RoomDatabase() {
    abstract fun intentionDao(): IntentionDao
    abstract fun openEventDao(): OpenEventDao
}
