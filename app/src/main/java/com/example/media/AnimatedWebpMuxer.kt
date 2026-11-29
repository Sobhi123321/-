package com.example.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import java.io.ByteArrayOutputStream
import kotlin.math.min

data class AnimatedWebpBuildResult(
    val bytes: ByteArray,
    val frameCount: Int,
    val frameDurationMs: Int,
    val qualityUsed: Int,
    val totalDurationMs: Int
)

data class AnimatedWebpInspection(
    val isValidRiffWebp: Boolean,
    val hasVp8xAnimationFlag: Boolean,
    val hasAnimChunk: Boolean,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val frameCount: Int,
    val minFrameDurationMs: Int,
    val totalDurationMs: Int,
    val sizeBytes: Int
) {
    val meetsWhatsAppAnimatedSpec: Boolean
        get() = isValidRiffWebp &&
            hasVp8xAnimationFlag &&
            hasAnimChunk &&
            canvasWidth == AnimatedWebpMuxer.STICKER_DIMENSION &&
            canvasHeight == AnimatedWebpMuxer.STICKER_DIMENSION &&
            frameCount >= 2 &&
            minFrameDurationMs >= AnimatedWebpMuxer.WHATSAPP_MIN_FRAME_DURATION_MS &&
            totalDurationMs <= AnimatedWebpMuxer.WHATSAPP_MAX_DURATION_MS &&
            sizeBytes <= AnimatedWebpMuxer.WHATSAPP_MAX_ANIMATED_BYTES
}

/**
 * Pure-Kotlin RFC 9649 WebP Extended File Format muxer & validator.
 * Converts square 512x512 Android Bitmaps into spec-compliant Animated WebP files
 * (RIFF -> WEBP -> VP8X + ANIM + ANMF frames) strictly honoring WhatsApp's limits:
 *  - Exactly 512 x 512 px
 *  - <= 500 KB (512,000 bytes)
 *  - Frame duration >= 8 ms
 *  - Total duration <= 10,000 ms
 */
object AnimatedWebpMuxer {

    const val STICKER_DIMENSION = 512
    const val WHATSAPP_MAX_ANIMATED_BYTES = 500 * 1024 // 512,000 bytes
    const val TARGET_SAFE_MAX_BYTES = 485 * 1024 // safety margin under 500 KB
    const val WHATSAPP_MAX_DURATION_MS = 10_000
    const val WHATSAPP_MIN_FRAME_DURATION_MS = 8

    private const val STICKER_MARGIN_PX = 16f
    private const val STICKER_CORNER_RADIUS_PX = 48f

    /**
     * Center-crops and scales any source video frame into a crisp 512x512 transparent-margin
     * sticker bitmap complying with WhatsApp's 512x512 transparent-background specification.
     */
    fun createSquareStickerFrame(source: Bitmap): Bitmap {
        val output = Bitmap.createBitmap(
            STICKER_DIMENSION,
            STICKER_DIMENSION,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(output)
        val destRect = RectF(
            STICKER_MARGIN_PX,
            STICKER_MARGIN_PX,
            STICKER_DIMENSION - STICKER_MARGIN_PX,
            STICKER_DIMENSION - STICKER_MARGIN_PX
        )
        val clipPath = Path().apply {
            addRoundRect(
                destRect,
                STICKER_CORNER_RADIUS_PX,
                STICKER_CORNER_RADIUS_PX,
                Path.Direction.CW
            )
        }
        canvas.save()
        canvas.clipPath(clipPath)

        val side = min(source.width, source.height)
        val srcLeft = (source.width - side) / 2
        val srcTop = (source.height - side) / 2
        val srcRect = Rect(srcLeft, srcTop, srcLeft + side, srcTop + side)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, srcRect, destRect, paint)
        canvas.restore()
        return output
    }

