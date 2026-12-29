package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.Locale

/**
 * Built-in on-device TextToSpeech engine supporting live Read-Aloud playback and
 * real WAV file synthesis saved directly to Downloads with zero storage permissions.
 */
class PageAudioEngine(
    private val context: Context,
    private val onSpeakingChanged: (Boolean) -> Unit,
    private val onSynthesisComplete: (success: Boolean, fileName: String, uriString: String, sizeBytes: Long) -> Unit
) {
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var pendingSpeak: Pair<String, Float>? = null
    private var pendingSynth: Triple<String, String, Float>? = null
    private var tempExportFile: File? = null
    private var activeExportName: String = ""

    private fun ensureInitialized() {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            isReady = status == TextToSpeech.SUCCESS
            if (isReady) {
                tts?.language = Locale.getDefault()
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        if (utteranceId == UTTERANCE_PLAY) onSpeakingChanged(true)
                    }

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == UTTERANCE_PLAY) {
                            onSpeakingChanged(false)
                        } else if (utteranceId == UTTERANCE_EXPORT) {
                            finalizeExportedWav()
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (utteranceId == UTTERANCE_PLAY) onSpeakingChanged(false)
                        else if (utteranceId == UTTERANCE_EXPORT) {
                            onSynthesisComplete(false, activeExportName, "", 0L)
                        }
                    }
                })
                pendingSpeak?.let { (txt, spd) ->
                    pendingSpeak = null
                    speak(txt, spd)
                }
                pendingSynth?.let { (title, txt, spd) ->
                    pendingSynth = null
                    synthesizeToDownloads(title, txt, spd)
                }
            }
        }
    }

    fun speak(text: String, speed: Float = 1.0f) {
        val clean = text.trim().take(3900)
        if (clean.isEmpty()) return
        ensureInitialized()
        if (!isReady) {
            pendingSpeak = clean to speed
            return
        }
        runCatching {
            tts?.setSpeechRate(speed.coerceIn(0.6f, 2.0f))
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, Bundle(), UTTERANCE_PLAY)
            onSpeakingChanged(true)
        }
    }

    fun setSpeed(speed: Float) {
        runCatching { tts?.setSpeechRate(speed.coerceIn(0.6f, 2.0f)) }
    }

    fun stop() {
        pendingSpeak = null
        runCatching { tts?.stop() }
        onSpeakingChanged(false)
    }

    fun synthesizeToDownloads(title: String, text: String, speed: Float = 1.0f) {
        val clean = text.trim().take(3900)
        if (clean.isEmpty()) {
            onSynthesisComplete(false, "", "", 0L)
            return
        }
        ensureInitialized()
        if (!isReady) {
            pendingSynth = Triple(title, clean, speed)
            return
        }
        val fileName = "${UrlHelper.sanitizeFileName(title)}_${System.currentTimeMillis()}.wav"
        activeExportName = fileName
        val outFile = File(context.cacheDir, fileName)
        tempExportFile = outFile
        runCatching {
            tts?.setSpeechRate(speed.coerceIn(0.6f, 2.0f))
            val params = Bundle()
            val code = tts?.synthesizeToFile(clean, params, outFile, UTTERANCE_EXPORT)
            if (code != TextToSpeech.SUCCESS) {
                onSynthesisComplete(false, fileName, "", 0L)
            }
        }.onFailure {
            onSynthesisComplete(false, fileName, "", 0L)
        }
    }

    private fun finalizeExportedWav() {
        val src = tempExportFile ?: run {
            onSynthesisComplete(false, activeExportName, "", 0L)
            return
        }
        if (!src.exists() || src.length() == 0L) {
            onSynthesisComplete(false, activeExportName, "", 0L)
            return
        }
        val size = src.length()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, activeExportName)
                    put(MediaStore.Downloads.MIME_TYPE, "audio/wav")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        src.inputStream().use { inp -> inp.copyTo(out) }
                    }
                    src.delete()
                    onSynthesisComplete(true, activeExportName, uri.toString(), size)
                    return
                }
            }
            val destDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            destDir.mkdirs()
            val dest = File(destDir, activeExportName)
            src.copyTo(dest, overwrite = true)
            src.delete()
            onSynthesisComplete(true, activeExportName, android.net.Uri.fromFile(dest).toString(), size)
        }.onFailure {
            onSynthesisComplete(false, activeExportName, "", 0L)
        }
    }

    fun release() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
    }

    companion object {
        private const val UTTERANCE_PLAY = "mobcob_audio_play"
        private const val UTTERANCE_EXPORT = "mobcob_audio_wav"
    }
}
