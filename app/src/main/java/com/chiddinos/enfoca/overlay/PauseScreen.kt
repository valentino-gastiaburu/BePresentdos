package com.chiddinos.enfoca.overlay

import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.chiddinos.enfoca.R
import com.chiddinos.enfoca.ui.theme.EnfocaColors

sealed interface PauseContent {
    val label: String
    val icon: ImageBitmap?

    data class Pause(
        override val label: String,
        override val icon: ImageBitmap?,
        val opensToday: Int,
        val max: Int,
        val minutes: Int,
    ) : PauseContent

    data class Limit(
        override val label: String,
        override val icon: ImageBitmap?,
        val max: Int,
    ) : PauseContent

    data class TimeUp(
        override val label: String,
        override val icon: ImageBitmap?,
    ) : PauseContent

    /** Bloqueo manual o sesión activa hasta [until]; solo se abre por emergencia. */
    data class Blocked(
        override val label: String,
        override val icon: ImageBitmap?,
        val until: Long,
    ) : PauseContent
}

/** Minutos que dura una apertura por emergencia. */
const val EMERGENCY_MINUTES = 5

/** Segundos de espera obligatoria antes de poder usar la emergencia. */
const val EMERGENCY_WAIT_SECONDS = 30

@Composable
fun PauseScreen(
    content: PauseContent,
    onBack: () -> Unit,
    onOpen: () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(EnfocaColors.PauseTop, EnfocaColors.PauseBottom)))
            .systemBarsPadding()
            .padding(horizontal = 32.dp, vertical = 24.dp),
    ) {
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(tween(350)) + scaleIn(tween(350), initialScale = 0.92f),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                content.icon?.let {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        modifier = Modifier
                            .size(112.dp)
                            .clip(RoundedCornerShape(30.dp)),
                    )
                }
                Text(
                    content.label,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Texts(content)
                Spacer(Modifier.size(16.dp))
                Buttons(content, onBack, onOpen)
            }
        }
    }
}

@Composable
private fun Texts(content: PauseContent) {
    val soft = Color.White.copy(alpha = 0.78f)
    when (content) {
        is PauseContent.Pause -> {
            Text(
                stringResource(R.string.pause_message, content.max),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            val shown by animateIntAsState(content.opensToday, tween(700), label = "opens")
            Text(
                stringResource(R.string.pause_counter, shown, content.max),
                style = MaterialTheme.typography.bodyLarge,
                color = soft,
            )
        }
        is PauseContent.Limit -> {
            Text(
                stringResource(R.string.limit_reached),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.pause_counter, content.max, content.max),
                style = MaterialTheme.typography.bodyLarge,
                color = soft,
            )
        }
        is PauseContent.Blocked -> {
            Text(
                stringResource(R.string.blocked_title),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            val until = remember(content.until) {
                java.time.Instant.ofEpochMilli(content.until).atZone(java.time.ZoneId.systemDefault())
                    .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
            }
            Text(
                stringResource(R.string.blocked_until, until),
                style = MaterialTheme.typography.bodyLarge,
                color = soft,
                textAlign = TextAlign.Center,
            )
        }
        is PauseContent.TimeUp -> Text(
            stringResource(R.string.time_up),
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Buttons(content: PauseContent, onBack: () -> Unit, onOpen: () -> Unit) {
    if (content is PauseContent.TimeUp) return
    Button(
        onClick = onBack,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = EnfocaColors.PauseTop),
    ) {
        Text(
            stringResource(if (content is PauseContent.Limit) R.string.back_home else R.string.pause_better_not),
            style = MaterialTheme.typography.labelLarge,
        )
    }
    if (content is PauseContent.Blocked) {
        EmergencyButton(onConfirm = onOpen)
    }
    if (content is PauseContent.Pause) {
        TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(
                stringResource(R.string.pause_open_for, content.minutes),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

/** Emergencia: pide esperar 30 s antes de permitir abrir; el uso queda registrado. */
@Composable
private fun EmergencyButton(onConfirm: () -> Unit) {
    var waiting by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(EMERGENCY_WAIT_SECONDS) }
    val soft = Color.White.copy(alpha = 0.85f)

    LaunchedEffect(waiting) {
        if (waiting) {
            secondsLeft = EMERGENCY_WAIT_SECONDS
            while (secondsLeft > 0) {
                kotlinx.coroutines.delay(1_000)
                secondsLeft--
            }
        }
    }

    when {
        !waiting -> TextButton(onClick = { waiting = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.emergency_button), color = soft, style = MaterialTheme.typography.labelLarge)
        }
        secondsLeft > 0 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(R.string.emergency_waiting, secondsLeft),
                color = soft,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = { waiting = false }) {
                Text(stringResource(R.string.editor_cancel), color = soft)
            }
        }
        else -> TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(
                stringResource(R.string.emergency_open, EMERGENCY_MINUTES),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** Ícono de una app como bitmap de Compose (null si ya no está instalada). */
fun PackageManager.iconBitmap(packageName: String): ImageBitmap? = runCatching {
    getApplicationIcon(packageName).toBitmap(256, 256).asImageBitmap()
}.getOrNull()
