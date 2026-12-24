package com.tertiaryinfotech.tapcard.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlueDeep

/**
 * On-device dictation with Android's [SpeechRecognizer]: partial results as
 * you speak, and it stops by itself when you stop talking. The twin of the
 * iOS `SpeechRecognizer` used by the opportunity and appointment forms.
 */
class SpeechInput(private val context: Context) {
    enum class Phase { IDLE, LISTENING, FINISHED, ERROR }

    var phase by mutableStateOf(Phase.IDLE)
        private set
    var transcript by mutableStateOf("")
        private set
    /** Microphone level 0…1, for the pulsing mic. */
    var level by mutableFloatStateOf(0f)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    private var recognizer: SpeechRecognizer? = null

    fun start() {
        release()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            fail("Speech recognition isn't available on this phone. Type it instead.")
            return
        }
        transcript = ""
        message = null
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        r.setRecognitionListener(listener)
        recognizer = r
        phase = Phase.LISTENING
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            },
        )
    }

    /** Stop listening; what was heard so far is delivered. */
    fun stop() {
        recognizer?.stopListening()
    }

    fun cancel() {
        release()
        if (phase == Phase.LISTENING) phase = Phase.IDLE
    }

    /** Forget what was heard (the form's ✕): stop listening, show nothing. */
    fun clear() {
        release()
        transcript = ""
        message = null
        phase = Phase.IDLE
    }

    fun denied() = fail("Allow the microphone for LahLah Card to speak instead of typing.")

    private fun fail(text: String) {
        message = text
        phase = Phase.ERROR
    }

    private fun release() {
        recognizer?.let {
            it.setRecognitionListener(null)
            it.cancel()
            it.destroy()
        }
        recognizer = null
        level = 0f
    }

    private fun best(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) {
            level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
        }
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            level = 0f
        }
        override fun onPartialResults(partialResults: Bundle?) {
            best(partialResults)?.let { transcript = it }
        }
        override fun onResults(results: Bundle?) {
            best(results)?.let { transcript = it }
            release()
            if (transcript.isBlank()) fail("Didn't catch that. Tap the mic and try again.") else phase = Phase.FINISHED
        }
        override fun onError(error: Int) {
            release()
            when {
                transcript.isNotBlank() -> phase = Phase.FINISHED
                error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> denied()
                error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    fail("Didn't catch that. Tap the mic and try again.")
                error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    fail("Speech needs a connection on this phone. Try again, or type it.")
                else -> fail("Couldn't listen just now. Tap the mic to try again.")
            }
        }
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}

@Composable
fun rememberSpeechInput(): SpeechInput {
    val context = LocalContext.current
    val speech = remember { SpeechInput(context.applicationContext) }
    DisposableEffect(speech) { onDispose { speech.cancel() } }
    return speech
}

/**
 * The big mic at the top of a voice-first form: tap to talk (asks for the
 * microphone the first time), tap again to stop. [autoStart] opens the form
 * already listening.
 */
@Composable
fun VoiceInputCard(speech: SpeechInput, hint: String, autoStart: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) speech.start() else speech.denied()
    }
    fun listen() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) speech.start() else permission.launch(Manifest.permission.RECORD_AUDIO)
    }
    LaunchedEffect(Unit) { if (autoStart) listen() }

    val listening = speech.phase == SpeechInput.Phase.LISTENING
    val pulse by animateFloatAsState(if (listening) 1f + speech.level * 0.18f else 1f, tween(120), label = "micPulse")

    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BrandBlue.copy(alpha = 0.08f))
            .border(1.dp, BrandBlue.copy(alpha = if (listening) 0.45f else 0.15f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(64.dp)
                .scale(pulse)
                .shadow(if (listening) 14.dp else 6.dp, CircleShape, spotColor = BrandBlue, ambientColor = BrandBlue)
                .clip(CircleShape)
                .background(
                    if (listening) Brush.linearGradient(listOf(Color(0xFFDC2626), Color(0xFFF97316)))
                    else Brush.linearGradient(listOf(BrandBlue, BrandBlueDeep)),
                )
                .tappable { if (listening) speech.stop() else listen() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (listening) Icons.Filled.Stop else Icons.Filled.Mic,
                contentDescription = if (listening) "Stop listening" else "Speak",
                tint = Color.White,
                modifier = Modifier.size(30.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                when (speech.phase) {
                    SpeechInput.Phase.LISTENING -> "Listening…"
                    SpeechInput.Phase.FINISHED -> "Heard"
                    SpeechInput.Phase.ERROR -> "Tap the mic to talk"
                    SpeechInput.Phase.IDLE -> "Tap the mic and say it"
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (listening) Color(0xFFDC2626) else BrandBlue,
            )
            Text(
                when {
                    speech.transcript.isNotBlank() -> "“${speech.transcript}”"
                    speech.phase == SpeechInput.Phase.ERROR -> speech.message.orEmpty()
                    else -> hint
                },
                fontSize = 14.sp,
                lineHeight = 19.sp,
                color = if (speech.transcript.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
