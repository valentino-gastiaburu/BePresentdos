package com.chiddinos.enfoca.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.chiddinos.enfoca.R
import com.chiddinos.enfoca.data.apps.InstalledApp
import com.chiddinos.enfoca.data.datastore.BlockSelection
import com.chiddinos.enfoca.data.progress.ProgressSummary
import com.chiddinos.enfoca.domain.ManualBlock
import com.chiddinos.enfoca.domain.formatClock
import com.chiddinos.enfoca.overlay.EMERGENCY_WAIT_SECONDS
import com.chiddinos.enfoca.ui.components.PillButton
import com.chiddinos.enfoca.ui.theme.EnfocaColors
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WeekStrip(days: List<WeekDay>) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        days.forEach { day ->
            val bg by animateColorAsState(
                when {
                    day.isToday -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surface
                },
                label = "day",
            )
            Column(
                Modifier
                    .background(bg, RoundedCornerShape(20.dp))
                    .padding(horizontal = 9.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val textColor = if (day.isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                Text(
                    day.date.format(DateTimeFormatter.ofPattern("EEEEE", Locale("es"))).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = textColor.copy(alpha = 0.7f),
                )
                Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, color = textColor)
                Box(
                    Modifier.size(18.dp).background(
                        if (day.fulfilled) EnfocaColors.Success else Color.Transparent,
                        CircleShape,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (day.fulfilled) {
                        Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.day_fulfilled), tint = Color.White, modifier = Modifier.size(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun NoticeCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium)
            if (actionLabel != null && onAction != null) {
                FilledTonalButton(onClick = onAction, shape = RoundedCornerShape(50)) { Text(actionLabel) }
            }
        }
    }
}

@Composable
fun BlockedTimeCard(blockedMs: Long, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(R.string.home_blocked_today),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                formatClock(blockedMs),
                style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private val DURATIONS = listOf(15, 30, 60, 120, 240)

private fun durationLabel(minutes: Int) = if (minutes < 60) "$minutes min" else "${minutes / 60} h"

@Composable
fun BlockComposer(
    selection: BlockSelection,
    appsCount: Int,
    installed: List<InstalledApp>,
    onPickApps: () -> Unit,
    onMinutes: (Int) -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = when {
        selection.allApps -> stringResource(R.string.block_all_apps_plus, appsCount)
        else -> {
            val names = installed.filter { it.packageName in selection.packages }.map { it.label }
            when (names.size) {
                0 -> stringResource(R.string.block_pick_apps)
                1, 2 -> names.joinToString(", ")
                else -> "${names.first()} +${names.size - 1}"
            }
        }
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.block_title), style = MaterialTheme.typography.titleLarge)
            FilledTonalButton(
                onClick = onPickApps,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
            ) { Text(summary, maxLines = 1) }
            Text(
                stringResource(R.string.block_duration),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DURATIONS.forEach { minutes ->
                    FilterChip(
                        selected = selection.minutes == minutes,
                        onClick = { onMinutes(minutes) },
                        label = { Text(durationLabel(minutes)) },
                        shape = RoundedCornerShape(50),
                    )
                }
            }
            PillButton(
                text = stringResource(R.string.block_now),
                onClick = onStart,
                enabled = selection.allApps || selection.packages.isNotEmpty(),
            )
        }
    }
}

@Composable
fun ActiveBlockCard(
    block: ManualBlock,
    now: Long,
    onEndByEmergency: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirming by remember { mutableStateOf(false) }
    val total = (block.endsAt - block.startedAt).coerceAtLeast(1)
    val remaining = (block.endsAt - now).coerceAtLeast(0)
    val progress by animateFloatAsState(1f - remaining.toFloat() / total, label = "blockProgress")

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.block_active_title), style = MaterialTheme.typography.titleLarge)
            Text(
                formatClock(remaining),
                style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
            )
            Text(stringResource(R.string.block_remaining), style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
            TextButton(onClick = { confirming = true }) { Text(stringResource(R.string.block_end_emergency)) }
        }
    }
    if (confirming) EmergencyEndDialog(onConfirm = { confirming = false; onEndByEmergency() }, onDismiss = { confirming = false })
}

@Composable
private fun EmergencyEndDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    var secondsLeft by remember { mutableIntStateOf(EMERGENCY_WAIT_SECONDS) }
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            kotlinx.coroutines.delay(1_000)
            secondsLeft--
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        title = { Text(stringResource(R.string.block_end_title)) },
        text = {
            Text(
                if (secondsLeft > 0) stringResource(R.string.emergency_waiting, secondsLeft)
                else stringResource(R.string.block_end_ready),
                textAlign = TextAlign.Start,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = secondsLeft == 0) { Text(stringResource(R.string.block_end_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.editor_cancel)) } },
    )
}

@Composable
fun StreakCard(progress: ProgressSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(stringResource(R.string.streak_days, progress.streak), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.streak_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(stringResource(R.string.level_n, progress.level), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            val fraction by animateFloatAsState(progress.xpIntoLevel / 100f, label = "xp")
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
            Text(
                stringResource(R.string.xp_progress, progress.xpIntoLevel, 100),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
