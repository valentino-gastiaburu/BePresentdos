package com.chiddinos.enfoca.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.chiddinos.enfoca.R
import com.chiddinos.enfoca.data.datastore.ConsentKind
import com.chiddinos.enfoca.ui.components.PillButton
import com.chiddinos.enfoca.ui.theme.EnfocaColors

private data class DisclosureText(
    val title: Int,
    val does: List<Int>,
    val doesNot: List<Int>,
)

private fun textFor(kind: ConsentKind) = when (kind) {
    ConsentKind.ACCESSIBILITY -> DisclosureText(
        R.string.disc_acc_title,
        listOf(R.string.disc_acc_does1, R.string.disc_acc_does2),
        listOf(R.string.disc_acc_not1, R.string.disc_acc_not2, R.string.disc_acc_not3),
    )
    ConsentKind.USAGE -> DisclosureText(
        R.string.disc_usage_title,
        listOf(R.string.disc_usage_does1),
        listOf(R.string.disc_usage_not1),
    )
    ConsentKind.OVERLAY -> DisclosureText(
        R.string.disc_overlay_title,
        listOf(R.string.disc_overlay_does1),
        listOf(R.string.disc_overlay_not1),
    )
}

/**
 * Aviso destacado a pantalla completa. "No acepto" vuelve a la lista sin abrir ninguna
 * configuración del sistema.
 */
@Composable
fun DisclosureScreen(
    kind: ConsentKind,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = textFor(kind)
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(text.title), style = MaterialTheme.typography.headlineMedium)
                Section(R.string.disc_does_header, text.does, yes = true)
                Section(R.string.disc_not_header, text.doesNot, yes = false)
                Text(
                    stringResource(R.string.disc_footer),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PillButton(text = stringResource(R.string.disc_accept), onClick = onAccept)
                OutlinedButton(
                    onClick = onDecline,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text(stringResource(R.string.disc_decline)) }
            }
        }
    }
}

@Composable
private fun Section(header: Int, items: List<Int>, yes: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(header), style = MaterialTheme.typography.titleMedium)
        items.forEach {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Icon(
                    if (yes) Icons.Filled.Check else Icons.Filled.Close,
                    contentDescription = null,
                    tint = if (yes) EnfocaColors.Success else MaterialTheme.colorScheme.error,
                )
                Text(stringResource(it), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
