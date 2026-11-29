package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import java.io.File
import java.io.FileOutputStream

/**
 * Manages internal storage directories for:
 * 1) Sound Sticker MP4 files (512x512 video with original audio preserved)
 * 2) WhatsApp Animated WebP sticker files & 96x96 tray icons (served by StickerContentProvider)
 * 3) Static preview thumbnails
 */
class StickerFileStorage(private val context: Context) {

    val soundStickersRoot: File
        get() = File(context.filesDir, "sound_stickers").apply { mkdirs() }

    val whatsappPacksRoot: File
        get() = File(context.filesDir, "whatsapp_packs").apply { mkdirs() }

    fun getPackDir(packId: String): File {
        val safeId = sanitizeId(packId)
        return File(whatsappPacksRoot, safeId).apply { mkdirs() }
    }

    fun getTrayIconFile(packId: String, fileName: String = DEFAULT_TRAY_FILE): File {
        return File(getPackDir(packId), fileName)
    }

    fun getAnimatedWebpFile(packId: String, fileName: String): File {
        return File(getPackDir(packId), fileName)
    }

    fun getSoundVideoFile(stickerId: String): File {
        return File(soundStickersRoot, "sound_${sanitizeId(stickerId)}.mp4")
    }

    fun getThumbnailFile(stickerId: String): File {
        return File(soundStickersRoot, "thumb_${sanitizeId(stickerId)}.png")
    }

    fun resolvePackAsset(packId: String, fileName: String): File? {
        if (fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) {
            return null
        }
        val file = File(getPackDir(packId), fileName)
        return if (file.exists() && file.isFile) file else null
    }

    /**
     * Generates a clean 96x96 PNG tray icon (< 50 KB) matching WhatsApp's strict tray icon spec.
     * Used when creating a pack before a sticker frame replaces it, or directly from a sticker frame.
     */
    fun writeTrayIconFromBitmap(packId: String, source: Bitmap, fileName: String = DEFAULT_TRAY_FILE): File {
        val targetFile = getTrayIconFile(packId, fileName)
        val scaled = Bitmap.createScaledBitmap(source, TRAY_ICON_SIZE, TRAY_ICON_SIZE, true)
        val rounded = Bitmap.createBitmap(TRAY_ICON_SIZE, TRAY_ICON_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(rounded)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val clipPath = Path().apply {
            addRoundRect(
                RectF(0f, 0f, TRAY_ICON_SIZE.toFloat(), TRAY_ICON_SIZE.toFloat()),
                20f,
                20f,
                Path.Direction.CW
            )
        }
        canvas.clipPath(clipPath)
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        FileOutputStream(targetFile).use { out ->
            rounded.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        if (scaled !== source) scaled.recycle()
        rounded.recycle()
        return targetFile
    }

    fun writeDefaultTrayIcon(packId: String, fileName: String = DEFAULT_TRAY_FILE): File {
        val targetFile = getTrayIconFile(packId, fileName)
        if (targetFile.exists() && targetFile.length() > 0L) return targetFile

        val bitmap = Bitmap.createBitmap(TRAY_ICON_SIZE, TRAY_ICON_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#10B981")
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(
            RectF(6f, 6f, 90f, 90f),
            22f,
            22f,
            bgPaint
        )

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0E1113")
            style = Paint.Style.FILL
        }
        val heights = floatArrayOf(22f, 44f, 32f, 50f, 26f)
        val barWidth = 8f
        val gap = 6f
        val startX = (TRAY_ICON_SIZE - (heights.size * barWidth + (heights.size - 1) * gap)) / 2f
        heights.forEachIndexed { index, h ->
            val left = startX + index * (barWidth + gap)
            val top = (TRAY_ICON_SIZE - h) / 2f
            canvas.drawRoundRect(
                RectF(left, top, left + barWidth, top + h),
                4f,
                4f,
                barPaint
            )
        }

        FileOutputStream(targetFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        return targetFile
    }

    fun copyFileToPack(sourceFile: File, targetPackId: String, fileName: String): File {
        val dest = getAnimatedWebpFile(targetPackId, fileName)
        if (sourceFile.absolutePath != dest.absolutePath && sourceFile.exists()) {
            sourceFile.copyTo(dest, overwrite = true)
        }
        return dest
    }

    fun deleteStickerFiles(sticker: StickerEntity) {
        runCatching { File(sticker.soundVideoPath).delete() }
        runCatching { File(sticker.animatedWebpPath).delete() }
        runCatching { File(sticker.thumbnailPath).delete() }
    }

    fun deletePackDirectory(packId: String) {
        runCatching { getPackDir(packId).deleteRecursively() }
    }

    companion object {
        const val DEFAULT_TRAY_FILE = "tray_icon.png"
        const val TRAY_ICON_SIZE = 96

        fun sanitizeId(raw: String): String {
            return raw.replace(Regex("[^a-zA-Z0-9_.-]"), "_").take(64)
        }
    }
}
