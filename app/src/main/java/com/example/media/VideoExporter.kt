package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.AspectMode
import com.example.data.ExportProgress
import com.example.data.ExportQuality
import com.example.data.MotionStyle
import com.example.data.ProjectEntity
import com.example.data.SceneEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import kotlin.coroutines.coroutineContext
import kotlin.math.min
import kotlin.math.roundToInt

private const val TAG = "VideoExporter"
private const val AUDIO_SAMPLE_RATE = 44100
private const val AUDIO_CHANNEL_COUNT = 1
private const val AUDIO_BIT_RATE = 64_000
private const val MAX_SCENE_GAP_MS = 350L

data class ExportedVideoResult(
    val outputFile: File,
    val sizeBytes: Long,
    val durationSec: Int,
    val gallerySaved: Boolean
)

/**
 * Lightweight, zero-FFmpeg MP4 video exporter engineered for low-RAM devices like Lenovo Tab M8.
 * Renders Ken Burns motion, RTL Arabic captions, and channel watermark directly onto a
 * MediaCodec Surface while muxing synthesized Arabic TTS voiceover encoded as AAC.
 */
class VideoExporter(
    private val context: Context,
    private val voiceoverEngine: VoiceoverEngine
) {
    private data class PreparedScene(
        val scene: SceneEntity,
        val wavInfo: TtsWavInfo?,
        val durationMs: Long
    )

    suspend fun exportProject(
        project: ProjectEntity,
        scenes: List<SceneEntity>,
        quality: ExportQuality,
        onProgress: (ExportProgress) -> Unit
    ): Result<ExportedVideoResult> = withContext(Dispatchers.IO) {
        if (scenes.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("لا توجد مشاهد للتصدير."))
        }

        val aspectMode = AspectMode.entries.firstOrNull { it.name == project.aspectMode }
            ?: AspectMode.PORTRAIT_9_16
        val width = if (quality == ExportQuality.FAST_M8) aspectMode.fastWidth else aspectMode.hdWidth
        val height = if (quality == ExportQuality.FAST_M8) aspectMode.fastHeight else aspectMode.hdHeight
        val fps = quality.fps

        val ttsCacheDir = File(context.cacheDir, "tts_export").apply { mkdirs() }
        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val outFile = File(exportsDir, "khalf_mashhad_${project.id}_${System.currentTimeMillis()}.mp4")

        try {
            // Step 1: Synthesize real Arabic voiceover per scene
            onProgress(ExportProgress("جاري تجهيز التعليق الصوتي للمشاهد...", 0.05f))
            val prepared = mutableListOf<PreparedScene>()
            scenes.forEachIndexed { idx, scene ->
                coroutineContext.ensureActive()
                val frac = 0.05f + (idx.toFloat() / scenes.size) * 0.25f
                onProgress(ExportProgress("توليد صوت المشهد ${idx + 1} من ${scenes.size}...", frac))
                val wavFile = File(ttsCacheDir, "scene_${project.id}_${scene.id}.wav")
                val wavInfo = if (scene.narration.isNotBlank()) {
                    voiceoverEngine.synthesizeToWav(
                        text = scene.narration,
                        outputFile = wavFile,
                        rate = project.speechRate,
                        pitch = project.speechPitch
                    )
                } else {
                    null
                }
                val baseMs = (scene.durationSeconds * 1000L).coerceAtLeast(3_000L)
                val finalMs = if (wavInfo != null) {
                    maxOf(baseMs, wavInfo.durationMs + MAX_SCENE_GAP_MS)
                } else {
                    baseMs
                }
                prepared.add(PreparedScene(scene, wavInfo, finalMs))
            }

            val totalDurationMs = prepared.sumOf { it.durationMs }.coerceAtLeast(1_000L)
            val hasAnyAudio = prepared.any { it.wavInfo != null }

            // Step 2: Configure MediaCodec Video Encoder (H.264) using Surface input
            onProgress(ExportProgress("بدء ترميز الفيديو السريع...", 0.32f))
            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                setInteger(MediaFormat.KEY_BIT_RATE, quality.bitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }
            val videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            videoEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = videoEncoder.createInputSurface()
            videoEncoder.start()

            // Optional Audio Encoder (AAC 44.1kHz mono)
            var audioEncoder: MediaCodec? = null
            if (hasAnyAudio) {
                val audioFormat = MediaFormat.createAudioFormat(
                    MediaFormat.MIMETYPE_AUDIO_AAC,
                    AUDIO_SAMPLE_RATE,
                    AUDIO_CHANNEL_COUNT
                ).apply {
                    setInteger(
                        MediaFormat.KEY_AAC_PROFILE,
                        MediaCodecInfo.CodecProfileLevel.AACObjectLC
                    )
                    setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BIT_RATE)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
                }
                audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).also {
                    it.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    it.start()
                }
            }

            val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var muxerStarted = false
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            val expectedTracks = if (audioEncoder != null) 2 else 1
            var addedTracks = 0

            val videoBufferInfo = MediaCodec.BufferInfo()
            val audioBufferInfo = MediaCodec.BufferInfo()

            // Load Arabic Cairo font once for crisp burned-in captions
            val cairoTypeface = try {
                ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT_BOLD
            } catch (_: Exception) {
                Typeface.DEFAULT_BOLD
            }

            // Prepare Reusable Paints (zero per-frame allocations!)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val vignettePaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(
                        Color.argb(120, 10, 12, 18),
                        Color.argb(0, 10, 12, 18),
                        Color.argb(40, 10, 12, 18),
                        Color.argb(200, 10, 12, 18)
                    ),
                    floatArrayOf(0f, 0.28f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            val captionBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(195, 13, 14, 18)
            }
            val captionBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(140, 245, 166, 35)
                style = Paint.Style.STROKE
                strokeWidth = (width * 0.004f).coerceAtLeast(2f)
            }
            val captionTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = cairoTypeface
                textSize = (min(width, height) * 0.056f).coerceIn(24f, 44f)
                setShadowLayer(4f, 0f, 2f, Color.BLACK)
            }
            val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(185, 17, 19, 27)
            }
            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(245, 166, 35)
                typeface = cairoTypeface
                textSize = (min(width, height) * 0.036f).coerceIn(18f, 28f)
                textAlign = Paint.Align.CENTER
            }
            val fadePaint = Paint()

            fun drainEncoder(
                encoder: MediaCodec,
                info: MediaCodec.BufferInfo,
                isVideo: Boolean,
                endOfStream: Boolean
            ) {
                var guard = 0
                while (guard < 500) {
                    guard++
                    val idx = encoder.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)
                    when {
                        idx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                            else if (guard > 60) break
                        }
                        idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val newFormat = encoder.outputFormat
                            if (isVideo) {
                                videoTrackIndex = muxer.addTrack(newFormat)
                            } else {
                                audioTrackIndex = muxer.addTrack(newFormat)
                            }
                            addedTracks++
                            if (!muxerStarted && addedTracks == expectedTracks) {
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        idx >= 0 -> {
                            val data = encoder.getOutputBuffer(idx)
                            if (data != null && info.size > 0 && muxerStarted) {
                                if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    data.position(info.offset)
                                    data.limit(info.offset + info.size)
                                    val track = if (isVideo) videoTrackIndex else audioTrackIndex
                                    if (track >= 0) {
                                        muxer.writeSampleData(track, data, info)
                                    }
                                }
                            }
                            encoder.releaseOutputBuffer(idx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                break
                            }
                        }
                    }
                }
            }

            // Build complete PCM audio stream upfront only per-scene during feeding to stay low-RAM
            var totalFramesRendered = 0
            val totalExpectedFrames = ((totalDurationMs * fps) / 1000L).toInt().coerceAtLeast(1)

            // Wait for audio track registration if needed before writing video frames
            val audioFeedState = if (audioEncoder != null) {
                AudioFeedState(prepared, audioEncoder)
            } else {
                null
            }

            // Step 3: Render Video Frames
            for ((sceneIndex, item) in prepared.withIndex()) {
                coroutineContext.ensureActive()
                val sceneFrames = ((item.durationMs * fps) / 1000L).toInt().coerceAtLeast(fps)
                val bitmap = loadScaledSceneBitmap(item.scene.imagePath, width, height)
                val captionLayout = if (project.showCaptions && item.scene.caption.isNotBlank()) {
                    val maxTextWidth = (width * 0.80f).toInt()
                    StaticLayout.Builder.obtain(
                        item.scene.caption,
                        0,
                        item.scene.caption.length,
                        captionTextPaint,
                        maxTextWidth
                    )
                        .setAlignment(Layout.Alignment.ALIGN_CENTER)
                        .setLineSpacing(4f, 1.05f)
                        .setMaxLines(2)
                        .build()
                } else {
                    null
                }
                val motion = MotionStyle.fromKey(item.scene.motionStyle)

                for (f in 0 until sceneFrames) {
                    coroutineContext.ensureActive()
                    val t = if (sceneFrames > 1) f.toFloat() / (sceneFrames - 1) else 0f

                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        drawVideoFrame(
                            canvas = canvas,
                            width = width,
                            height = height,
                            bitmap = bitmap,
                            motion = motion,
                            progress = t,
                            captionLayout = captionLayout,
                            showWatermark = project.showWatermark,
                            bgPaint = bgPaint,
                            vignettePaint = vignettePaint,
                            captionBgPaint = captionBgPaint,
                            captionBorderPaint = captionBorderPaint,
                            badgeBgPaint = badgeBgPaint,
                            badgeTextPaint = badgeTextPaint,
                            fadePaint = fadePaint,
                            sceneIndex = sceneIndex,
                            sceneCount = prepared.size
                        )
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }

                    // Drain video encoder
                    drainEncoder(videoEncoder, videoBufferInfo, isVideo = true, endOfStream = false)

                    // Feed interleaved audio chunks so muxer never stalls on low-RAM buffers
                    audioFeedState?.feedUpToTimeMs(
                        targetMs = ((totalFramesRendered * 1000L) / fps) + 400L,
                        drain = { eos ->
                            drainEncoder(audioEncoder!!, audioBufferInfo, isVideo = false, endOfStream = eos)
                        }
                    )

                    totalFramesRendered++
                    if (totalFramesRendered % 6 == 0 || f == sceneFrames - 1) {
                        val videoProg = 0.34f + (totalFramesRendered.toFloat() / totalExpectedFrames) * 0.58f
                        onProgress(
                            ExportProgress(
                                "رسم المشهد ${sceneIndex + 1}/${prepared.size}...",
                                videoProg.coerceIn(0.34f, 0.92f)
                            )
                        )
                    }
                }
                bitmap?.recycle()
            }

            // Finish audio stream
            if (audioFeedState != null && audioEncoder != null) {
                onProgress(ExportProgress("دمج الصوت مع الفيديو...", 0.94f))
                audioFeedState.finish { eos ->
                    drainEncoder(audioEncoder, audioBufferInfo, isVideo = false, endOfStream = eos)
                }
            }

            // Finish video stream
            videoEncoder.signalEndOfInputStream()
            drainEncoder(videoEncoder, videoBufferInfo, isVideo = true, endOfStream = true)

            // Clean up codecs & muxer safely
            if (muxerStarted) {
                try {
                    muxer.stop()
                } catch (e: Exception) {
                    Log.w(TAG, "Muxer stop warning", e)
                }
            }
            muxer.release()
            videoEncoder.stop()
            videoEncoder.release()
            inputSurface.release()
            audioEncoder?.let {
                it.stop()
                it.release()
            }

            // Step 4: Save to device Gallery (MediaStore)
            onProgress(ExportProgress("حفظ الفيديو في المعرض...", 0.98f))
            val galleryUri = MediaStorageHelper.saveVideoToGallery(
                context = context,
                sourceFile = outFile,
                displayTitle = project.title
            )
            onProgress(ExportProgress("تم التصدير بنجاح!", 1f))

            Result.success(
                ExportedVideoResult(
                    outputFile = outFile,
                    sizeBytes = outFile.length(),
                    durationSec = (totalDurationMs / 1000L).toInt().coerceAtLeast(1),
                    gallerySaved = galleryUri != null
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Video export failed", e)
            if (outFile.exists()) outFile.delete()
            Result.failure(e)
        }
    }

    private fun loadScaledSceneBitmap(path: String?, targetW: Int, targetH: Int): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sampleSize = 1
            while (bounds.outWidth / (sampleSize * 2) >= targetW &&
                bounds.outHeight / (sampleSize * 2) >= targetH
            ) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565 // 2x lower RAM on Lenovo Tab M8!
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (e: Exception) {
            Log.w(TAG, "Could not decode scene bitmap $path", e)
            null
        }
    }

    private fun drawVideoFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        bitmap: Bitmap?,
        motion: MotionStyle,
        progress: Float,
        captionLayout: StaticLayout?,
        showWatermark: Boolean,
        bgPaint: Paint,
        vignettePaint: Paint,
        captionBgPaint: Paint,
        captionBorderPaint: Paint,
        badgeBgPaint: Paint,
        badgeTextPaint: Paint,
        fadePaint: Paint,
        sceneIndex: Int,
        sceneCount: Int
    ) {
        canvas.drawColor(Color.rgb(13, 14, 18))

        if (bitmap != null) {
            // Center-crop scale with smooth Ken Burns zoom/pan
            val imgRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
            val canvasRatio = width.toFloat() / height.toFloat()
            val baseScale = if (imgRatio > canvasRatio) {
                height.toFloat() / bitmap.height.toFloat()
            } else {
                width.toFloat() / bitmap.width.toFloat()
            }

            val zoom = when (motion) {
                MotionStyle.ZOOM_IN -> 1.0f + 0.14f * progress
                MotionStyle.ZOOM_OUT -> 1.14f - 0.14f * progress
                MotionStyle.PAN_LEFT, MotionStyle.PAN_RIGHT -> 1.12f
            }
            val drawW = bitmap.width * baseScale * zoom
            val drawH = bitmap.height * baseScale * zoom
            val excessX = (drawW - width) * 0.5f
            val panOffsetX = when (motion) {
                MotionStyle.PAN_LEFT -> excessX * (1f - 2f * progress)
                MotionStyle.PAN_RIGHT -> -excessX * (1f - 2f * progress)
                else -> 0f
            }
            val left = (width - drawW) * 0.5f + panOffsetX
            val top = (height - drawH) * 0.5f
            val dst = RectF(left, top, left + drawW, top + drawH)
            canvas.drawBitmap(bitmap, null, dst, bgPaint)
        } else {
            // Clean dark studio backdrop if scene has no photo yet
            val grad = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(
                        Color.rgb(21, 24, 34),
                        Color.rgb(34, 24, 16),
                        Color.rgb(13, 14, 18)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), grad)
        }

        // Cinematic dark gradient vignette
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vignettePaint)

        // Subtle channel watermark badge ("قناة خلف مشهد")
        if (showWatermark) {
            val badgeText = "قناة خلف مشهد"
            val textW = badgeTextPaint.measureText(badgeText)
            val padH = width * 0.032f
            val padV = height * 0.014f
            val topMargin = height * 0.042f
            val rightMargin = width * 0.045f
            val rect = RectF(
                width - rightMargin - textW - padH * 2f,
                topMargin,
                width - rightMargin,
                topMargin + badgeTextPaint.textSize + padV * 1.8f
            )
            canvas.drawRoundRect(rect, rect.height() * 0.5f, rect.height() * 0.5f, badgeBgPaint)
            val textY = rect.centerY() - (badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f
            canvas.drawText(badgeText, rect.centerX(), textY, badgeTextPaint)
        }

        // Burned-in RTL Arabic subtitle caption
        if (captionLayout != null) {
            val padH = width * 0.045f
            val padV = height * 0.018f
            val bottomMargin = height * 0.095f
            val boxW = captionLayout.width + padH * 2f
            val boxH = captionLayout.height + padV * 2f
            val left = (width - boxW) * 0.5f
            val top = height - bottomMargin - boxH
            val rect = RectF(left, top, left + boxW, top + boxH)
            canvas.drawRoundRect(rect, 22f, 22f, captionBgPaint)
            canvas.drawRoundRect(rect, 22f, 22f, captionBorderPaint)
            canvas.save()
            canvas.translate(left + padH, top + padV)
            captionLayout.draw(canvas)
            canvas.restore()
        }

        // Smooth fade-in / fade-out transition at scene boundaries
        val fadeAlpha = when {
            sceneIndex > 0 && progress < 0.08f -> ((1f - progress / 0.08f) * 180).roundToInt()
            sceneIndex < sceneCount - 1 && progress > 0.92f -> (((progress - 0.92f) / 0.08f) * 180).roundToInt()
            else -> 0
        }.coerceIn(0, 220)
        if (fadeAlpha > 0) {
            fadePaint.color = Color.argb(fadeAlpha, 10, 11, 16)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fadePaint)
        }
    }

    /**
     * Streams resampled 16-bit mono 44.1kHz PCM audio from each scene's TTS WAV file
     * into the AAC MediaCodec with silence padding so voice stays synchronized with scenes.
     */
    private class AudioFeedState(
        private val scenes: List<PreparedScene>,
        private val encoder: MediaCodec
    ) {
        private var currentSceneIdx = 0
        private var samplesFedInScene = 0L
        private var totalSamplesFed = 0L
        private var scenePcm: ShortArray? = null
        private var finished = false

        fun feedUpToTimeMs(targetMs: Long, drain: (Boolean) -> Unit) {
            if (finished) return
            val targetSamples = (targetMs * AUDIO_SAMPLE_RATE) / 1000L
            while (totalSamplesFed < targetSamples && !finished) {
                val inputIndex = encoder.dequeueInputBuffer(5_000L)
                if (inputIndex < 0) {
                    drain(false)
                    break
                }
                val buf = encoder.getInputBuffer(inputIndex) ?: break
                buf.clear()
                val maxShorts = buf.remaining() / 2
                val chunkShorts = min(maxShorts, 1024)
                var written = 0

                while (written < chunkShorts && currentSceneIdx < scenes.size) {
                    val sceneItem = scenes[currentSceneIdx]
                    val sceneTotalSamples = (sceneItem.durationMs * AUDIO_SAMPLE_RATE) / 1000L
                    if (scenePcm == null) {
                        scenePcm = loadResampledMonoPcm(sceneItem.wavInfo)
                    }
                    val pcm = scenePcm
                    if (samplesFedInScene >= sceneTotalSamples) {
                        currentSceneIdx++
                        samplesFedInScene = 0L
                        scenePcm = null
                        continue
                    }
                    val sample: Short = if (pcm != null && samplesFedInScene < pcm.size) {
                        pcm[samplesFedInScene.toInt()]
                    } else {
                        0
                    }
                    buf.putShort(sample)
                    samplesFedInScene++
                    written++
                }

                val ptsUs = (totalSamplesFed * 1_000_000L) / AUDIO_SAMPLE_RATE
                if (written == 0 || currentSceneIdx >= scenes.size) {
                    encoder.queueInputBuffer(
                        inputIndex,
                        0,
                        written * 2,
                        ptsUs,
                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                    )
                    finished = true
                    drain(true)
                } else {
                    encoder.queueInputBuffer(inputIndex, 0, written * 2, ptsUs, 0)
                    totalSamplesFed += written
                    drain(false)
                }
            }
        }

        fun finish(drain: (Boolean) -> Unit) {
            if (!finished) {
                val inputIndex = encoder.dequeueInputBuffer(10_000L)
                if (inputIndex >= 0) {
                    val ptsUs = (totalSamplesFed * 1_000_000L) / AUDIO_SAMPLE_RATE
                    encoder.queueInputBuffer(
                        inputIndex,
                        0,
                        0,
                        ptsUs,
                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                    )
                    finished = true
                }
            }
            drain(true)
        }

        private fun loadResampledMonoPcm(info: TtsWavInfo?): ShortArray? {
            if (info == null || !info.file.exists()) return null
            return try {
                val bytesPerSample = (info.bitsPerSample / 8).coerceAtLeast(1)
                val frameSize = bytesPerSample * info.channels
                val rawFrames = info.dataSize / frameSize
                if (rawFrames <= 0) return null

                val rawBytes = ByteArray(info.dataSize)
                RandomAccessFile(info.file, "r").use { raf ->
                    raf.seek(info.dataOffset)
                    raf.readFully(rawBytes)
                }

                val monoSrc = ShortArray(rawFrames)
                for (i in 0 until rawFrames) {
                    val offset = i * frameSize
                    val sample = if (bytesPerSample == 2) {
                        val lo = rawBytes[offset].toInt() and 0xFF
                        val hi = rawBytes[offset + 1].toInt()
                        ((hi shl 8) or lo).toShort()
                    } else {
                        ((rawBytes[offset].toInt() and 0xFF) - 128).shl(8).toShort()
                    }
                    monoSrc[i] = sample
                }

                if (info.sampleRate == AUDIO_SAMPLE_RATE) {
                    monoSrc
                } else {
                    val outLen = ((rawFrames.toLong() * AUDIO_SAMPLE_RATE) / info.sampleRate).toInt()
                        .coerceAtLeast(1)
                    val out = ShortArray(outLen)
                    val ratio = info.sampleRate.toDouble() / AUDIO_SAMPLE_RATE.toDouble()
                    for (i in 0 until outLen) {
                        val srcPos = i * ratio
                        val idx0 = srcPos.toInt().coerceIn(0, monoSrc.size - 1)
                        val idx1 = (idx0 + 1).coerceIn(0, monoSrc.size - 1)
                        val frac = srcPos - idx0
                        out[i] = (monoSrc[idx0] * (1.0 - frac) + monoSrc[idx1] * frac).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    out
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to read WAV PCM", e)
                null
            }
        }
    }
}
