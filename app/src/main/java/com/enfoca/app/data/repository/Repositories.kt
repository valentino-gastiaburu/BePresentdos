package com.enfoca.app.data.repository

import com.enfoca.app.core.time.TimeProvider
import com.enfoca.app.data.db.IntentionDao
import com.enfoca.app.data.db.IntentionEntity
import com.enfoca.app.data.db.OpenEventDao
import com.enfoca.app.data.db.OpenEventEntity
import com.enfoca.app.data.db.PackageAllowance
import com.enfoca.app.data.db.PackageCount
import com.enfoca.app.domain.Intention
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
    private val time: TimeProvider,
) {
    suspend fun countToday(packageName: String): Int = dao.countForDay(packageName, time.today())

    suspend fun latestAllowanceUntil(packageName: String): Long? = dao.latestAllowanceUntil(packageName)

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
