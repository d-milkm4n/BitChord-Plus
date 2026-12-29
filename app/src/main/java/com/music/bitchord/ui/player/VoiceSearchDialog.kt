package com.music.bitchord.ui.player

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.UiStyle
import com.music.bitchord.ui.icons.SfIcons
import java.util.Locale

/**
 * Fork v12.3.2: voice search in BitChord +'s own window — Liquid
 * Glass or Material You like the rest of the app's menus, instead
 * of Google's recogniser sheet breaking the aesthetic. The speech
 * engine is still the system's ([SpeechRecognizer]), only the
 * window is ours; partial results show live as he speaks.
 */
@Composable
internal fun VoiceSearchDialog(
    onResult: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val materialYou = AppSettings.uiStyle.value == UiStyle.MATERIAL_YOU
    var partial by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { ok ->
        granted = ok
        if (!ok) failed = true
    }
    LaunchedEffect(Unit) {
        if (!granted) permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val recognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }
    DisposableEffect(recognizer) {
        onDispose { runCatching { recognizer?.destroy() } }
    }
    LaunchedEffect(granted, recognizer) {
        if (!granted) return@LaunchedEffect
        if (recognizer == null) {
            failed = true
            return@LaunchedEffect
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { listening = true }
            override fun onBeginningOfSpeech() { listening = true }
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { listening = false }
            override fun onError(error: Int) {
                listening = false
                if (partial.isNotBlank()) onResult(partial) else failed = true
            }
            override fun onResults(results: Bundle?) {
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim().orEmpty()
                if (spoken.isNotEmpty()) onResult(spoken) else failed = true
            }
            override fun onPartialResults(partialResults: Bundle?) {
                partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.let { partial = it }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching { recognizer.startListening(intent) }
            .onFailure { failed = true }
    }

    val dark = MaterialTheme.colorScheme.surface.luminance() <= 0.5f
    val pulse = rememberInfiniteTransition(label = "voicePulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (listening) 1.18f else 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "voicePulseScale",
    )
    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(if (materialYou) 28.dp else 24.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    if (materialYou) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else if (dark) {
                        Color(0xFF1C1C22).copy(alpha = 0.82f)
                    } else {
                        Color.White.copy(alpha = 0.82f)
                    },
                )
                .then(
                    if (materialYou) Modifier
                    else Modifier.border(0.8.dp, Color.White.copy(alpha = 0.35f), shape),
                )
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(76.dp)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(
                        if (materialYou) MaterialTheme.colorScheme.primary
                        else Color.White.copy(alpha = if (dark) 0.16f else 0.55f),
                    )
                    .then(
                        if (materialYou) Modifier
                        else Modifier.border(
                            0.8.dp, Color.White.copy(alpha = 0.45f), CircleShape,
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = SfIcons.MusicMicrophone,
                    contentDescription = null,
                    tint = if (materialYou) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(34.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = when {
                    failed -> stringResource(R.string.voice_search_unavailable)
                    partial.isNotBlank() -> partial
                    else -> stringResource(R.string.voice_search_prompt)
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (materialYou) MaterialTheme.colorScheme.secondaryContainer
                        else Color.White.copy(alpha = if (dark) 0.14f else 0.5f),
                    )
                    .clickable { onDismiss() }
                    .padding(horizontal = 22.dp, vertical = 10.dp),
            ) {
                Text(
                    text = stringResource(android.R.string.cancel),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
