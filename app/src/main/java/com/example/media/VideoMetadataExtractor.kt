package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

data class ImportedVideoInfo(
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val fileSizeBytes: Long,
    val mimeType: String,
    val hasAudio: Boolean,
    val audioCodec: String,
    val audioSampleRateHz: Int,
    val audioChannels: Int
)

class VideoMetadataExtractor(private val context: Context) {

    suspend fun extractMetadata(uri: Uri): Result<ImportedVideoInfo> = withContext(Dispatchers.IO) {
        runCatching {
            var displayName = "Imported Video"
            var fileSizeBytes = 0L
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) fileSizeBytes = cursor.getLong(sizeIdx)
                }
            }

            val mimeType = context.contentResolver.getType(uri) ?: "video/mp4"
            val retriever = MediaMetadataRetriever()
            var durationMs = 0L
            var width = 0
            var height = 0
            var rotation = 0
            var retrieverHasAudio = false

            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
                )?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
                )?.toIntOrNull() ?: 0
                rotation = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION
                )?.toIntOrNull() ?: 0
                retrieverHasAudio = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO
                ).equals("yes", ignoreCase = true)
            } finally {
                runCatching { retriever.release() }
            }

            var hasAudio = retrieverHasAudio
            var audioCodec = if (hasAudio) "audio/aac" else "None"
            var audioSampleRateHz = 0
            var audioChannels = 0

            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val trackMime = format.getString(MediaFormat.KEY_MIME) ?: continue
                    if (trackMime.startsWith("audio/")) {
                        hasAudio = true
                        audioCodec = trackMime
                        if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            audioSampleRateHz = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            audioChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        break
                    }
                }
            } catch (_: Exception) {
                // Keep retriever metadata if extractor fails on a non-standard container
            } finally {
                runCatching { extractor.release() }
            }

            require(durationMs > 0L) { "Unable to read video duration. Please pick another video." }

            ImportedVideoInfo(
                uri = uri,
                displayName = displayName,
                durationMs = durationMs,
                width = width,
                height = height,
                rotationDegrees = rotation,
                fileSizeBytes = fileSizeBytes,
                mimeType = mimeType,
                hasAudio = hasAudio,
                audioCodec = audioCodec,
                audioSampleRateHz = audioSampleRateHz,
                audioChannels = audioChannels
            )
        }
    }

    /**
     * Extracts real evenly-spaced frame thumbnails across the video for the interactive timeline.
     */
    suspend fun extractFilmstrip(
        uri: Uri,
        durationMs: Long,
        frameCount: Int = 10
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        if (durationMs <= 0L || frameCount <= 0) return@withContext emptyList()
        val frames = mutableListOf<Bitmap>()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val stepMs = max(1L, durationMs / frameCount)
            for (i in 0 until frameCount) {
                val timeUs = min(durationMs - 1L, i * stepMs + stepMs / 2L) * 1000L
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        160,
                        160
                    )
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?.let { raw ->
                            Bitmap.createScaledBitmap(raw, 120, 120, true).also {
                                if (it !== raw) raw.recycle()
                            }
                        }
                }
                if (bmp != null) frames.add(bmp)
            }
        } catch (_: Exception) {
            // Return whatever frames succeeded
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    /**
     * Extracts real audio track energy buckets across the video duration using MediaExtractor.
     * Returns an empty list if the video contains no audio track.
     */
    suspend fun extractAudioWaveform(
        uri: Uri,
        durationMs: Long,
        binCount: Int = 48
    ): List<Float> = withContext(Dispatchers.IO) {
        if (durationMs <= 0L || binCount <= 0) return@withContext emptyList()
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    break
                }
            }
            if (audioTrackIndex == -1) return@withContext emptyList()

            extractor.selectTrack(audioTrackIndex)
            val sums = DoubleArray(binCount)
            val counts = IntArray(binCount)
            val durationUs = max(1L, durationMs * 1000L)

            var samplesRead = 0
            while (samplesRead < 4000) {
                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs < 0L) break
                val sampleSize = extractor.sampleSize
                if (sampleSize > 0) {
                    val bin = (((sampleTimeUs.toDouble() / durationUs.toDouble()) * binCount).toInt())
                        .coerceIn(0, binCount - 1)
                    sums[bin] += sampleSize.toDouble()
                    counts[bin]++
                }
                if (!extractor.advance()) break
                samplesRead++
            }

            val averages = DoubleArray(binCount) { idx ->
                if (counts[idx] > 0) sums[idx] / counts[idx] else 0.0
            }
            val maxVal = averages.maxOrNull()?.takeIf { it > 0.0 } ?: return@withContext emptyList()
            val minVal = averages.filter { it > 0.0 }.minOrNull() ?: 0.0
            val range = max(1.0, maxVal - minVal)

            averages.map { value ->
                if (value <= 0.0) 0.12f
                else (0.18f + 0.82f * ((value - minVal) / range).toFloat()).coerceIn(0.12f, 1.0f)
            }
        } catch (_: Exception) {
            emptyList()
        } finally {
            runCatching { extractor.release() }
        }
    }

    /**
     * Verifies whether a local MP4 file contains an audio track and reads its real audio codec stats.
     */
    fun inspectAudioTrack(filePath: String): AudioTrackInspection {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(filePath)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    } else 0
                    val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    } else 0
                    return AudioTrackInspection(
                        hasAudio = true,
                        codec = mime,
                        sampleRateHz = sampleRate,
                        channels = channels
                    )
                }
            }
            AudioTrackInspection(hasAudio = false, codec = "None", sampleRateHz = 0, channels = 0)
        } catch (_: Exception) {
            AudioTrackInspection(hasAudio = false, codec = "Unknown", sampleRateHz = 0, channels = 0)
        } finally {
            runCatching { extractor.release() }
        }
    }
}

data class AudioTrackInspection(
    val hasAudio: Boolean,
    val codec: String,
    val sampleRateHz: Int,
    val channels: Int
)
