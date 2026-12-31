package com.example.media

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.RandomAccessFile
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceoverEngine"

data class TtsWavInfo(
    val file: File,
    val sampleRate: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val dataOffset: Long,
    val dataSize: Int,
    val durationMs: Long
)

class VoiceoverEngine(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private val initReady = CompletableDeferred<Boolean>()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _hasArabicVoice = MutableStateFlow(true)
    val hasArabicVoice: StateFlow<Boolean> = _hasArabicVoice.asStateFlow()

    private val pendingSyntheses = mutableMapOf<String, CompletableDeferred<Boolean>>()

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                configureArabicLocale()
                installListener()
                initReady.complete(true)
            } else {
                Log.e(TAG, "TTS initialization failed with status=$status")
                _hasArabicVoice.value = false
                initReady.complete(false)
            }
        }
    }

    private fun configureArabicLocale() {
        val engine = tts ?: return
        val preferredLocales = listOf(
            Locale.forLanguageTag("ar-SA"),
            Locale.forLanguageTag("ar-EG"),
            Locale.forLanguageTag("ar")
        )
        var selected = false
        for (locale in preferredLocales) {
            val res = engine.setLanguage(locale)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                selected = true
                break
            }
        }
        _hasArabicVoice.value = selected
        if (!selected) {
            Log.w(TAG, "Arabic TTS voice not reported as available; using system default.")
        }
    }

    private fun installListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId?.startsWith("preview_") == true) {
                    _isSpeaking.value = true
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId?.startsWith("preview_") == true) {
                    _isSpeaking.value = false
                }
                utteranceId?.let { id ->
                    synchronized(pendingSyntheses) {
                        pendingSyntheses.remove(id)?.complete(true)
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleError(utteranceId)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                Log.e(TAG, "TTS utterance error id=$utteranceId code=$errorCode")
                handleError(utteranceId)
            }

            private fun handleError(utteranceId: String?) {
                if (utteranceId?.startsWith("preview_") == true) {
                    _isSpeaking.value = false
                }
                utteranceId?.let { id ->
                    synchronized(pendingSyntheses) {
                        pendingSyntheses.remove(id)?.complete(false)
                    }
                }
            }
        })
    }

    suspend fun speakPreview(
        text: String,
        rate: Float = 0.96f,
        pitch: Float = 0.95f
    ) {
        if (text.isBlank()) return
        val ready = withTimeoutOrNull(4_000L) { initReady.await() } ?: false
        if (!ready) return
        val engine = tts ?: return
        engine.setSpeechRate(rate.coerceIn(0.6f, 1.5f))
        engine.setPitch(pitch.coerceIn(0.7f, 1.4f))
        val id = "preview_${UUID.randomUUID()}"
        val params = Bundle()
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, id)
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
    }

    suspend fun synthesizeToWav(
        text: String,
        outputFile: File,
        rate: Float = 0.96f,
        pitch: Float = 0.95f
    ): TtsWavInfo? = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext null
        val ready = withTimeoutOrNull(5_000L) { initReady.await() } ?: false
        if (!ready) return@withContext null
        val engine = tts ?: return@withContext null

        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        engine.setSpeechRate(rate.coerceIn(0.6f, 1.5f))
        engine.setPitch(pitch.coerceIn(0.7f, 1.4f))

        val utteranceId = "synth_${UUID.randomUUID()}"
        val deferred = CompletableDeferred<Boolean>()
        synchronized(pendingSyntheses) {
            pendingSyntheses[utteranceId] = deferred
        }

        val params = Bundle()
        val enqueueResult = engine.synthesizeToFile(text, params, outputFile, utteranceId)
        if (enqueueResult != TextToSpeech.SUCCESS) {
            synchronized(pendingSyntheses) { pendingSyntheses.remove(utteranceId) }
            Log.e(TAG, "synthesizeToFile failed to enqueue for text length=${text.length}")
            return@withContext null
        }

        val success = withTimeoutOrNull(25_000L) { deferred.await() } ?: false
        if (!success || !outputFile.exists() || outputFile.length() <= 44L) {
            synchronized(pendingSyntheses) { pendingSyntheses.remove(utteranceId) }
            return@withContext null
        }

        parseWavHeader(outputFile)
    }

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "TTS release warning", e)
        } finally {
            tts = null
        }
    }

    companion object {
        fun parseWavHeader(file: File): TtsWavInfo? {
            return try {
                RandomAccessFile(file, "r").use { raf ->
                    if (raf.length() < 44L) return null
                    val header = ByteArray(12)
                    raf.readFully(header)
                    if (String(header, 0, 4) != "RIFF" || String(header, 8, 4) != "WAVE") {
                        return null
                    }
                    var sampleRate = 22050
                    var channels = 1
                    var bitsPerSample = 16
                    var dataOffset = -1L
                    var dataSize = 0

                    while (raf.filePointer + 8 <= raf.length()) {
                        val idBytes = ByteArray(4)
                        raf.readFully(idBytes)
                        val chunkId = String(idBytes)
                        val chunkSize = readIntLE(raf)
                        if (chunkSize < 0) break

                        when (chunkId) {
                            "fmt " -> {
                                if (chunkSize >= 16) {
                                    readShortLE(raf) // audioFormat
                                    channels = readShortLE(raf)
                                    sampleRate = readIntLE(raf)
                                    readIntLE(raf) // byteRate
                                    readShortLE(raf) // blockAlign
                                    bitsPerSample = readShortLE(raf)
                                    val remaining = chunkSize - 16
                                    if (remaining > 0) raf.skipBytes(remaining)
                                } else {
                                    raf.skipBytes(chunkSize)
                                }
                            }
                            "data" -> {
                                dataOffset = raf.filePointer
                                val available = (raf.length() - dataOffset).toInt().coerceAtLeast(0)
                                dataSize = if (chunkSize in 1..available) chunkSize else available
                                break
                            }
                            else -> {
                                raf.skipBytes(chunkSize)
                            }
                        }
                    }

                    if (dataOffset < 0 || dataSize <= 0 || sampleRate <= 0 || channels <= 0) {
                        return null
                    }
                    val bytesPerSample = (bitsPerSample / 8).coerceAtLeast(1)
                    val totalFrames = dataSize / (channels * bytesPerSample)
                    val durationMs = (totalFrames * 1000L) / sampleRate
                    TtsWavInfo(
                        file = file,
                        sampleRate = sampleRate,
                        channels = channels,
                        bitsPerSample = bitsPerSample,
                        dataOffset = dataOffset,
                        dataSize = dataSize,
                        durationMs = durationMs
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse WAV header", e)
                null
            }
        }

        private fun readIntLE(raf: RandomAccessFile): Int {
            val b0 = raf.read()
            val b1 = raf.read()
            val b2 = raf.read()
            val b3 = raf.read()
            if ((b0 or b1 or b2 or b3) < 0) return -1
            return b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
        }

        private fun readShortLE(raf: RandomAccessFile): Int {
            val b0 = raf.read()
            val b1 = raf.read()
            if ((b0 or b1) < 0) return -1
            return b0 or (b1 shl 8)
        }
    }
}
