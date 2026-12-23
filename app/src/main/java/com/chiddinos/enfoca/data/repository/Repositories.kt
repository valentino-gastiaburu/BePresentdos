package com.chiddinos.enfoca.data.repository

import com.chiddinos.enfoca.core.time.TimeProvider
import com.chiddinos.enfoca.data.db.EmergencyLogDao
import com.chiddinos.enfoca.data.db.EmergencyLogEntity
import com.chiddinos.enfoca.data.db.IntentionDao
import com.chiddinos.enfoca.data.db.IntentionEntity
import com.chiddinos.enfoca.data.db.OpenEventDao
import com.chiddinos.enfoca.data.db.OpenEventEntity
import com.chiddinos.enfoca.data.db.PackageAllowance
import com.chiddinos.enfoca.data.db.PackageCount
import com.chiddinos.enfoca.data.db.ManualBlockDao
import com.chiddinos.enfoca.data.db.ManualBlockEntity
import com.chiddinos.enfoca.data.db.SessionDao
import com.chiddinos.enfoca.data.db.SessionEntity
import com.chiddinos.enfoca.domain.BlockSession
import com.chiddinos.enfoca.domain.Intention
import com.chiddinos.enfoca.domain.ManualBlock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class IntentionRepository @Inject constructor(private val dao: IntentionDao) {

    fun observeAll(): Flow<List<Intention>> = dao.observeAll().map { list ->
        list.map { Intention(it.packageName, it.maxOpensPerDay, it.minutesPerOpen, it.enabled) }
    }

    suspend fun save(intention: Intention) = dao.upsert(
        IntentionEntity(
            packageName = intention.packageName,
            maxOpensPerDay = intention.maxOpensPerDay,
            minutesPerOpen = intention.minutesPerOpen,
            enabled = intention.enabled,
        ),
    )

    suspend fun remove(packageName: String) = dao.delete(packageName)
}

@Singleton
class OpenEventRepository @Inject constructor(
    private val dao: OpenEventDao,
    private val emergencyDao: EmergencyLogDao,
    private val time: TimeProvider,
) {
    suspend fun countToday(packageName: String): Int = dao.countForDay(packageName, time.today())

    suspend fun latestAllowanceUntil(packageName: String): Long? =
        dao.latestAllowanceUntil(packageName, OpenEventEntity.SOURCE_INTENTION)

    suspend fun latestEmergencyUntil(packageName: String): Long? =
        dao.latestAllowanceUntil(packageName, OpenEventEntity.SOURCE_EMERGENCY)

    /** Apertura por emergencia: no cuenta como apertura de intención, pero queda registrada. */
    suspend fun registerEmergency(packageName: String, minutes: Int, context: String): Long {
        val now = time.now()
        val until = now + minutes * 60_000L
        dao.insert(
            OpenEventEntity(
                packageName = packageName,
                startedAt = now,
                allowedUntil = until,
                dayKey = time.today(),
                source = OpenEventEntity.SOURCE_EMERGENCY,
            ),
        )
        emergencyDao.insert(EmergencyLogEntity(timestamp = now, packageName = packageName, context = context))
        return until
    }

    suspend fun countsSince(sinceDayKey: String) = dao.countsSince(sinceDayKey)

    /** Cuenta una apertura y devuelve hasta cuándo queda permitida la app. */
    suspend fun registerOpen(packageName: String, minutes: Int): Long {
        val now = time.now()
        val until = now + minutes * 60_000L
        dao.insert(
            OpenEventEntity(
                packageName = packageName,
                startedAt = now,
                allowedUntil = until,
                dayKey = time.today(),
            ),
        )
        return until
    }

    fun observeCounts(dayKey: String): Flow<List<PackageCount>> = dao.observeCounts(dayKey)

    suspend fun activeAllowances(): List<PackageAllowance> = dao.activeAllowances(time.now())
}

@Singleton
class BlockRepository @Inject constructor(
    private val manualDao: ManualBlockDao,
    private val sessionDao: SessionDao,
    private val emergencyDao: EmergencyLogDao,
    private val time: TimeProvider,
) {
    fun observeBlocks(): Flow<List<ManualBlock>> = manualDao.observeRecent().map { list ->
        list.map { it.toDomain() }
    }

    fun observeSessions(): Flow<List<BlockSession>> = sessionDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    fun observeEmergencies(since: Long): Flow<List<EmergencyLogEntity>> = emergencyDao.observeSince(since)

    suspend fun startBlock(allApps: Boolean, packages: Set<String>, minutes: Int): Long {
        val now = time.now()
        return manualDao.insert(
            ManualBlockEntity(
                startedAt = now,
                endsAt = now + minutes * 60_000L,
                endedAt = null,
                allApps = allApps,
                packages = packages.joinToString(","),
            ),
        )
    }

    /** Termina un bloqueo antes de tiempo (solo desde el flujo de emergencia). */
    suspend fun endBlock(id: Long) {
        manualDao.end(id, time.now())
    }

    suspend fun logEmergency(packageName: String?, context: String) {
        emergencyDao.insert(EmergencyLogEntity(timestamp = time.now(), packageName = packageName, context = context))
    }

    suspend fun saveSession(session: BlockSession): Long = sessionDao.upsert(session.toEntity())

    suspend fun deleteSession(id: Long) = sessionDao.delete(id)

    suspend fun sessionCount(): Int = sessionDao.count()

    suspend fun activeBlocks(): List<ManualBlock> = manualDao.active(time.now()).map { it.toDomain() }
}

private fun ManualBlockEntity.toDomain() = ManualBlock(
    id = id,
    startedAt = startedAt,
    endsAt = endsAt,
    endedAt = endedAt,
    allApps = allApps,
    packages = packages.split(',').filter { it.isNotBlank() }.toSet(),
)

private fun SessionEntity.toDomain() = BlockSession(
    id = id,
    name = name,
    daysMask = daysMask,
    startMinute = startMinute,
    endMinute = endMinute,
    enabled = enabled,
    allApps = allApps,
    packages = packages.split(',').filter { it.isNotBlank() }.toSet(),
)

private fun BlockSession.toEntity() = SessionEntity(
    id = id,
    name = name,
    daysMask = daysMask,
    startMinute = startMinute,
    endMinute = endMinute,
    enabled = enabled,
    allApps = allApps,
    packages = packages.joinToString(","),
)
