package com.example.whatsapp

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.local.StickerEntity
import java.io.File

object WhatsAppShareHelper {

    /**
     * Builds the official WhatsApp third-party sticker pack import Intent.
     * Targets WhatsApp directly when only one variant is installed, or lets Android choose
     * between Consumer WhatsApp and WhatsApp Business.
     */
    fun createAddStickerPackIntent(
        packId: String,
        packName: String,
        targetPackage: String? = null
    ): Intent {
        return Intent(WhatsAppConstants.ACTION_ENABLE_STICKER_PACK).apply {
            putExtra(WhatsAppConstants.EXTRA_STICKER_PACK_ID, packId)
            putExtra(
                WhatsAppConstants.EXTRA_STICKER_PACK_AUTHORITY,
                WhatsAppConstants.CONTENT_PROVIDER_AUTHORITY
            )
            putExtra(WhatsAppConstants.EXTRA_STICKER_PACK_NAME, packName)
            if (!targetPackage.isNullOrBlank()) {
                setPackage(targetPackage)
            }
        }
    }

    /**
     * Builds a real FileProvider ACTION_SEND Intent to share the Sound Sticker MP4
     * WITH ITS ORIGINAL AUDIO INTACT directly to WhatsApp or the system share sheet.
     */
    fun createShareSoundStickerVideoIntent(
        context: Context,
        sticker: StickerEntity,
        preferWhatsAppPackage: String? = null
    ): Result<Intent> = runCatching {
        val file = File(sticker.soundVideoPath)
        require(file.exists() && file.length() > 0L) {
            "Sound sticker MP4 file is missing on disk."
        }
        val uri = FileProvider.getUriForFile(
            context,
            WhatsAppConstants.FILE_PROVIDER_AUTHORITY,
            file
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, sticker.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!preferWhatsAppPackage.isNullOrBlank()) {
                setPackage(preferWhatsAppPackage)
            }
        }
        if (!preferWhatsAppPackage.isNullOrBlank()) {
            sendIntent
        } else {
            Intent.createChooser(sendIntent, "Share Sound Sticker (With Original Audio)")
        }
    }

    /**
     * Shares an individual 512x512 Animated WebP file via FileProvider for quick testing or backup.
     */
    fun createShareAnimatedWebpIntent(
        context: Context,
        sticker: StickerEntity
    ): Result<Intent> = runCatching {
        val file = File(sticker.animatedWebpPath)
        require(file.exists() && file.length() > 0L) {
            "Animated WebP sticker file is missing on disk."
        }
        val uri = FileProvider.getUriForFile(
            context,
            WhatsAppConstants.FILE_PROVIDER_AUTHORITY,
            file
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/webp"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, "${sticker.title}.webp")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        Intent.createChooser(sendIntent, "Export Animated WebP Sticker")
    }
}
