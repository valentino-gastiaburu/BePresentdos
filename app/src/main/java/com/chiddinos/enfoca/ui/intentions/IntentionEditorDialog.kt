package com.chiddinos.enfoca.ui.intentions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.chiddinos.enfoca.R
import com.chiddinos.enfoca.domain.Intention
import com.chiddinos.enfoca.ui.components.AppIcon

/** Editor de una intención: aperturas al día y minutos por apertura. */
@Composable
fun IntentionEditorDialog(
    label: String,
    initial: Intention,
    isExisting: Boolean,
    onSave: (Intention) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var maxOpens by remember { mutableIntStateOf(initial.maxOpensPerDay) }
    var minutes by remember { mutableIntStateOf(initial.minutesPerOpen) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        icon = { AppIcon(initial.packageName, size = 56.dp) },
        title = { Text(label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Stepper(stringResource(R.string.editor_max_opens), maxOpens, 1..99) { maxOpens = it }
                Stepper(stringResource(R.string.editor_minutes), minutes, 1..120) { minutes = it }
                if (isExisting) {
                    TextButton(onClick = onRemove) {
                        Text(stringResource(R.string.editor_remove), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(initial.copy(maxOpensPerDay = maxOpens, minutesPerOpen = minutes)) }) {
                Text(stringResource(R.string.editor_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.editor_cancel)) }
        },
    )
}

@Composable
private fun Stepper(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(onClick = { onChange((value - 1).coerceIn(range)) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Remove, contentDescription = null)
            }
            Text(value.toString(), style = MaterialTheme.typography.headlineMedium)
            FilledTonalIconButton(onClick = { onChange((value + 1).coerceIn(range)) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null)
            }
        }
    }
}
