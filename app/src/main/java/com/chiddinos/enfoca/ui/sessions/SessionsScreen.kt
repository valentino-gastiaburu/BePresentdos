package com.chiddinos.enfoca.ui.sessions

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chiddinos.enfoca.R
import com.chiddinos.enfoca.data.apps.InstalledApp
import com.chiddinos.enfoca.domain.BlockSession
import com.chiddinos.enfoca.domain.SessionSchedule
import com.chiddinos.enfoca.domain.SessionTemplate
import com.chiddinos.enfoca.ui.components.AppSelectorDialog
import com.chiddinos.enfoca.ui.components.GradientHeader
import com.chiddinos.enfoca.ui.components.PillButton
import com.chiddinos.enfoca.ui.theme.EnfocaColors
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun SessionsScreen(viewModel: SessionsViewModel = hiltViewModel()) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<BlockSession?>(null) }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                GradientHeader(
                    title = stringResource(R.string.title_sessions),
                    subtitle = stringResource(R.string.sessions_subtitle),
                )
            }
            item {
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.sessions_templates), style = MaterialTheme.typography.titleMedium)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SessionTemplate.entries.forEach { template ->
                            AssistChip(
                                onClick = { editing = fromTemplate(template) },
                                label = {
                                    Text("${template.nameEs} ${SessionSchedule.formatMinute(template.startMinute)}–${SessionSchedule.formatMinute(template.endMinute)}")
                                },
                                shape = RoundedCornerShape(50),
                            )
                        }
                    }
                }
            }
            if (rows.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.sessions_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            }
            items(rows, key = { it.session.id }) { row ->
                SessionCard(
                    row = row,
                    onClick = { editing = row.session },
                    onToggle = { viewModel.setEnabled(row.session, it) },
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
        PillButton(
            text = stringResource(R.string.sessions_new),
            onClick = { editing = BlockSession(name = "", daysMask = BlockSession.ALL_DAYS, startMinute = 9 * 60, endMinute = 17 * 60, allApps = true) },
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
    }

    editing?.let { session ->
        SessionEditor(
            initial = session,
            apps = apps,
            onSave = { viewModel.save(it); editing = null },
            onDelete = { viewModel.delete(session.id); editing = null },
            onDismiss = { editing = null },
        )
    }
}

private fun fromTemplate(t: SessionTemplate) = BlockSession(
    name = t.nameEs,
    daysMask = if (t == SessionTemplate.DEEP_WORK) {
        BlockSession.maskOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
    } else {
        BlockSession.ALL_DAYS
    },
    startMinute = t.startMinute,
    endMinute = t.endMinute,
    allApps = true,
)

@Composable
private fun SessionCard(row: SessionRow, onClick: () -> Unit, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val s = row.session
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(s.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${SessionSchedule.formatMinute(s.startMinute)} – ${SessionSchedule.formatMinute(s.endMinute)}" +
                        if (s.crossesMidnight) " (+1)" else "",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    daysSummary(s) + " · " + if (s.allApps) stringResource(R.string.sessions_all_apps) else stringResource(R.string.sessions_n_apps, s.packages.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (row.activeNow) {
                    Text(stringResource(R.string.sessions_active_now), color = EnfocaColors.Success, style = MaterialTheme.typography.labelLarge)
                }
            }
            Switch(checked = s.enabled, onCheckedChange = onToggle)
        }
    }
}

private fun daysSummary(s: BlockSession): String {
    if (s.daysMask == BlockSession.ALL_DAYS) return "Todos los días"
    return DayOfWeek.entries.filter { s.runsOn(it) }
        .joinToString(" ") { it.getDisplayName(TextStyle.SHORT, Locale("es")).replace(".", "") }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionEditor(
    initial: BlockSession,
    apps: List<InstalledApp>,
    onSave: (BlockSession) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var mask by remember { mutableStateOf(initial.daysMask) }
    var start by remember { mutableStateOf(initial.startMinute) }
    var end by remember { mutableStateOf(initial.endMinute) }
    var allApps by remember { mutableStateOf(initial.allApps) }
    var packages by remember { mutableStateOf(initial.packages) }
    var pickingApps by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf<Boolean?>(null) } // true = inicio, false = fin

    val valid = mask != 0 && start != end && (allApps || packages.isNotEmpty())

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(if (initial.id == 0L) R.string.sessions_new else R.string.sessions_edit),
                    style = MaterialTheme.typography.titleLarge,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.sessions_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                )
                Text(stringResource(R.string.sessions_days), style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        val bit = 1 shl (day.value - 1)
                        FilterChip(
                            selected = mask and bit != 0,
                            onClick = { mask = mask xor bit },
                            label = { Text(day.getDisplayName(TextStyle.NARROW, Locale("es")).uppercase()) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilledTonalButton(onClick = { pickingTime = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(50)) {
                        Text(stringResource(R.string.sessions_from, SessionSchedule.formatMinute(start)))
                    }
                    FilledTonalButton(onClick = { pickingTime = false }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(50)) {
                        Text(stringResource(R.string.sessions_to, SessionSchedule.formatMinute(end)))
                    }
                }
                if (start != end && end < start) {
                    Text(
                        stringResource(R.string.sessions_crosses_midnight),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(onClick = { pickingApps = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) {
                    Text(
                        if (allApps) stringResource(R.string.sessions_all_apps)
                        else stringResource(R.string.sessions_n_apps, packages.size),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (initial.id != 0L) {
                        TextButton(onClick = onDelete) {
                            Text(stringResource(R.string.sessions_delete), color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.editor_cancel)) }
                    TextButton(
                        enabled = valid,
                        onClick = {
                            onSave(
                                initial.copy(
                                    name = name.ifBlank { "Sesión" },
                                    daysMask = mask,
                                    startMinute = start,
                                    endMinute = end,
                                    allApps = allApps,
                                    packages = packages,
                                ),
                            )
                        },
                    ) { Text(stringResource(R.string.editor_save)) }
                }
            }
        }
    }

    pickingTime?.let { isStart ->
        val initialMinute = if (isStart) start else end
        val state = rememberTimePickerState(initialMinute / 60, initialMinute % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickingTime = null },
            shape = RoundedCornerShape(32.dp),
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    val minute = state.hour * 60 + state.minute
                    if (isStart) start = minute else end = minute
                    pickingTime = null
                }) { Text(stringResource(R.string.editor_save)) }
            },
            dismissButton = { TextButton(onClick = { pickingTime = null }) { Text(stringResource(R.string.editor_cancel)) } },
        )
    }
    if (pickingApps) {
        AppSelectorDialog(
            apps = apps,
            initialAllApps = allApps,
            initialPackages = packages,
            onConfirm = { all, pkgs -> allApps = all; packages = pkgs; pickingApps = false },
            onDismiss = { pickingApps = false },
        )
    }
}
