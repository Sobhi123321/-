package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.example.data.local.StickerEntity
import com.example.data.local.StickerFileStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min

data class ProcessingProgress(
    val stage: String,
    val fraction: Float
)

/**
 * End-to-end offline processor that converts a user-trimmed video clip into:
 * 1) A synchronized 512x512 MP4 Sound Sticker with the original audio track strictly preserved
 *    (via Media3 Transformer with MediaExtractor+MediaMuxer fallback).
 * 2) A WhatsApp-compliant 512x512 Animated WebP (<= 500 KB) for official WhatsApp pack export.
 * 3) A static 512x512 PNG preview thumbnail.
 */
class SoundStickerProcessor(
    private val context: Context,
    private val storage: StickerFileStorage,
    private val metadataExtractor: VideoMetadataExtractor
) {

    @OptIn(UnstableApi::class)
    suspend fun processTrimmedVideo(
        sourceUri: Uri,
        sourceInfo: ImportedVideoInfo,
        packId: String,
        title: String,
        emojis: String,
        startMs: Long,
        endMs: Long,
        onProgress: (ProcessingProgress) -> Unit
    ): Result<StickerEntity> = runCatching {
        val safeStartMs = startMs.coerceAtLeast(0L)
        val rawDurationMs = (endMs - safeStartMs).coerceIn(
            MIN_CLIP_DURATION_MS,
            AnimatedWebpMuxer.WHATSAPP_MAX_DURATION_MS.toLong()
        )
        val safeEndMs = min(sourceInfo.durationMs, safeStartMs + rawDurationMs)
        val finalDurationMs = max(MIN_CLIP_DURATION_MS, safeEndMs - safeStartMs)

        val stickerId = UUID.randomUUID().toString().replace("-", "").take(12)
        val soundVideoFile = storage.getSoundVideoFile(stickerId)
        val webpFileName = "sticker_$stickerId.webp"
        val webpFile = storage.getAnimatedWebpFile(packId, webpFileName)
        val thumbnailFile = storage.getThumbnailFile(stickerId)

        // Stage 1: Export trimmed MP4 preserving original audio track
        onProgress(ProcessingProgress("Trimming video & preserving original audio...", 0.12f))
        exportTrimmedMp4WithOriginalAudio(
            sourceUri = sourceUri,
            outputFile = soundVideoFile,
            startMs = safeStartMs,
            endMs = safeEndMs
        )

        // Verify audio preservation strictly — never silently drop audio from an audio-bearing clip
        onProgress(ProcessingProgress("Verifying audio/video sync...", 0.45f))
        val outputAudioInfo = withContext(Dispatchers.IO) {
            metadataExtractor.inspectAudioTrack(soundVideoFile.absolutePath)
        }
        if (sourceInfo.hasAudio && !outputAudioInfo.hasAudio) {
            // Re-run with direct sample-accurate muxer fallback to preserve original audio stream
            onProgress(ProcessingProgress("Restoring original audio stream...", 0.50f))
            withContext(Dispatchers.IO) {
                trimViaMediaMuxer(
                    sourceUri = sourceUri,
                    outputFile = soundVideoFile,
                    startMs = safeStartMs,
                    endMs = safeEndMs
                )
            }
        }

        val verifiedAudioInfo = withContext(Dispatchers.IO) {
            metadataExtractor.inspectAudioTrack(soundVideoFile.absolutePath)
        }
        if (sourceInfo.hasAudio && !verifiedAudioInfo.hasAudio) {
            runCatching { soundVideoFile.delete() }
            error(
                "Original audio could not be preserved from this video codec. " +
                    "SoundStick will not silently drop your audio."
            )
        }

        // Stage 2: Extract frames & encode spec-compliant 512x512 Animated WebP (<= 500 KB)
        onProgress(ProcessingProgress("Extracting frames for 512×512 Animated WebP...", 0.58f))
        val webpResult = withContext(Dispatchers.IO) {
            buildAnimatedWebpAndThumbnail(
                trimmedVideoFile = soundVideoFile,
                sourceUri = sourceUri,
                startMs = safeStartMs,
                durationMs = finalDurationMs,
                webpOutputFile = webpFile,
                thumbnailOutputFile = thumbnailFile,
                onFrameProgress = { frac ->
                    onProgress(
                        ProcessingProgress(
                            "Encoding WhatsApp Animated WebP (<= 500 KB)...",
                            0.58f + frac * 0.34f
                        )
                    )
                }
            )
        }

        // Stage 3: Validate binary Animated WebP header before saving
        onProgress(ProcessingProgress("Validating sticker package...", 0.95f))
        val inspection = AnimatedWebpMuxer.inspectAnimatedWebp(webpResult.bytes)
        if (!inspection.meetsWhatsAppAnimatedSpec) {
            error(
                "Generated animated WebP did not meet WhatsApp spec " +
                    "(${inspection.canvasWidth}x${inspection.canvasHeight}, " +
                    "${inspection.sizeBytes / 1024} KB, ${inspection.frameCount} frames)."
            )
        }

        onProgress(ProcessingProgress("Complete", 1.0f))

        StickerEntity(
            id = stickerId,
            packId = packId,
            title = title.trim().ifEmpty { "Sound Sticker" }.take(64),
            emojis = emojis.trim().ifEmpty { "🔊,🎬" },
            soundVideoPath = soundVideoFile.absolutePath,
            animatedWebpFileName = webpFileName,
            animatedWebpPath = webpFile.absolutePath,
            thumbnailPath = thumbnailFile.absolutePath,
            durationMs = finalDurationMs,
            startMs = safeStartMs,
            endMs = safeEndMs,
            hasOriginalAudio = verifiedAudioInfo.hasAudio,
            audioCodec = verifiedAudioInfo.codec,
            audioSampleRateHz = verifiedAudioInfo.sampleRateHz,
            audioChannels = verifiedAudioInfo.channels,
            soundVideoSizeBytes = soundVideoFile.length(),
            animatedWebpSizeBytes = webpFile.length(),
            webpFrameCount = webpResult.frameCount,
            webpFrameDurationMs = webpResult.frameDurationMs,
            createdAtMs = System.currentTimeMillis()
        )
    }

    @OptIn(UnstableApi::class)
    private suspend fun exportTrimmedMp4WithOriginalAudio(
        sourceUri: Uri,
        outputFile: File,
        startMs: Long,
        endMs: Long
    ) {
        if (outputFile.exists()) outputFile.delete()
        // Attempt 1: Media3 Transformer with 512x512 square center-crop & original audio preserved
        val squareAttempt = runCatching {
            runMedia3Transformer(
                sourceUri = sourceUri,
                outputFile = outputFile,
                startMs = startMs,
                endMs = endMs,
                videoEffects = listOf(
                    Presentation.createForWidthAndHeight(
                        AnimatedWebpMuxer.STICKER_DIMENSION,
                        AnimatedWebpMuxer.STICKER_DIMENSION,
                        Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                    )
                )
            )
        }
        if (squareAttempt.isSuccess && outputFile.exists() && outputFile.length() > 0L) {
            return
        }

        // Attempt 2: Media3 Transformer trim without GL video effects (handles software-only encoders)
        if (outputFile.exists()) outputFile.delete()
        val plainTransformerAttempt = runCatching {
            runMedia3Transformer(
                sourceUri = sourceUri,
                outputFile = outputFile,
                startMs = startMs,
                endMs = endMs,
                videoEffects = emptyList()
            )
        }
        if (plainTransformerAttempt.isSuccess && outputFile.exists() && outputFile.length() > 0L) {
            return
        }

        // Attempt 3: Direct MediaExtractor + MediaMuxer sample copy preserving exact audio + video tracks
        if (outputFile.exists()) outputFile.delete()
        withContext(Dispatchers.IO) {
            trimViaMediaMuxer(
                sourceUri = sourceUri,
                outputFile = outputFile,
                startMs = startMs,
                endMs = endMs
            )
        }
        require(outputFile.exists() && outputFile.length() > 0L) {
            "Failed to export trimmed video file."
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun runMedia3Transformer(
        sourceUri: Uri,
        outputFile: File,
        startMs: Long,
        endMs: Long,
        videoEffects: List<Effect>
    ): ExportResult = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            val mediaItem = MediaItem.Builder()
                .setUri(sourceUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(startMs)
                        .setEndPositionMs(endMs)
                        .build()
                )
                .build()

            val editedMediaItem = EditedMediaItem.Builder(mediaItem)
                .setRemoveAudio(false) // Explicitly keep original audio!
                .setEffects(Effects(emptyList(), videoEffects))
                .build()

            val transformer = Transformer.Builder(context)
                .addListener(
                    object : Transformer.Listener {
                        override fun onCompleted(
                            composition: Composition,
                            exportResult: ExportResult
                        ) {
                            if (continuation.isActive) {
                                continuation.resume(exportResult)
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            if (continuation.isActive) {
                                continuation.resumeWith(Result.failure(exportException))
                            }
                        }
                    }
                )
                .build()

            continuation.invokeOnCancellation {
                runCatching { transformer.cancel() }
            }

            transformer.start(editedMediaItem, outputFile.absolutePath)
        }
    }

    /**
     * Sample-accurate MediaExtractor + MediaMuxer trimmer that copies both video and original
     * audio tracks directly without transcoding, preserving exact original audio fidelity.
     */
    private fun trimViaMediaMuxer(
        sourceUri: Uri,
        outputFile: File,
        startMs: Long,
        endMs: Long
    ) {
        if (outputFile.exists()) outputFile.delete()
        val extractor = MediaExtractor()
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false

        try {
            extractor.setDataSource(context, sourceUri, null)
            val trackMap = LinkedHashMap<Int, Int>()
            var maxBufferSize = 256 * 1024

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    val muxerTrack = muxer.addTrack(format)
                    trackMap[i] = muxerTrack
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBufferSize = max(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                }
            }

            require(trackMap.isNotEmpty()) { "No playable video or audio tracks found in clip." }

            // Preserve orientation metadata if present
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, sourceUri)
                val rotation = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION
                )?.toIntOrNull() ?: 0
                if (rotation in setOf(0, 90, 180, 270)) {
                    muxer.setOrientationHint(rotation)
                }
            } finally {
                runCatching { retriever.release() }
            }

            val startUs = startMs * 1000L
            val endUs = endMs * 1000L
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            val buffer = ByteBuffer.allocate(maxBufferSize)
            val bufferInfo = MediaCodec.BufferInfo()
            val firstSampleTimeByTrack = HashMap<Int, Long>()

            muxer.start()
            muxerStarted = true

            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > endUs) {
                    // Continue slightly if another track hasn't caught up, stop once well past end
                    if (sampleTimeUs > endUs + 500_000L) break
                    extractor.advance()
                    continue
                }

                val trackIndex = extractor.sampleTrackIndex
                val dstTrack = trackMap[trackIndex]
                if (dstTrack != null && sampleTimeUs >= startUs - 200_000L) {
                    val baseTime = firstSampleTimeByTrack.getOrPut(trackIndex) { sampleTimeUs }
                    bufferInfo.presentationTimeUs = max(0L, sampleTimeUs - baseTime)
                    bufferInfo.flags = extractor.sampleFlags
                    muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                }
                extractor.advance()
            }
        } finally {
            runCatching {
                if (muxerStarted) muxer.stop()
                muxer.release()
            }
            runCatching { extractor.release() }
        }
    }

    private fun buildAnimatedWebpAndThumbnail(
        trimmedVideoFile: File,
        sourceUri: Uri,
        startMs: Long,
        durationMs: Long,
        webpOutputFile: File,
        thumbnailOutputFile: File,
        onFrameProgress: (Float) -> Unit
    ): AnimatedWebpBuildResult {
        val targetFps = when {
            durationMs <= 3_000L -> 10
            durationMs <= 6_000L -> 8
            else -> 6
        }
        val frameCount = ((durationMs / 1000.0) * targetFps).toInt().coerceIn(4, 36)
        val stepUs = max(1L, (durationMs * 1000L) / frameCount)

        val retriever = MediaMetadataRetriever()
        val squareFrames = mutableListOf<Bitmap>()
        var useTrimmedFile = true

        try {
            try {
                retriever.setDataSource(trimmedVideoFile.absolutePath)
            } catch (_: Exception) {
                useTrimmedFile = false
                retriever.setDataSource(context, sourceUri)
            }

            val baseOffsetUs = if (useTrimmedFile) 0L else startMs * 1000L
            for (i in 0 until frameCount) {
                val timeUs = baseOffsetUs + i * stepUs
                val rawFrame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST,
                        AnimatedWebpMuxer.STICKER_DIMENSION,
                        AnimatedWebpMuxer.STICKER_DIMENSION
                    ) ?: retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        AnimatedWebpMuxer.STICKER_DIMENSION,
                        AnimatedWebpMuxer.STICKER_DIMENSION
                    )
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }

                if (rawFrame != null) {
                    val square = AnimatedWebpMuxer.createSquareStickerFrame(rawFrame)
                    squareFrames.add(square)
                    if (rawFrame !== square) rawFrame.recycle()
                }
                onFrameProgress((i + 1).toFloat() / frameCount.toFloat() * 0.7f)
            }
        } finally {
            runCatching { retriever.release() }
        }

        require(squareFrames.size >= 2) {
            "Could not extract enough video frames to build an animated sticker."
        }

        // Write static PNG thumbnail from the first frame (WhatsApp rests on frame 0)
        FileOutputStream(thumbnailOutputFile).use { out ->
            squareFrames.first().compress(Bitmap.CompressFormat.PNG, 92, out)
        }

        onFrameProgress(0.85f)
        val buildResult = AnimatedWebpMuxer.buildWhatsAppOptimizedAnimatedWebp(
            frames = squareFrames,
            totalDurationMs = durationMs.toInt()
        )
        squareFrames.forEach { it.recycle() }

        FileOutputStream(webpOutputFile).use { out ->
            out.write(buildResult.bytes)
        }
        onFrameProgress(1.0f)
        return buildResult
    }

    companion object {
        const val MIN_CLIP_DURATION_MS = 500L
    }
}
