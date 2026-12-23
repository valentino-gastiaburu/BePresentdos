package com.chiddinos.enfoca.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.chiddinos.enfoca.core.permissions.PermissionState
import com.chiddinos.enfoca.core.permissions.startFirstAvailable
import com.chiddinos.enfoca.data.datastore.ConsentKind
import com.chiddinos.enfoca.ui.components.GradientHeader
import com.chiddinos.enfoca.ui.components.PillButton
import com.chiddinos.enfoca.ui.theme.EnfocaColors

private data class PermissionItem(
    val titleRes: Int,
    val descRes: Int,
    val granted: Boolean,
    val required: Boolean,
    val actionRes: Int,
    val onAction: () -> Unit,
)

/**
 * Checklist de permisos. Sirve como onboarding (con botón Continuar)
 * y como pantalla de revisión desde Ajustes (con botón Volver).
 */
@Composable
fun PermissionsScreen(
    continueLabel: String,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PermissionsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()

    val consents by viewModel.consents.collectAsStateWithLifecycle()
    var pendingConsent by rememberSaveable { mutableStateOf<ConsentKind?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    // Aviso destacado a pantalla completa: se muestra antes de abrir la configuración del sistema.
    pendingConsent?.let { kind ->
        DisclosureScreen(
            kind = kind,
            onAccept = {
                viewModel.accept(kind)
                pendingConsent = null
                val intents = when (kind) {
                    ConsentKind.ACCESSIBILITY -> PermissionIntents.accessibility(context)
                    ConsentKind.USAGE -> PermissionIntents.usageStats(context)
                    ConsentKind.OVERLAY -> PermissionIntents.overlay(context)
                }
                context.startFirstAvailable(intents)
            },
            onDecline = { pendingConsent = null },
            modifier = modifier,
        )
        return
    }

    // Abre el aviso si aún no se aceptó; si ya se aceptó, va directo a la configuración.
    fun withConsent(kind: ConsentKind, open: () -> Unit): () -> Unit = {
        val c = consents
        if (c == null) Unit else if (c.has(kind)) open() else pendingConsent = kind
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refresh()
        if (!granted) context.startFirstAvailable(PermissionIntents.notifications(context))
    }

    val items = listOf(
        PermissionItem(
            R.string.perm_accessibility_title, R.string.perm_accessibility_desc,
            state.accessibility, true, R.string.perm_activate,
        ) { withConsent(ConsentKind.ACCESSIBILITY) { context.startFirstAvailable(PermissionIntents.accessibility(context)) }() },
        PermissionItem(
            R.string.perm_usage_title, R.string.perm_usage_desc,
            state.usageStats, true, R.string.perm_activate,
        ) { withConsent(ConsentKind.USAGE) { context.startFirstAvailable(PermissionIntents.usageStats(context)) }() },
        PermissionItem(
            R.string.perm_overlay_title, R.string.perm_overlay_desc,
            state.overlay, true, R.string.perm_activate,
        ) { withConsent(ConsentKind.OVERLAY) { context.startFirstAvailable(PermissionIntents.overlay(context)) }() },
        PermissionItem(
            R.string.perm_battery_title, R.string.perm_battery_desc,
            state.batteryOptimizationIgnored, false, R.string.perm_allow,
        ) { context.startFirstAvailable(PermissionIntents.battery(context)) },
        PermissionItem(
            R.string.perm_notifications_title, R.string.perm_notifications_desc,
            state.notifications, false, R.string.perm_allow,
        ) {
            if (Build.VERSION.SDK_INT >= 33) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                context.startFirstAvailable(PermissionIntents.notifications(context))
            }
        },
    )

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                GradientHeader(
                    title = stringResource(R.string.perm_screen_title),
                    subtitle = stringResource(R.string.perm_screen_subtitle),
                ) {
                    ProgressSummary(state)
                }
            }
            items(items) { item ->
                PermissionCard(item, Modifier.padding(horizontal = 20.dp))
            }
            item {
                if (!state.accessibility) {
                    RestrictedSettingsGuide(
                        onOpenAppInfo = { context.startFirstAvailable(PermissionIntents.appInfo(context)) },
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.perm_boot_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp),
                )
            }
        }

        // Botón fijo abajo, con degradado para no cortar el contenido bruscamente.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!state.requiredGranted) {
                Text(
                    stringResource(R.string.perm_continue_blocked),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
            PillButton(
                text = continueLabel,
                onClick = onContinue,
                enabled = state.requiredGranted,
            )
        }
    }
}

@Composable
private fun ProgressSummary(state: PermissionState) {
    val progress by animateFloatAsState(
        targetValue = state.grantedCount / state.total.toFloat(),
        label = "permProgress",
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        Text(
            stringResource(R.string.perm_progress, state.grantedCount, state.total),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            trackColor = MaterialTheme.colorScheme.surface,
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}

@Composable
private fun PermissionCard(item: PermissionItem, modifier: Modifier = Modifier) {
    val badgeColor by animateColorAsState(
        targetValue = if (item.granted) EnfocaColors.Success else MaterialTheme.colorScheme.surfaceVariant,
        label = "badge",
    )
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(badgeColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (item.granted) {
                    Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.perm_granted), tint = androidx.compose.ui.graphics.Color.White)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(item.titleRes), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(if (item.required) R.string.perm_required else R.string.perm_recommended),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item.required) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(item.descRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.granted) {
                    Text(
                        stringResource(R.string.perm_granted),
                        style = MaterialTheme.typography.labelLarge,
                        color = EnfocaColors.Success,
                    )
                } else {
                    FilledTonalButton(
                        onClick = item.onAction,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(stringResource(item.actionRes))
                    }
                }
            }
        }
    }
}

@Composable
private fun RestrictedSettingsGuide(onOpenAppInfo: () -> Unit, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.restricted_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val color = MaterialTheme.colorScheme.onPrimaryContainer
                    Text(stringResource(R.string.restricted_intro), style = MaterialTheme.typography.bodyMedium, color = color)
                    Text(stringResource(R.string.restricted_step1), style = MaterialTheme.typography.bodyMedium, color = color)
                    Text(stringResource(R.string.restricted_step2), style = MaterialTheme.typography.bodyMedium, color = color)
                    Text(stringResource(R.string.restricted_step3), style = MaterialTheme.typography.bodyMedium, color = color)
                    Text(stringResource(R.string.restricted_step4), style = MaterialTheme.typography.bodyMedium, color = color)
                    Text(stringResource(R.string.restricted_note), style = MaterialTheme.typography.bodyMedium, color = color)
                    FilledTonalButton(onClick = onOpenAppInfo, shape = RoundedCornerShape(50)) {
                        Text(stringResource(R.string.restricted_open_app_info))
                    }
                }
            }
        }
    }
}
