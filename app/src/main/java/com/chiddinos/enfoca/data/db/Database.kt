package com.chiddinos.enfoca.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
        const val SOURCE_EMERGENCY = "EMERGENCY"
    }
}

/** Bloqueo manual ("Bloquear ahora"). [packages] son paquetes separados por coma. */
@Entity(tableName = "manual_block")
data class ManualBlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endsAt: Long,
    val endedAt: Long?,
    val allApps: Boolean,
    val packages: String,
)

/** Cada vez que se usa el modo de emergencia queda registrado aquí. */
@Entity(tableName = "emergency_log")
data class EmergencyLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val packageName: String?,
    val context: String,
)

/** Sesión programada recurrente. [daysMask]: bit0=lunes ... bit6=domingo. Minutos desde 00:00. */
@Entity(tableName = "block_session")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val daysMask: Int,
    val startMinute: Int,
    val endMinute: Int,
    val enabled: Boolean,
    val allApps: Boolean,
    val packages: String,
)

data class DayPackageCount(val dayKey: String, val packageName: String, val count: Int)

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

    @Query(
        "SELECT COUNT(*) FROM open_event WHERE packageName = :packageName AND dayKey = :dayKey " +
            "AND source = 'INTENTION'",
    )
    suspend fun countForDay(packageName: String, dayKey: String): Int

    @Query("SELECT MAX(allowedUntil) FROM open_event WHERE packageName = :packageName AND source = :source")
    suspend fun latestAllowanceUntil(packageName: String, source: String): Long?

    @Query(
        "SELECT packageName, COUNT(*) AS count FROM open_event " +
            "WHERE dayKey = :dayKey AND source = 'INTENTION' GROUP BY packageName",
    )
    fun observeCounts(dayKey: String): Flow<List<PackageCount>>

    @Query(
        "SELECT packageName, MAX(allowedUntil) AS allowedUntil FROM open_event " +
            "WHERE allowedUntil > :now GROUP BY packageName",
    )
    suspend fun activeAllowances(now: Long): List<PackageAllowance>

    @Query(
        "SELECT dayKey, packageName, COUNT(*) AS count FROM open_event " +
            "WHERE source = 'INTENTION' AND dayKey >= :sinceDayKey GROUP BY dayKey, packageName",
    )
    suspend fun countsSince(sinceDayKey: String): List<DayPackageCount>
}

@Dao
interface ManualBlockDao {
    @Insert
    suspend fun insert(block: ManualBlockEntity): Long

    @Query("SELECT * FROM manual_block ORDER BY startedAt DESC LIMIT 400")
    fun observeRecent(): Flow<List<ManualBlockEntity>>

    @Query("UPDATE manual_block SET endedAt = :endedAt WHERE id = :id")
    suspend fun end(id: Long, endedAt: Long)

    @Query("SELECT * FROM manual_block WHERE endsAt > :now AND endedAt IS NULL")
    suspend fun active(now: Long): List<ManualBlockEntity>
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM block_session ORDER BY startMinute")
    fun observeAll(): Flow<List<SessionEntity>>

    @Upsert
    suspend fun upsert(session: SessionEntity): Long

    @Query("DELETE FROM block_session WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM block_session")
    suspend fun count(): Int
}

@Dao
interface EmergencyLogDao {
    @Insert
    suspend fun insert(entry: EmergencyLogEntity)

    @Query("SELECT * FROM emergency_log WHERE timestamp >= :since ORDER BY timestamp DESC")
    fun observeSince(since: Long): Flow<List<EmergencyLogEntity>>
}

@Database(
    entities = [
        IntentionEntity::class,
        OpenEventEntity::class,
        ManualBlockEntity::class,
        EmergencyLogEntity::class,
        SessionEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class EnfocaDatabase : RoomDatabase() {
    abstract fun intentionDao(): IntentionDao
    abstract fun openEventDao(): OpenEventDao
    abstract fun manualBlockDao(): ManualBlockDao
    abstract fun emergencyLogDao(): EmergencyLogDao
    abstract fun sessionDao(): SessionDao
}

/** v1 -> v2: bloqueos manuales y registro de emergencias. Conserva intenciones y aperturas. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `manual_block` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`startedAt` INTEGER NOT NULL, `endsAt` INTEGER NOT NULL, `endedAt` INTEGER, " +
                "`allApps` INTEGER NOT NULL, `packages` TEXT NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `emergency_log` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`timestamp` INTEGER NOT NULL, `packageName` TEXT, `context` TEXT NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `block_session` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `daysMask` INTEGER NOT NULL, `startMinute` INTEGER NOT NULL, " +
                "`endMinute` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, `allApps` INTEGER NOT NULL, " +
                "`packages` TEXT NOT NULL)",
        )
    }
}
