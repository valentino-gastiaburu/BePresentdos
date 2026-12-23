package com.chiddinos.enfoca.ui.home

import android.os.PowerManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import com.chiddinos.enfoca.ui.components.AppSelectorDialog
import com.chiddinos.enfoca.ui.components.GradientHeader
import com.chiddinos.enfoca.ui.intentions.IntentionEditorDialog
import com.chiddinos.enfoca.ui.onboarding.PermissionsViewModel

@Composable
fun HomeScreen(
    onAddApp: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenStats: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
    permissionsViewModel: PermissionsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val blockUi by viewModel.blockUi.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val week by viewModel.weekDays.collectAsStateWithLifecycle()
    val installed by viewModel.installedApps.collectAsStateWithLifecycle()
    val yesterday by viewModel.yesterday.collectAsStateWithLifecycle()
    val permissions by permissionsViewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissionsViewModel.refresh()
        viewModel.refreshYesterday()
    }

    var editing by remember { mutableStateOf<IntentionRow?>(null) }
    var pickingApps by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GradientHeader(
                title = stringResource(R.string.title_home),
                subtitle = stringResource(R.string.home_subtitle),
            ) {
                WeekStrip(week)
            }
        }
        if (!permissions.requiredGranted) {
            item {
                NoticeCard(
                    title = stringResource(R.string.home_missing_title),
                    body = stringResource(R.string.home_missing_body),
                    isError = true,
                    modifier = Modifier.padding(horizontal = 20.dp).clickable(onClick = onOpenPermissions),
                )
            }
        }
        if (!permissions.batteryOptimizationIgnored) {
            item {
                NoticeCard(
                    title = stringResource(R.string.home_battery_title),
                    body = stringResource(R.string.home_battery_body),
                    actionLabel = stringResource(R.string.perm_allow),
                    onAction = { context.startFirstAvailable(PermissionIntents.battery(context)) },
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
        item {
            BlockedTimeCard(blockUi.blockedTodayMs, Modifier.padding(horizontal = 20.dp))
        }
        item {
            val active = blockUi.active
            if (active != null) {
                ActiveBlockCard(
                    block = active,
                    now = blockUi.now,
                    onEndByEmergency = { viewModel.endBlockByEmergency(active.id) },
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            } else {
                BlockComposer(
                    selection = blockUi.selection,
                    appsCount = installed.size,
                    installed = installed,
                    onPickApps = { pickingApps = true },
                    onMinutes = viewModel::setMinutes,
                    onStart = viewModel::startBlock,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
        progress?.let { p ->
            item {
                StreakCard(p, onOpenStats, Modifier.padding(horizontal = 20.dp))
            }
        }
        yesterday?.let { y ->
            item {
                NoticeCard(
                    title = stringResource(R.string.home_yesterday_title),
                    body = stringResource(R.string.home_yesterday_body, y.app.label, formatDuration(y.ms)),
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
        item {
            Text(
                stringResource(R.string.home_intentions_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
        if (rows.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.home_intentions_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }
        items(rows, key = { it.intention.packageName }) { row ->
            IntentionCard(row, Modifier.padding(horizontal = 20.dp)) { editing = row }
        }
        item {
            FilledTonalButton(
                onClick = onAddApp,
                modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                shape = RoundedCornerShape(50),
            ) { Text(stringResource(R.string.home_add_app)) }
        }
    }

    editing?.let { row ->
        IntentionEditorDialog(
            label = row.label,
            initial = row.intention,
            isExisting = true,
            onSave = { viewModel.saveIntention(it); editing = null },
            onRemove = { viewModel.removeIntention(row.intention.packageName); editing = null },
            onDismiss = { editing = null },
        )
    }
    if (pickingApps) {
        AppSelectorDialog(
            apps = installed,
            initialAllApps = blockUi.selection.allApps,
            initialPackages = blockUi.selection.packages,
            onConfirm = { all, pkgs -> viewModel.setSelection(all, pkgs); pickingApps = false },
            onDismiss = { pickingApps = false },
        )
    }
}

@Composable
private fun IntentionCard(row: IntentionRow, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(row.intention.packageName, size = 48.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(row.label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    stringResource(R.string.home_row_detail, row.intention.minutesPerOpen),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val atLimit = row.opensToday >= row.intention.maxOpensPerDay
            FilledTonalButton(onClick = onClick, shape = RoundedCornerShape(50)) {
                Text(
                    "${row.opensToday}/${row.intention.maxOpensPerDay}",
                    color = if (atLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}
