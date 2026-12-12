package com.example.drishya.engine

import android.content.Context
import android.media.*
import android.net.Uri
import android.os.Build
import com.example.drishya.model.SfxType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.*

data class ImportedAudioInfo(
    val localAudioFile: File,
    val displayName: String,
    val durationMs: Long,
    val mimeType: String,
    val waveformBars: List<Float>
)

class AudioStudioEngine(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var mediaPlayer: MediaPlayer? = null

    private val audioDir: File by lazy {
        File(context.filesDir, "audio_studio").apply { mkdirs() }
    }
    private val synthDir: File by lazy {
        File(context.filesDir, "synth_library").apply { mkdirs() }
    }

    fun startRecording(): File {
        stopPlayback()
        val outFile = File(audioDir, "rec_${UUID.randomUUID().toString().take(8)}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44100)
            setAudioEncodingBitRate(128000)
            setOutputFile(outFile.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        recordingFile = outFile
        return outFile
    }

    fun getRecordingAmplitudeNormalized(): Float {
        val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        return (amp / 24000f).coerceIn(0.08f, 1.0f)
    }

    fun stopRecording(): File? {
        val mr = recorder
        val file = recordingFile
        recorder = null
        recordingFile = null
        runCatching {
            mr?.stop()
            mr?.release()
        }
        return file?.takeIf { it.exists() && it.length() > 0 }
    }

    fun playAudioFile(path: String, onCompleted: () -> Unit = {}) {
        stopPlayback()
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener { onCompleted() }
                prepare()
                start()
            }
            mediaPlayer = mp
        }
    }

    fun stopPlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    fun getMediaDurationMs(file: File): Long {
        val mmr = MediaMetadataRetriever()
        return runCatching {
            mmr.setDataSource(file.absolutePath)
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
        }.getOrDefault(5000L).also {
            runCatching { mmr.release() }
        }
    }

    suspend fun importAudioOrExtractFromVideo(uri: Uri, displayName: String): ImportedAudioInfo =
        withContext(Dispatchers.IO) {
            val mime = context.contentResolver.getType(uri) ?: "audio/mpeg"
            val ext = when {
                mime.contains("video") -> "mp4"
                mime.contains("wav") -> "wav"
                mime.contains("ogg") -> "ogg"
                mime.contains("m4a") || mime.contains("mp4") -> "m4a"
                mime.contains("aac") -> "aac"
                else -> "mp3"
            }
            val rawCopy = File(audioDir, "import_${UUID.randomUUID().toString().take(8)}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(rawCopy).use { output -> input.copyTo(output) }
            } ?: throw Exception("Unable to read selected file.")

            val finalAudioFile: File
            val finalMime: String
            if (mime.startsWith("video/") || displayName.endsWith(".mp4", true) ||
                displayName.endsWith(".mov", true) || displayName.endsWith(".webm", true)
            ) {
                val extracted = File(audioDir, "extracted_${UUID.randomUUID().toString().take(8)}.m4a")
                val ok = extractAudioTrackFromVideo(rawCopy, extracted)
                if (ok && extracted.exists() && extracted.length() > 512) {
                    rawCopy.delete()
                    finalAudioFile = extracted
                    finalMime = "audio/mp4"
                } else {
                    finalAudioFile = rawCopy
                    finalMime = "audio/mp4"
                }
            } else {
                finalAudioFile = rawCopy
                finalMime = if (mime.startsWith("audio/")) mime else "audio/mpeg"
            }

            val durationMs = getMediaDurationMs(finalAudioFile)
            val bars = computeWaveformPreview(finalAudioFile, 44)
            ImportedAudioInfo(
                localAudioFile = finalAudioFile,
                displayName = displayName,
                durationMs = durationMs,
                mimeType = finalMime,
                waveformBars = bars
            )
        }

    private fun extractAudioTrackFromVideo(videoFile: File, outAudioFile: File): Boolean {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            extractor.setDataSource(videoFile.absolutePath)
            var audioTrackIdx = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIdx < 0 || audioFormat == null) return false
            extractor.selectTrack(audioTrackIdx)
            muxer = MediaMuxer(outAudioFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val buffer = ByteBuffer.allocate(256 * 1024)
            val bufferInfo = MediaCodec.BufferInfo()
            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) break
                bufferInfo.presentationTimeUs = extractor.sampleTime
                @Suppress("DEPRECATION")
                bufferInfo.flags = extractor.sampleFlags
                muxer.writeSampleData(muxTrack, buffer, bufferInfo)
                extractor.advance()
            }
            muxer.stop()
            true
        } catch (_: Exception) {
            false
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    fun computeWaveformPreview(file: File, barCount: Int = 44): List<Float> {
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.size < barCount * 4) return List(barCount) { 0.35f }
            val step = (bytes.size / barCount).coerceAtLeast(1)
            val rawBars = List(barCount) { idx ->
                val start = idx * step
                val end = minOf(start + minOf(step, 512), bytes.size)
                var sum = 0.0
                for (i in start until end) {
                    sum += abs(bytes[i].toInt())
                }
                (sum / maxOf(1, end - start)).toFloat()
            }
            val maxVal = rawBars.maxOrNull()?.coerceAtLeast(1f) ?: 1f
            rawBars.map { (it / maxVal).coerceIn(0.15f, 1.0f) }
        }.getOrElse {
            List(barCount) { i -> 0.25f + 0.65f * abs(sin(i * 0.45f)) }
        }
    }

    /**
     * Synthesizes a clean royalty-free CC0 musical background loop as a local WAV file.
     */
    suspend fun getOrSynthesizeMusicTrack(trackId: String): File? = withContext(Dispatchers.IO) {
        if (trackId == "none") return@withContext null
        val outFile = File(synthDir, "music_$trackId.wav")
        if (outFile.exists() && outFile.length() > 4096) return@withContext outFile

        val sampleRate = 22050
        val durationSec = 12
        val totalSamples = sampleRate * durationSec
        val pcm = ShortArray(totalSamples)

        // Musical chord progressions per mood
        val chords: List<DoubleArray> = when (trackId) {
            "cinematic_deep" -> listOf(
                doubleArrayOf(130.81, 196.00, 246.94),
                doubleArrayOf(110.00, 164.81, 220.00),
                doubleArrayOf(146.83, 220.00, 261.63),
                doubleArrayOf(98.00, 146.83, 196.00)
            )
            "playful_bounce", "curious_plucks" -> listOf(
                doubleArrayOf(261.63, 329.63, 392.00),
                doubleArrayOf(293.66, 369.99, 440.00),
                doubleArrayOf(220.00, 261.63, 329.63),
                doubleArrayOf(196.00, 246.94, 293.66)
            )
            "inspiring_rise", "upbeat_promo" -> listOf(
                doubleArrayOf(174.61, 220.00, 261.63),
                doubleArrayOf(196.00, 246.94, 293.66),
                doubleArrayOf(220.00, 261.63, 329.63),
                doubleArrayOf(261.63, 329.63, 392.00)
            )
            else -> listOf(
                doubleArrayOf(164.81, 246.94, 329.63),
                doubleArrayOf(146.83, 220.00, 293.66),
                doubleArrayOf(130.81, 196.00, 261.63),
                doubleArrayOf(146.83, 220.00, 293.66)
            )
        }

        val samplesPerChord = totalSamples / chords.size
        val pulseFreq = when (trackId) {
            "playful_bounce", "upbeat_promo" -> 4.0
            "curious_plucks", "news_bed", "modern_pulse" -> 3.0
            else -> 1.5
        }

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val chordIdx = (i / samplesPerChord).coerceIn(0, chords.lastIndex)
            val localPos = (i % samplesPerChord).toDouble() / samplesPerChord
            val chordEnv = sin(localPos * PI).coerceIn(0.15, 1.0)
            val pulse = 0.72 + 0.28 * sin(2.0 * PI * pulseFreq * t)

            var sample = 0.0
            val freqs = chords[chordIdx]
            for (f in freqs) {
                sample += sin(2.0 * PI * f * t) * 0.22
                sample += sin(2.0 * PI * f * 2.0 * t) * 0.05
            }
            // Gentle loop crossfade at edges
            val edgeEnv = when {
                i < 2000 -> i / 2000.0
                i > totalSamples - 2000 -> (totalSamples - i) / 2000.0
                else -> 1.0
            }
            val finalVal = (sample * chordEnv * pulse * edgeEnv * 22000.0).toInt().coerceIn(-32767, 32767)
            pcm[i] = finalVal.toShort()
        }

        writeShortsToWav(pcm, sampleRate, outFile)
        outFile
    }

    /**
     * Synthesizes crisp sound effects (whoosh, pop, chime, impact, click, riser) locally as WAV.
     */
    suspend fun getOrSynthesizeSfx(type: SfxType): File? = withContext(Dispatchers.IO) {
        if (type == SfxType.NONE) return@withContext null
        val outFile = File(synthDir, "sfx_${type.key}.wav")
        if (outFile.exists() && outFile.length() > 256) return@withContext outFile

        val sampleRate = 22050
        val durationMs = when (type) {
            SfxType.POP, SfxType.CLICK -> 160
            SfxType.WHOOSH, SfxType.IMPACT -> 420
            SfxType.CHIME, SfxType.RISER -> 600
            SfxType.NONE -> 0
        }
        val count = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(count)
        var rng = 1234567L

        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / count
            val v = when (type) {
                SfxType.WHOOSH -> {
                    rng = (rng * 1103515245L + 12345L) and 0x7fffffffL
                    val noise = ((rng.toDouble() / 0x7fffffffL) * 2.0 - 1.0)
                    val env = sin(progress * PI)
                    noise * env * 0.55 + sin(2 * PI * (180 + 420 * env) * t) * env * 0.25
                }
                SfxType.POP -> {
                    val env = (1.0 - progress).pow(2.0)
                    sin(2 * PI * (600.0 - 420.0 * progress) * t) * env * 0.8
                }
                SfxType.CHIME -> {
                    val env = exp(-4.0 * progress)
                    (sin(2 * PI * 880.0 * t) * 0.5 + sin(2 * PI * 1318.5 * t) * 0.35) * env
                }
                SfxType.IMPACT -> {
                    val env = exp(-5.5 * progress)
                    sin(2 * PI * (130.0 - 80.0 * progress) * t) * env * 0.9
                }
                SfxType.CLICK -> {
                    val env = exp(-12.0 * progress)
                    sin(2 * PI * 1500.0 * t) * env * 0.7
                }
                SfxType.RISER -> {
                    val env = progress.pow(1.4) * (1.0 - maxOf(0.0, (progress - 0.9) * 10.0))
                    sin(2 * PI * (220.0 + 720.0 * progress * progress) * t) * env * 0.6
                }
                SfxType.NONE -> 0.0
            }
            pcm[i] = (v * 26000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        writeShortsToWav(pcm, sampleRate, outFile)
        outFile
    }

    private fun writeShortsToWav(samples: ShortArray, sampleRate: Int, outFile: File) {
        val dataBytes = samples.size * 2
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
        for (s in samples) buf.putShort(s)
        outFile.writeBytes(buf.array())
    }
}
