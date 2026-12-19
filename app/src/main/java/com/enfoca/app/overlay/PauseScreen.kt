package com.enfoca.app.overlay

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
import com.enfoca.app.R
import com.enfoca.app.ui.theme.EnfocaColors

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
}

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

/** Ícono de una app como bitmap de Compose (null si ya no está instalada). */
fun PackageManager.iconBitmap(packageName: String): ImageBitmap? = runCatching {
    getApplicationIcon(packageName).toBitmap(256, 256).asImageBitmap()
}.getOrNull()