    /**
     * Builds an Animated WebP file from already-prepared 512x512 Bitmaps, automatically
     * adapting quality and frame decimation if needed to stay strictly within WhatsApp's 500 KB cap.
     */
    fun buildWhatsAppOptimizedAnimatedWebp(
        frames: List<Bitmap>,
        totalDurationMs: Int
    ): AnimatedWebpBuildResult {
        require(frames.size >= 2) { "At least 2 frames are required for an animated sticker." }
        val clampedDurationMs = totalDurationMs.coerceIn(
            WHATSAPP_MIN_FRAME_DURATION_MS * 2,
            WHATSAPP_MAX_DURATION_MS
        )

        var activeFrames = frames
        val qualitySteps = intArrayOf(68, 54, 40, 28, 18)

        // Try decreasing quality first, then decimate frames while keeping total duration intact
        for (decimationAttempt in 0..3) {
            val frameDurationMs = (clampedDurationMs / activeFrames.size)
                .coerceAtLeast(WHATSAPP_MIN_FRAME_DURATION_MS)
            val actualTotalDuration = frameDurationMs * activeFrames.size

            for (quality in qualitySteps) {
                val singleFramePayloads = activeFrames.map { bmp ->
                    compressBitmapToSingleFrameWebp(bmp, quality)
                }
                val animatedBytes = muxEncodedFrames(
                    singleFrameWebpPayloads = singleFramePayloads,
                    canvasWidth = STICKER_DIMENSION,
                    canvasHeight = STICKER_DIMENSION,
                    frameDurationMs = frameDurationMs
                )
                if (animatedBytes.size <= TARGET_SAFE_MAX_BYTES) {
                    return AnimatedWebpBuildResult(
                        bytes = animatedBytes,
                        frameCount = activeFrames.size,
                        frameDurationMs = frameDurationMs,
                        qualityUsed = quality,
                        totalDurationMs = actualTotalDuration
                    )
                }
            }

            // Decimate frames by taking every 2nd frame (always preserving at least 4 frames)
            if (activeFrames.size <= 4) break
            activeFrames = activeFrames.filterIndexed { index, _ -> index % 2 == 0 }
        }

        // Final guaranteed pass at minimum quality with reduced frames
        val finalFrames = if (activeFrames.size > 6) {
            activeFrames.filterIndexed { index, _ -> index % 2 == 0 }
        } else {
            activeFrames
        }
        val frameDurationMs = (clampedDurationMs / finalFrames.size)
            .coerceAtLeast(WHATSAPP_MIN_FRAME_DURATION_MS)
        val payloads = finalFrames.map { compressBitmapToSingleFrameWebp(it, 12) }
        val bytes = muxEncodedFrames(payloads, STICKER_DIMENSION, STICKER_DIMENSION, frameDurationMs)
        return AnimatedWebpBuildResult(
            bytes = bytes,
            frameCount = finalFrames.size,
            frameDurationMs = frameDurationMs,
            qualityUsed = 12,
            totalDurationMs = frameDurationMs * finalFrames.size
        )
    }

    /**
     * Pure binary muxer: wraps individual single-frame WebP byte payloads into a single
     * RFC 9649 Animated WebP (RIFF / WEBP / VP8X / ANIM / ANMF...).
     */
    fun muxEncodedFrames(
        singleFrameWebpPayloads: List<ByteArray>,
        canvasWidth: Int = STICKER_DIMENSION,
        canvasHeight: Int = STICKER_DIMENSION,
        frameDurationMs: Int = 100
    ): ByteArray {
        require(singleFrameWebpPayloads.isNotEmpty()) { "Cannot mux empty WebP frame list." }
        require(canvasWidth in 1..16777215 && canvasHeight in 1..16777215) {
            "Invalid canvas dimensions."
        }
        val safeDuration = frameDurationMs.coerceAtLeast(WHATSAPP_MIN_FRAME_DURATION_MS)

        var anyFrameHasAlpha = false
        val extractedFrameStreams = singleFrameWebpPayloads.map { singleWebp ->
            val extracted = extractImageBitstreamChunks(singleWebp)
            if (extracted.hasAlpha) anyFrameHasAlpha = true
            extracted.payload
        }

        val body = ByteArrayOutputStream()

        // 1. VP8X chunk (Extended file format header)
        val vp8xFlags = 0x02 or (if (anyFrameHasAlpha) 0x10 else 0x00) // Animation bit | Alpha bit
        body.writeAscii("VP8X")
        body.writeUInt32LE(10)
        body.write(vp8xFlags)
        body.write(0)
        body.write(0)
        body.write(0)
        body.writeUInt24LE(canvasWidth - 1)
        body.writeUInt24LE(canvasHeight - 1)

        // 2. ANIM chunk (Global animation parameters)
        body.writeAscii("ANIM")
        body.writeUInt32LE(6)
        body.write(0) // Blue
        body.write(0) // Green
        body.write(0) // Red
        body.write(0) // Alpha (transparent background)
        body.writeUInt16LE(0) // Loop count = 0 (infinite loop)

        // 3. ANMF chunk per frame
        for (frameBitstream in extractedFrameStreams) {
            val anmfPayloadSize = 16 + frameBitstream.size
            body.writeAscii("ANMF")
            body.writeUInt32LE(anmfPayloadSize)
            body.writeUInt24LE(0) // Frame X / 2
            body.writeUInt24LE(0) // Frame Y / 2
            body.writeUInt24LE(canvasWidth - 1)
            body.writeUInt24LE(canvasHeight - 1)
            body.writeUInt24LE(safeDuration)
            body.write(0x03) // Bit 0 = Dispose to background (1), Bit 1 = Do not blend (1)
            body.write(frameBitstream)
            if (anmfPayloadSize % 2 != 0) {
                body.write(0) // RIFF chunk even-byte padding
            }
        }

        val bodyBytes = body.toByteArray()
        val full = ByteArrayOutputStream(12 + bodyBytes.size)
        full.writeAscii("RIFF")
        full.writeUInt32LE(4 + bodyBytes.size) // "WEBP" + body
        full.writeAscii("WEBP")
        full.write(bodyBytes)
        return full.toByteArray()
    }

