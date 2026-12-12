package com.example.drishya.engine

import android.content.Context
import android.graphics.*
import android.media.*
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.drishya.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class ExportResult(
    val videoFile: File,
    val audioFile: File?,
    val srtFile: File
)

class VideoExportEngine(
    private val context: Context,
    private val visualEngine: VisualMediaEngine,
    private val audioEngine: AudioStudioEngine
) {

    private val exportsDir: File by lazy {
        File(context.filesDir, "exports").apply { mkdirs() }
    }

    fun buildSrtContent(project: DrishyaProject): String {
        val sb = StringBuilder()
        var cursorMs = 0L
        project.scenes.forEachIndexed { idx, scene ->
            val start = if (project.workflowType == WorkflowType.AUDIO_TO_VIDEO && scene.startMs > 0) scene.startMs else cursorMs
            val end = start + scene.durationMs
            sb.append("${idx + 1}\n")
            sb.append("${formatSrtTime(start)} --> ${formatSrtTime(end)}\n")
            sb.append("${scene.narrationText.trim()}\n\n")
            cursorMs = end
        }
        return sb.toString()
    }

    suspend fun exportSrtFile(project: DrishyaProject): File = withContext(Dispatchers.IO) {
        val safeName = sanitizeFilename(project.title)
        val srtFile = File(exportsDir, "${safeName}_${System.currentTimeMillis() % 10000}.srt")
        srtFile.writeText(buildSrtContent(project))
        srtFile
    }

    /**
     * Renders a crisp 1280x720 (16:9) PNG thumbnail matching selected style, colors, and typography.
     */
    suspend fun renderThumbnailPng(
        config: ThumbnailConfig,
        brandKit: BrandKit
    ): File = withContext(Dispatchers.IO) {
        val width = 1280
        val height = 720
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Background
        val bgBitmap = loadBitmapForExport(config.backgroundLocalPath, config.backgroundUrl)
        if (bgBitmap != null) {
            drawCenterCrop(canvas, bgBitmap, width, height)
            bgBitmap.recycle()
        } else {
            val grad = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                parseColorSafe(brandKit.primaryColorHex, Color.parseColor("#E0284F")),
                Color.parseColor("#14141F"),
                Shader.TileMode.CLAMP
            )
            val bgPaint = Paint().apply { shader = grad }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        }

        // 2. Style scrim overlay
        val scrimPaint = Paint()
        when (config.style) {
            ThumbnailStyle.BOLD -> {
                scrimPaint.shader = LinearGradient(
                    0f, height * 0.25f, 0f, height.toFloat(),
                    Color.TRANSPARENT, Color.argb(220, 10, 10, 16), Shader.TileMode.CLAMP
                )
            }
            ThumbnailStyle.DOCUMENTARY -> {
                scrimPaint.shader = LinearGradient(
                    0f, 0f, width.toFloat(), 0f,
                    Color.argb(215, 10, 12, 18), Color.argb(70, 10, 12, 18), Shader.TileMode.CLAMP
                )
            }
            ThumbnailStyle.CARTOON -> {
                scrimPaint.color = Color.argb(90, 20, 10, 40)
            }
            ThumbnailStyle.MINIMAL -> {
                scrimPaint.color = Color.argb(110, 0, 0, 0)
            }
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)

        // Accent border for Cartoon style
        if (config.style == ThumbnailStyle.CARTOON) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 22f
                color = parseColorSafe(config.accentColorHex, Color.YELLOW)
            }
            canvas.drawRoundRect(20f, 20f, width - 20f, height - 20f, 32f, 32f, borderPaint)
        }

        // 3. Optional badge pill
        val badge = config.badgeText.trim()
        if (badge.isNotBlank()) {
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = parseColorSafe(config.accentColorHex, Color.parseColor("#E0284F"))
            }
            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 40f
                typeface = Typeface.DEFAULT_BOLD
            }
            val tw = badgeTextPaint.measureText(badge)
            val rect = RectF(64f, 64f, 64f + tw + 64f, 138f)
            canvas.drawRoundRect(rect, 36f, 36f, badgePaint)
            canvas.drawText(badge, 96f, 114f, badgeTextPaint)
        }

        // 4. Headline Text with bold stroke + shadow
        val headline = config.headlineText.ifBlank { "DRISHYA STUDIO" }
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = parseColorSafe(config.textColorHex, Color.WHITE)
            textSize = when (config.style) {
                ThumbnailStyle.BOLD -> 106f
                ThumbnailStyle.CARTOON -> 98f
                ThumbnailStyle.DOCUMENTARY -> 86f
                ThumbnailStyle.MINIMAL -> 76f
            }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(18f, 4f, 8f, Color.BLACK)
        }
        val strokePaint = TextPaint(textPaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = if (config.style == ThumbnailStyle.MINIMAL) 4f else 14f
            color = Color.BLACK
        }

        val maxW = (width - 140)
        val strokeLayout = StaticLayout.Builder.obtain(headline, 0, headline.length, strokePaint, maxW)
            .setAlignment(if (config.style == ThumbnailStyle.DOCUMENTARY) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(3)
            .build()
        val fillLayout = StaticLayout.Builder.obtain(headline, 0, headline.length, textPaint, maxW)
            .setAlignment(if (config.style == ThumbnailStyle.DOCUMENTARY) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(3)
            .build()

        val textY = when (config.style) {
            ThumbnailStyle.DOCUMENTARY -> (height - fillLayout.height) / 2f
            else -> height - fillLayout.height - 84f
        }
        canvas.save()
        canvas.translate(70f, textY)
        strokeLayout.draw(canvas)
        fillLayout.draw(canvas)
        canvas.restore()

        val outFile = File(exportsDir, "thumbnail_${System.currentTimeMillis() % 100000}.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bitmap.recycle()
        outFile
    }

    /**
     * Exports a real playable MP4 (H.264 video + mixed audio WAV/M4A) + standalone audio + SRT subtitles.
     */
    suspend fun exportVideoProject(
        project: DrishyaProject,
        brandKit: BrandKit,
        highQuality1080p: Boolean = false,
        onProgress: (Float, String) -> Unit
    ): ExportResult = withContext(Dispatchers.IO) {
        val safeName = sanitizeFilename(project.title)
        val stamp = System.currentTimeMillis() % 100000
        val mp4File = File(exportsDir, "${safeName}_$stamp.mp4")
        val srtFile = File(exportsDir, "${safeName}_$stamp.srt").apply {
            writeText(buildSrtContent(project))
        }

        // 1. Pre-load scene bitmaps
        onProgress(0.05f, "Preparing visuals...")
        val bitmaps = project.scenes.map { scene ->
            loadBitmapForExport(scene.visualLocalPath, scene.visualUrl)
        }

        // 2. Mix audio track (narration + music with ducking + SFX) -> WAV
        onProgress(0.14f, "Mixing narration, music & SFX...")
        val mixedWavFile = mixProjectAudioToWav(project, safeName, stamp)

        // 3. Encode H.264 video via MediaCodec Surface + MediaMuxer
        val (vidW, vidH) = if (project.orientation == VideoOrientation.PORTRAIT_9_16) {
            if (highQuality1080p) 1080 to 1920 else 720 to 1280
        } else {
            if (highQuality1080p) 1920 to 1080 else 1280 to 720
        }
        val fps = 24
        val totalMs = project.totalDurationMs.coerceIn(2000L, 120_000L) // Keep encoding responsive on mobile
        val totalFrames = ((totalMs / 1000.0) * fps).toInt().coerceAtLeast(24)

        val muxer = MediaMuxer(mp4File.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var inputSurface: android.view.Surface? = null

        try {
            val vFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, vidW, vidH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, if (highQuality1080p) 6_000_000 else 3_200_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }
            videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(vFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
            inputSurface = videoEncoder.createInputSurface()
            videoEncoder.start()

            // Optional AAC audio encoder track
            val pcmData = if (mixedWavFile != null && mixedWavFile.length() > 44) {
                mixedWavFile.readBytes().copyOfRange(44, mixedWavFile.length().toInt())
            } else null

            var audioTrackIdx = -1
            var videoTrackIdx = -1
            var muxerStarted = false

            if (pcmData != null) {
                val aFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, 22050, 1).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, 96000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
                }
                audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                    configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    start()
                }
            }

            val vInfo = MediaCodec.BufferInfo()
            val aInfo = MediaCodec.BufferInfo()
            var audioBytePos = 0
            var audioEosSent = (audioEncoder == null)
            var audioEosDone = (audioEncoder == null)
            var audioPtsUs = 0L

            for (frameIdx in 0 until totalFrames) {
                if (!coroutineContext.isActive) throw Exception("Export cancelled")
                val timeMs = (frameIdx * 1000L) / fps
                val canvas = inputSurface.lockCanvas(null)
                try {
                    drawProjectFrame(canvas, vidW, vidH, project, bitmaps, brandKit, timeMs)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                // Drain video encoder
                var draining = true
                while (draining) {
                    val outIdx = videoEncoder.dequeueOutputBuffer(vInfo, 5000)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> draining = false
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            videoTrackIdx = muxer.addTrack(videoEncoder.outputFormat)
                            if (audioEncoder == null || audioTrackIdx >= 0) {
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val encoded = videoEncoder.getOutputBuffer(outIdx)
                            if (encoded != null && vInfo.size > 0 && muxerStarted &&
                                (vInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                encoded.position(vInfo.offset)
                                encoded.limit(vInfo.offset + vInfo.size)
                                vInfo.presentationTimeUs = (frameIdx * 1_000_000L) / fps
                                muxer.writeSampleData(videoTrackIdx, encoded, vInfo)
                            }
                            videoEncoder.releaseOutputBuffer(outIdx, false)
                        }
                    }
                }

                // Interleave audio encoding
                if (audioEncoder != null && pcmData != null && !audioEosDone) {
                    val inIdx = audioEncoder.dequeueInputBuffer(2000)
                    if (inIdx >= 0 && !audioEosSent) {
                        val inBuf = audioEncoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val remaining = pcmData.size - audioBytePos
                            if (remaining <= 0) {
                                audioEncoder.queueInputBuffer(inIdx, 0, 0, audioPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                audioEosSent = true
                            } else {
                                val chunk = min(remaining, min(inBuf.remaining(), 4096))
                                inBuf.put(pcmData, audioBytePos, chunk)
                                audioEncoder.queueInputBuffer(inIdx, 0, chunk, audioPtsUs, 0)
                                audioBytePos += chunk
                                audioPtsUs += ((chunk / 2) * 1_000_000L) / 22050L
                            }
                        }
                    }
                    while (true) {
                        val aOutIdx = audioEncoder.dequeueOutputBuffer(aInfo, 0)
                        when {
                            aOutIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                            aOutIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                audioTrackIdx = muxer.addTrack(audioEncoder.outputFormat)
                                if (videoTrackIdx >= 0 && !muxerStarted) {
                                    muxer.start()
                                    muxerStarted = true
                                }
                            }
                            aOutIdx >= 0 -> {
                                val buf = audioEncoder.getOutputBuffer(aOutIdx)
                                if (buf != null && aInfo.size > 0 && muxerStarted &&
                                    (aInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                                ) {
                                    buf.position(aInfo.offset)
                                    buf.limit(aInfo.offset + aInfo.size)
                                    muxer.writeSampleData(audioTrackIdx, buf, aInfo)
                                }
                                audioEncoder.releaseOutputBuffer(aOutIdx, false)
                                if ((aInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    audioEosDone = true
                                    break
                                }
                            }
                        }
                    }
                }

                if (frameIdx % 6 == 0) {
                    val p = 0.18f + 0.78f * (frameIdx.toFloat() / totalFrames.toFloat())
                    onProgress(p, "Rendering video ${((p) * 100).toInt()}%...")
                }
            }

            // Signal EOS for video
            videoEncoder.signalEndOfInputStream()
            while (true) {
                val outIdx = videoEncoder.dequeueOutputBuffer(vInfo, 10_000)
                if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) break
                if (outIdx >= 0) {
                    val encoded = videoEncoder.getOutputBuffer(outIdx)
                    if (encoded != null && vInfo.size > 0 && muxerStarted &&
                        (vInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                    ) {
                        encoded.position(vInfo.offset)
                        encoded.limit(vInfo.offset + vInfo.size)
                        muxer.writeSampleData(videoTrackIdx, encoded, vInfo)
                    }
                    videoEncoder.releaseOutputBuffer(outIdx, false)
                    if ((vInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }

            if (muxerStarted) muxer.stop()
            onProgress(1.0f, "Export complete!")
            ExportResult(videoFile = mp4File, audioFile = mixedWavFile, srtFile = srtFile)
        } finally {
            bitmaps.forEach { it?.recycle() }
            runCatching { inputSurface?.release() }
            runCatching { videoEncoder?.stop(); videoEncoder?.release() }
            runCatching { audioEncoder?.stop(); audioEncoder?.release() }
            runCatching { muxer.release() }
        }
    }

    private fun drawProjectFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        project: DrishyaProject,
        bitmaps: List<Bitmap?>,
        brandKit: BrandKit,
        timeMs: Long
    ) {
        // Locate active scene
        var elapsed = 0L
        var activeIdx = 0
        var localMs = 0L
        for (i in project.scenes.indices) {
            val dur = project.scenes[i].durationMs.coerceAtLeast(1000L)
            if (timeMs < elapsed + dur || i == project.scenes.lastIndex) {
                activeIdx = i
                localMs = (timeMs - elapsed).coerceIn(0L, dur)
                break
            }
            elapsed += dur
        }
        val scene = project.scenes.getOrNull(activeIdx) ?: return
        val progress = (localMs.toFloat() / scene.durationMs.coerceAtLeast(1000L)).coerceIn(0f, 1f)

        // Background gradient or bitmap with Ken Burns zoom
        val bmp = bitmaps.getOrNull(activeIdx)
        if (bmp != null) {
            val scale = if (scene.kenBurnsEnabled) 1.0f + 0.08f * progress else 1.0f
            canvas.save()
            canvas.scale(scale, scale, width / 2f, height / 2f)
            drawCenterCrop(canvas, bmp, width, height)
            canvas.restore()
        } else {
            val paint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    parseColorSafe(scene.gradientHex1, Color.parseColor("#1B1B28")),
                    parseColorSafe(scene.gradientHex2, Color.parseColor("#E0284F")),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        }

        // Transition fade in/out
        if (scene.transition == TransitionType.FADE && localMs < 350L) {
            val alpha = ((1f - localMs / 350f) * 200).toInt().coerceIn(0, 200)
            canvas.drawColor(Color.argb(alpha, 0, 0, 0))
        }

        // Film grain for Documentary
        if (project.filmGrainEnabled || project.template.enableFilmGrain) {
            val grainPaint = Paint().apply { color = Color.argb(24, 255, 255, 255) }
            val step = 48
            for (y in 0 until height step step) {
                for (x in 0 until width step step) {
                    if (((x * 31 + y * 17 + timeMs.toInt()) and 7) == 0) {
                        canvas.drawRect(x.toFloat(), y.toFloat(), x + 6f, y + 6f, grainPaint)
                    }
                }
            }
        }

        // Bottom cinematic gradient for caption readability
        val bottomGrad = Paint().apply {
            shader = LinearGradient(
                0f, height * 0.55f, 0f, height.toFloat(),
                Color.TRANSPARENT, Color.argb(200, 8, 8, 14), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, height * 0.55f, width.toFloat(), height.toFloat(), bottomGrad)

        // Optional Fact badge / Text overlay
        if (scene.textOverlay.isNotBlank()) {
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0284F") }
            val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = width * 0.042f
                typeface = Typeface.DEFAULT_BOLD
            }
            val tw = txtPaint.measureText(scene.textOverlay)
            val rect = RectF(44f, 64f, 44f + tw + 48f, 64f + width * 0.085f)
            canvas.drawRoundRect(rect, 32f, 32f, pillPaint)
            canvas.drawText(scene.textOverlay, 68f, 64f + width * 0.058f, txtPaint)
        }

        // Watermark
        if (project.watermarkEnabled && brandKit.watermarkEnabled) {
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(170, 255, 255, 255)
                textSize = width * 0.032f
                typeface = Typeface.DEFAULT_BOLD
            }
            canvas.drawText("DRISHYA", width - wmPaint.measureText("DRISHYA") - 36f, 84f, wmPaint)
        }

        // Word-by-word Caption rendering
        drawAnimatedCaptions(canvas, width, height, project, scene.narrationText, progress)
    }

    private fun drawAnimatedCaptions(
        canvas: Canvas,
        width: Int,
        height: Int,
        project: DrishyaProject,
        text: String,
        progress: Float
    ) {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return
        val activeWordIdx = (progress * words.size).toInt().coerceIn(0, words.lastIndex)
        // Show window of 6 words around active word
        val chunkStart = (activeWordIdx / 6) * 6
        val windowWords = words.subList(chunkStart, min(words.size, chunkStart + 6))
        val localActive = activeWordIdx - chunkStart

        val baseSize = (width * (project.captionSizeSp / 420f)).coerceIn(28f, 92f)
        val normalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = parseColorSafe(project.captionColorHex, Color.WHITE)
            textSize = baseSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(12f, 0f, 4f, Color.BLACK)
        }
        val activePaint = Paint(normalPaint).apply {
            color = if (project.highlightSpokenWords) {
                parseColorSafe(project.captionHighlightHex, Color.parseColor("#FFD60A"))
            } else normalPaint.color
            textSize = if (project.captionStyle == CaptionStyle.HORMOZI_BOLD) baseSize * 1.12f else baseSize
        }

        val fullLine = windowWords.joinToString(" ")
        val totalW = normalPaint.measureText(fullLine).coerceAtMost(width * 0.88f)
        val centerY = height * project.captionPositionY.coerceIn(0.2f, 0.88f)

        if (project.captionStyle == CaptionStyle.BOXED) {
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 12, 12, 18) }
            canvas.drawRoundRect(
                (width - totalW) / 2f - 28f,
                centerY - baseSize - 16f,
                (width + totalW) / 2f + 28f,
                centerY + 26f,
                20f, 20f, boxPaint
            )
        }

        var drawX = ((width - totalW) / 2f).coerceAtLeast(32f)
        val spaceW = normalPaint.measureText(" ")
        windowWords.forEachIndexed { idx, w ->
            val p = if (idx == localActive && project.highlightSpokenWords) activePaint else normalPaint
            val wordW = p.measureText(w)
            if (idx == localActive && project.highlightSpokenWords && project.captionStyle == CaptionStyle.KARAOKE) {
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0284F") }
                canvas.drawRoundRect(drawX - 10f, centerY - baseSize + 4f, drawX + wordW + 10f, centerY + 14f, 14f, 14f, pillPaint)
                canvas.drawText(w, drawX, centerY, normalPaint)
            } else {
                canvas.drawText(w, drawX, centerY, p)
            }
            drawX += wordW + spaceW
        }
    }

    private suspend fun mixProjectAudioToWav(
        project: DrishyaProject,
        safeName: String,
        stamp: Long
    ): File? = withContext(Dispatchers.IO) {
        val sampleRate = 22050
        val totalMs = project.totalDurationMs.coerceIn(2000L, 120_000L)
        val totalSamples = ((totalMs / 1000.0) * sampleRate).toInt().coerceAtLeast(sampleRate)
        val mix = FloatArray(totalSamples)

        // 1. Layer background music if enabled
        if (project.freeMusicEnabled && project.musicTrackId != "none") {
            val musicFile = audioEngine.getOrSynthesizeMusicTrack(project.musicTrackId)
            val musicSamples = musicFile?.let { readWavPcmSamplesResampled(it, sampleRate) }
            if (musicSamples != null && musicSamples.isNotEmpty()) {
                val duckFactor = if (project.autoDucking) 0.35f else 1.0f
                val vol = project.musicVolume * duckFactor
                for (i in 0 until totalSamples) {
                    mix[i] += musicSamples[i % musicSamples.size] * vol
                }
            }
        }

        // 2. Layer voice narration per scene (WAV TTS cache)
        var cursorSamples = 0
        for (scene in project.scenes) {
            val sceneSamples = ((scene.durationMs / 1000.0) * sampleRate).toInt()
            val wavPath = scene.audioLocalPath
            if (!wavPath.isNullOrBlank() && wavPath.endsWith(".wav", true)) {
                val voiceSamples = readWavPcmSamplesResampled(File(wavPath), sampleRate)
                if (voiceSamples != null) {
                    val len = min(voiceSamples.size, totalSamples - cursorSamples)
                    for (j in 0 until len) {
                        mix[cursorSamples + j] += voiceSamples[j] * 0.92f
                    }
                }
            }
            // 3. Layer transition SFX on scene start
            if (project.soundEffectsEnabled && scene.sfxType != SfxType.NONE) {
                val sfxFile = audioEngine.getOrSynthesizeSfx(scene.sfxType)
                val sfxSamples = sfxFile?.let { readWavPcmSamplesResampled(it, sampleRate) }
                if (sfxSamples != null) {
                    val len = min(sfxSamples.size, totalSamples - cursorSamples)
                    for (j in 0 until len) {
                        mix[cursorSamples + j] += sfxSamples[j] * 0.45f
                    }
                }
            }
            cursorSamples = min(totalSamples, cursorSamples + sceneSamples)
        }

        val outFile = File(exportsDir, "${safeName}_${stamp}_audio.wav")
        val dataBytes = totalSamples * 2
        val buf = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray())
        buf.putInt(36 + dataBytes)
        buf.put("WAVE".toByteArray())
        buf.put("fmt ".toByteArray())
        buf.putInt(16)
        buf.putShort(1)
        buf.putShort(1)
        buf.putInt(sampleRate)
        buf.putInt(sampleRate * 2)
        buf.putShort(2)
        buf.putShort(16)
        buf.put("data".toByteArray())
        buf.putInt(dataBytes)
        for (f in mix) {
            val clamped = (f * 32767f).toInt().coerceIn(-32767, 32767)
            buf.putShort(clamped.toShort())
        }
        outFile.writeBytes(buf.array())
        outFile
    }

    private fun readWavPcmSamplesResampled(file: File, targetRate: Int): FloatArray? {
        if (!file.exists() || file.length() <= 44) return null
        return runCatching {
            val bytes = file.readBytes()
            val hdr = ByteBuffer.wrap(bytes, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
            val srcRate = hdr.getInt(24).coerceAtLeast(8000)
            val sampleCount = (bytes.size - 44) / 2
            val srcBuf = ByteBuffer.wrap(bytes, 44, sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
            val srcFloats = FloatArray(sampleCount) { srcBuf.short / 32768f }
            if (srcRate == targetRate) return@runCatching srcFloats
            val outLen = ((sampleCount.toLong() * targetRate) / srcRate).toInt().coerceAtLeast(1)
            FloatArray(outLen) { idx ->
                val srcIdx = ((idx.toLong() * srcRate) / targetRate).toInt().coerceIn(0, sampleCount - 1)
                srcFloats[srcIdx]
            }
        }.getOrNull()
    }

    private suspend fun loadBitmapForExport(localPath: String?, url: String?): Bitmap? {
        if (!localPath.isNullOrBlank()) {
            val file = File(localPath)
            if (file.exists()) {
                return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            }
            if (localPath.startsWith("content://")) {
                return runCatching {
                    context.contentResolver.openInputStream(Uri.parse(localPath))?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }.getOrNull()
            }
        }
        if (!url.isNullOrBlank()) {
            val cached = visualEngine.downloadAndCacheImage(url)
            if (cached != null) {
                return runCatching { BitmapFactory.decodeFile(cached.absolutePath) }.getOrNull()
            }
        }
        return null
    }

    private fun drawCenterCrop(canvas: Canvas, bmp: Bitmap, dstW: Int, dstH: Int) {
        val scale = max(dstW.toFloat() / bmp.width, dstH.toFloat() / bmp.height)
        val drawW = bmp.width * scale
        val drawH = bmp.height * scale
        val left = (dstW - drawW) / 2f
        val top = (dstH - drawH) / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun parseColorSafe(hex: String, fallback: Int): Int =
        runCatching { Color.parseColor(hex) }.getOrDefault(fallback)

    private fun sanitizeFilename(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "drishya_video" }

    private fun formatSrtTime(ms: Long): String {
        val totalSec = ms / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        val millis = ms % 1000
        return "%02d:%02d:%02d,%03d".format(h, m, s, millis)
    }
}
