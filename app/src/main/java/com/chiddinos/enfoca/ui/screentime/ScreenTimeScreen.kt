package com.chiddinos.enfoca.ui.screentime

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiddinos.enfoca.R
import com.chiddinos.enfoca.core.permissions.PermissionIntents
import com.chiddinos.enfoca.core.permissions.startFirstAvailable
import com.chiddinos.enfoca.domain.formatDuration
import com.chiddinos.enfoca.ui.components.AppIcon
import com.chiddinos.enfoca.ui.components.GradientHeader
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Meta diaria de referencia para llenar el anillo. */
private const val DAILY_GOAL_MS = 4 * 60 * 60 * 1000L

@Composable
fun ScreenTimeScreen(viewModel: ScreenTimeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GradientHeader(title = stringResource(R.string.title_screen_time)) {
                RangeSelector(state, viewModel)
            }
        }
        when {
            !state.hasAccess -> item { NoAccessCard() }
            state.loading && state.apps.isEmpty() -> item {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            else -> {
                item { RingCard(state) }
                if (state.range == Range.WEEK && state.bars.isNotEmpty()) item { WeekBars(state) }
                if (state.apps.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.st_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                        )
                    }
                } else {
                    val max = state.apps.first().ms.coerceAtLeast(1)
                    items(state.apps, key = { it.app.packageName }) { usage ->
                        AppUsageRow(usage, max, Modifier.padding(horizontal = 20.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangeSelector(state: ScreenTimeState, viewModel: ScreenTimeViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Range.entries.forEachIndexed { index, range ->
                SegmentedButton(
                    selected = state.range == range,
                    onClick = { viewModel.setRange(range) },
                    shape = SegmentedButtonDefaults.itemShape(index, Range.entries.size),
                ) {
                    Text(stringResource(if (range == Range.DAY) R.string.st_day else R.string.st_week))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { viewModel.shiftDay(1) }, enabled = state.canGoBack) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
            }
            Text(dateLabel(state), style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = { viewModel.shiftDay(-1) }, enabled = state.canGoForward) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }
    }
}

@Composable
private fun dateLabel(state: ScreenTimeState): String {
    if (state.range == Range.WEEK) return stringResource(R.string.st_last_7_days)
    return when (state.dayOffset) {
        0 -> stringResource(R.string.st_today)
        1 -> stringResource(R.string.st_yesterday)
        else -> state.date.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale("es")))
            .replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun RingCard(state: ScreenTimeState) {
    val target = (state.totalMs.toFloat() / DAILY_GOAL_MS).coerceIn(0f, 1f)
    val progress by animateFloatAsState(target, tween(900), label = "ring")
    val track = MaterialTheme.colorScheme.surfaceVariant
    val color = MaterialTheme.colorScheme.primary

    Card(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(210.dp)) {
                val stroke = 22.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(color, -90f, 360f * progress, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formatDuration(state.totalMs), style = MaterialTheme.typography.headlineMedium)
                Text(
                    stringResource(if (state.range == Range.DAY) R.string.st_total else R.string.st_daily_average),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WeekBars(state: ScreenTimeState) {
    val max = state.bars.maxOf { it.ms }.coerceAtLeast(1)
    Card(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(20.dp).height(120.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            state.bars.forEachIndexed { index, bar ->
                val isToday = index == state.bars.lastIndex
                val fraction by animateFloatAsState(bar.ms.toFloat() / max, tween(700), label = "bar$index")
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Box(
                        Modifier
                            .size(width = 28.dp, height = (80 * fraction).coerceAtLeast(4f).dp)
                            .background(
                                if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                                RoundedCornerShape(10.dp),
                            ),
                    )
                    Text(
                        bar.date.format(DateTimeFormatter.ofPattern("EEEEE", Locale("es"))).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AppUsageRow(usage: AppUsage, maxMs: Long, modifier: Modifier = Modifier) {
    val fraction by animateFloatAsState(usage.ms.toFloat() / maxMs, tween(700), label = "appBar")
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(usage.app.packageName, size = 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(usage.app.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.weight(1f))
                    Text(formatDuration(usage.ms), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(50)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                            .height(8.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50)),
                    )
                }
            }
        }
    }
}

@Composable
private fun NoAccessCard() {
    val context = LocalContext.current
    Card(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.st_no_access_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.st_no_access_body), style = MaterialTheme.typography.bodyMedium)
            FilledTonalButton(
                onClick = { context.startFirstAvailable(PermissionIntents.usageStats(context)) },
                shape = RoundedCornerShape(50),
            ) { Text(stringResource(R.string.perm_activate)) }
        }
    }
}