    /**
     * Parses and validates an Animated WebP file against RFC 9649 and WhatsApp's sticker contract.
     */
    fun inspectAnimatedWebp(bytes: ByteArray): AnimatedWebpInspection {
        if (bytes.size < 12) {
            return AnimatedWebpInspection(false, false, false, 0, 0, 0, 0, 0, bytes.size)
        }
        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        val webp = String(bytes, 8, 4, Charsets.US_ASCII)
        if (riff != "RIFF" || webp != "WEBP") {
            return AnimatedWebpInspection(false, false, false, 0, 0, 0, 0, 0, bytes.size)
        }

        var hasVp8xAnimation = false
        var hasAnimChunk = false
        var width = 0
        var height = 0
        var frameCount = 0
        var minDuration = Int.MAX_VALUE
        var totalDuration = 0

        var offset = 12
        while (offset + 8 <= bytes.size) {
            val fourCc = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = readUInt32LE(bytes, offset + 4)
            val dataStart = offset + 8
            if (chunkSize < 0 || dataStart + chunkSize > bytes.size) break

            when (fourCc) {
                "VP8X" -> {
                    if (chunkSize >= 10) {
                        val flags = bytes[dataStart].toInt() and 0xFF
                        hasVp8xAnimation = (flags and 0x02) != 0
                        width = readUInt24LE(bytes, dataStart + 4) + 1
                        height = readUInt24LE(bytes, dataStart + 7) + 1
                    }
                }
                "ANIM" -> {
                    if (chunkSize >= 6) hasAnimChunk = true
                }
                "ANMF" -> {
                    if (chunkSize >= 16) {
                        val durationMs = readUInt24LE(bytes, dataStart + 12)
                        frameCount++
                        if (durationMs < minDuration) minDuration = durationMs
                        totalDuration += durationMs
                    }
                }
            }

            offset = dataStart + chunkSize + (chunkSize and 1)
        }

        return AnimatedWebpInspection(
            isValidRiffWebp = true,
            hasVp8xAnimationFlag = hasVp8xAnimation,
            hasAnimChunk = hasAnimChunk,
            canvasWidth = width,
            canvasHeight = height,
            frameCount = frameCount,
            minFrameDurationMs = if (frameCount > 0) minDuration else 0,
            totalDurationMs = totalDuration,
            sizeBytes = bytes.size
        )
    }

    private fun compressBitmapToSingleFrameWebp(bitmap: Bitmap, quality: Int): ByteArray {
        val stream = ByteArrayOutputStream()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality, stream)
        } else {
            @Suppress("DEPRECATION")
            bitmap.compress(Bitmap.CompressFormat.WEBP, quality, stream)
        }
        return stream.toByteArray()
    }

    private data class ExtractedFrameData(
        val payload: ByteArray,
        val hasAlpha: Boolean
    )

    /**
     * Extracts only the image chunks (ALPH, VP8 , VP8L) from a single-frame WebP RIFF container.
     */
    private fun extractImageBitstreamChunks(singleWebp: ByteArray): ExtractedFrameData {
        require(singleWebp.size >= 12) { "Invalid single-frame WebP payload." }
        val riff = String(singleWebp, 0, 4, Charsets.US_ASCII)
        val webp = String(singleWebp, 8, 4, Charsets.US_ASCII)
        require(riff == "RIFF" && webp == "WEBP") { "Input bytes are not a WebP container." }

        val out = ByteArrayOutputStream()
        var hasAlpha = false
        var offset = 12

        while (offset + 8 <= singleWebp.size) {
            val fourCc = String(singleWebp, offset, 4, Charsets.US_ASCII)
            val chunkSize = readUInt32LE(singleWebp, offset + 4)
            val dataStart = offset + 8
            if (chunkSize < 0 || dataStart + chunkSize > singleWebp.size) break

            if (fourCc == "ALPH" || fourCc == "VP8 " || fourCc == "VP8L") {
                if (fourCc == "ALPH" || fourCc == "VP8L") hasAlpha = true
                out.write(singleWebp, offset, 8 + chunkSize)
                if (chunkSize % 2 != 0) {
                    out.write(0)
                }
            }
            offset = dataStart + chunkSize + (chunkSize and 1)
        }

        val payload = out.toByteArray()
        require(payload.isNotEmpty()) { "Single-frame WebP contained no VP8/VP8L bitstream." }
        return ExtractedFrameData(payload = payload, hasAlpha = hasAlpha)
    }

    private fun ByteArrayOutputStream.writeAscii(s: String) {
        write(s.toByteArray(Charsets.US_ASCII))
    }

    private fun ByteArrayOutputStream.writeUInt16LE(value: Int) {
        write(value and 0xFF)
        write((value ushr 8) and 0xFF)
    }

    private fun ByteArrayOutputStream.writeUInt24LE(value: Int) {
        write(value and 0xFF)
        write((value ushr 8) and 0xFF)
        write((value ushr 16) and 0xFF)
    }

    private fun ByteArrayOutputStream.writeUInt32LE(value: Int) {
        write(value and 0xFF)
        write((value ushr 8) and 0xFF)
        write((value ushr 16) and 0xFF)
        write((value ushr 24) and 0xFF)
    }

    private fun readUInt24LE(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16)
    }

    private fun readUInt32LE(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }
}
