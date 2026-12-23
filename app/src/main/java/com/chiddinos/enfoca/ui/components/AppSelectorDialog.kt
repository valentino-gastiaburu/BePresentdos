package com.chiddinos.enfoca.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.chiddinos.enfoca.R
import com.chiddinos.enfoca.data.apps.InstalledApp
import com.chiddinos.enfoca.domain.BlockPolicy
import java.text.Normalizer

/** Elige "Todas las apps" o un conjunto concreto. Las esenciales (llamadas, ajustes) nunca se bloquean. */
@Composable
fun AppSelectorDialog(
    apps: List<InstalledApp>,
    initialAllApps: Boolean,
    initialPackages: Set<String>,
    onConfirm: (allApps: Boolean, packages: Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var allApps by remember { mutableStateOf(initialAllApps) }
    var selected by remember { mutableStateOf(initialPackages) }
    var query by remember { mutableStateOf("") }
    val candidates = remember(apps) { apps.filter { it.packageName !in BlockPolicy.ESSENTIALS } }
    val filtered = remember(candidates, query) {
        if (query.isBlank()) candidates else candidates.filter { it.label.plain().contains(query.plain()) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.selector_title), style = MaterialTheme.typography.titleLarge)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.selector_all), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.selector_all_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = allApps, onCheckedChange = { allApps = it })
                }
                if (!allApps) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        placeholder = { Text(stringResource(R.string.picker_search)) },
                    )
                    LazyColumn(Modifier.weight(1f)) {
                        items(filtered, key = { it.packageName }) { app ->
                            val checked = app.packageName in selected
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selected = if (checked) selected - app.packageName else selected + app.packageName
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                AppIcon(app.packageName, size = 40.dp)
                                Text(app.label, Modifier.weight(1f), maxLines = 1)
                                Checkbox(checked = checked, onCheckedChange = null)
                            }
                        }
                    }
                } else {
                    Column(Modifier.weight(1f)) {}
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.editor_cancel)) }
                    TextButton(
                        onClick = { onConfirm(allApps, selected) },
                        enabled = allApps || selected.isNotEmpty(),
                    ) { Text(stringResource(R.string.editor_save)) }
                }
            }
        }
    }
}

private fun String.plain(): String =
    Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
