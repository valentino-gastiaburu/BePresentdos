package com.enfoca.app.data.progress

import com.enfoca.app.core.time.TimeProvider
import com.enfoca.app.data.datastore.SettingsRepository
import com.enfoca.app.data.repository.BlockRepository
import com.enfoca.app.data.repository.IntentionRepository
import com.enfoca.app.data.repository.OpenEventRepository
import com.enfoca.app.domain.BlockLookup
import com.enfoca.app.domain.BlockedTime
import com.enfoca.app.domain.DayFacts
import com.enfoca.app.domain.DayResult
import com.enfoca.app.domain.Progress
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

data class DayEval(
    val date: LocalDate,
    val facts: DayFacts,
    val result: DayResult,
    val opens: Int,
    val emergencies: Int,
)

data class ProgressSummary(
    val days: List<DayEval>,
    val streak: Int,
    val totalXp: Int,
) {
    val level: Int get() = Progress.level(totalXp)
    val xpIntoLevel: Int get() = Progress.xpIntoLevel(totalXp)
}

/** Calcula, a partir de los datos locales, qué días se cumplieron y cuánta experiencia hay. */
@Singleton
class ProgressRepository @Inject constructor(
    private val opens: OpenEventRepository,
    private val intentions: IntentionRepository,
    private val blocks: BlockRepository,
    private val settings: SettingsRepository,
    private val time: TimeProvider,
) {
    /** Evalúa hasta [lastDays] días terminando hoy, sin ir antes de que se empezara a contar. */
    suspend fun summary(lastDays: Int = 60): ProgressSummary {
        val zone = time.zone()
        val now = time.now()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        settings.ensureTrackingSince(today.toString())
        val since = settings.trackingSince.first()?.let(LocalDate::parse) ?: today
        val first = maxOf(since, today.minusDays((lastDays - 1).toLong()))

        val firstStart = first.atStartOfDay(zone).toInstant().toEpochMilli()
        val intentionList = intentions.observeAll().first().associateBy { it.packageName }
        val counts = opens.countsSince(first.toString()).groupBy { it.dayKey }
        val emergencies = blocks.observeEmergencies(firstStart).first()
        val manual = blocks.observeBlocks().first()
        val sessions = blocks.observeSessions().first()
        val windows = BlockLookup.windows(manual, sessions, firstStart, now, zone)

        val days = generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }.map { date ->
            val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val dayEnd = minOf(date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), now)
            val dayCounts = counts[date.toString()].orEmpty()
            val limitReached = dayCounts.any { c ->
                intentionList[c.packageName]?.let { c.count >= it.maxOpensPerDay } == true
            }
            val emergencyCount = emergencies.count { it.timestamp in dayStart until dayEnd }
            val facts = DayFacts(
                limitReached = limitReached,
                emergencyUsed = emergencyCount > 0,
                blockedMs = BlockedTime.unionMs(windows, dayStart, dayEnd),
            )
            DayEval(date, facts, Progress.evaluate(facts), dayCounts.sumOf { it.count }, emergencyCount)
        }.toList()

        return ProgressSummary(
            days = days,
            streak = Progress.streak(days.map { it.result }),
            totalXp = days.sumOf { it.result.xp },
        )
    }
}
