package com.enfoca.app.ui.home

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.enfoca.app.R
import com.enfoca.app.ui.components.AppIcon
import com.enfoca.app.ui.components.GradientHeader
import com.enfoca.app.ui.components.PillButton
import com.enfoca.app.ui.intentions.IntentionEditorDialog
import com.enfoca.app.ui.onboarding.PermissionsViewModel

@Composable
fun HomeScreen(
    onAddApp: () -> Unit,
    onOpenPermissions: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
    permissionsViewModel: PermissionsViewModel = hiltViewModel(),
) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val permissions by permissionsViewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { permissionsViewModel.refresh() }

    var editing by remember { mutableStateOf<IntentionRow?>(null) }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                GradientHeader(
                    title = stringResource(R.string.title_home),
                    subtitle = stringResource(R.string.home_subtitle),
                )
            }
            if (!permissions.requiredGranted) {
                item {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .fillMaxWidth()
                            .clickable(onClick = onOpenPermissions),
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.home_missing_title), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.home_missing_body), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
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
        }
        PillButton(
            text = stringResource(R.string.home_add_app),
            onClick = onAddApp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
    }

    editing?.let { row ->
        IntentionEditorDialog(
            label = row.label,
            initial = row.intention,
            isExisting = true,
            onSave = { viewModel.save(it); editing = null },
            onRemove = { viewModel.remove(row.intention.packageName); editing = null },
            onDismiss = { editing = null },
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
