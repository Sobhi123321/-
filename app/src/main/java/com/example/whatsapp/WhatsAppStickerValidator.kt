package com.example.whatsapp

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import com.example.data.local.StickerEntity
import com.example.data.local.StickerFileStorage
import com.example.data.local.StickerPackWithStickers
import com.example.media.AnimatedWebpMuxer
import java.io.File

enum class ValidationSeverity {
    PASS,
    WARNING,
    ERROR
}

data class ValidationCheckItem(
    val id: String,
    val title: String,
    val detail: String,
    val severity: ValidationSeverity
)

data class PackValidationReport(
    val packId: String,
    val packName: String,
    val isWhatsAppInstalled: Boolean,
    val isWhatsAppBusinessInstalled: Boolean,
    val isAlreadyAddedInWhatsApp: Boolean,
    val checks: List<ValidationCheckItem>,
    val canAddSilentAnimatedPackToWhatsApp: Boolean,
    val audioStickerCount: Int,
    val blockingReason: String?
)

/**
 * Validates sticker packs and individual animated WebP files strictly against
 * WhatsApp's official third-party sticker pack rules before launching WhatsApp import.
 */
class WhatsAppStickerValidator(
    private val context: Context,
    private val storage: StickerFileStorage
) {

    fun isPackageInstalled(packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isPackWhitelistedInWhatsApp(packId: String): Boolean {
        return checkWhitelist(WhatsAppConstants.CONSUMER_WHATSAPP_PACKAGE, packId) ||
            checkWhitelist(WhatsAppConstants.SMB_WHATSAPP_PACKAGE, packId)
    }

    private fun checkWhitelist(whatsappPackage: String, packId: String): Boolean {
        if (!isPackageInstalled(whatsappPackage)) return false
        val authority = "$whatsappPackage.provider.sticker_whitelist_check"
        val queryUri = Uri.Builder()
            .scheme("content")
            .authority(authority)
            .appendPath(WhatsAppConstants.WHITELIST_QUERY_PATH)
            .appendQueryParameter(
                WhatsAppConstants.QUERY_PARAM_AUTHORITY,
                WhatsAppConstants.CONTENT_PROVIDER_AUTHORITY
            )
            .appendQueryParameter(WhatsAppConstants.QUERY_PARAM_IDENTIFIER, packId)
            .build()

        return try {
            context.contentResolver.query(queryUri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val colIndex = cursor.getColumnIndex(WhatsAppConstants.QUERY_RESULT_COLUMN_NAME)
                    if (colIndex >= 0) cursor.getInt(colIndex) == 1 else false
                } else {
                    false
                }
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    fun validateSingleSticker(sticker: StickerEntity): ValidationCheckItem {
        val file = File(sticker.animatedWebpPath)
        if (!file.exists()) {
            return ValidationCheckItem(
                id = "sticker_${sticker.id}",
                title = sticker.title,
                detail = "Animated WebP file is missing on disk.",
                severity = ValidationSeverity.ERROR
            )
        }
        val bytes = runCatching { file.readBytes() }.getOrElse {
            return ValidationCheckItem(
                id = "sticker_${sticker.id}",
                title = sticker.title,
                detail = "Cannot read Animated WebP file: ${it.message}",
                severity = ValidationSeverity.ERROR
            )
        }
        val inspection = AnimatedWebpMuxer.inspectAnimatedWebp(bytes)
        if (!inspection.meetsWhatsAppAnimatedSpec) {
            return ValidationCheckItem(
                id = "sticker_${sticker.id}",
                title = sticker.title,
                detail = "Spec mismatch: ${inspection.canvasWidth}×${inspection.canvasHeight}px, " +
                    "${inspection.sizeBytes / 1024} KB, ${inspection.frameCount} frames, " +
                    "${inspection.totalDurationMs}ms.",
                severity = ValidationSeverity.ERROR
            )
        }
        return ValidationCheckItem(
            id = "sticker_${sticker.id}",
            title = sticker.title,
            detail = "512×512 Animated WebP • ${inspection.sizeBytes / 1024} KB • " +
                "${inspection.frameCount} frames (${inspection.totalDurationMs / 1000f}s)",
            severity = ValidationSeverity.PASS
        )
    }

    fun validatePack(packWithStickers: StickerPackWithStickers): PackValidationReport {
        val pack = packWithStickers.pack
        val stickers = packWithStickers.stickers
        val checks = mutableListOf<ValidationCheckItem>()

        val hasConsumerWa = isPackageInstalled(WhatsAppConstants.CONSUMER_WHATSAPP_PACKAGE)
        val hasBusinessWa = isPackageInstalled(WhatsAppConstants.SMB_WHATSAPP_PACKAGE)
        val anyWaInstalled = hasConsumerWa || hasBusinessWa
        val alreadyAdded = isPackWhitelistedInWhatsApp(pack.id)

        // 1. WhatsApp App Availability
        checks.add(
            if (anyWaInstalled) {
                val installedLabel = buildList {
                    if (hasConsumerWa) add("WhatsApp")
                    if (hasBusinessWa) add("WhatsApp Business")
                }.joinToString(" & ")
                ValidationCheckItem(
                    id = "whatsapp_installed",
                    title = "WhatsApp Installed",
                    detail = "Detected $installedLabel on this device.",
                    severity = ValidationSeverity.PASS
                )
            } else {
                ValidationCheckItem(
                    id = "whatsapp_installed",
                    title = "WhatsApp Not Detected",
                    detail = "Install WhatsApp or WhatsApp Business to import sticker packs.",
                    severity = ValidationSeverity.ERROR
                )
            }
        )

        // 2. Pack Sticker Count (3..30)
        val countValid = stickers.size in
            WhatsAppConstants.MIN_STICKERS_PER_PACK..WhatsAppConstants.MAX_STICKERS_PER_PACK
        checks.add(
            when {
                stickers.size < WhatsAppConstants.MIN_STICKERS_PER_PACK -> ValidationCheckItem(
                    id = "pack_count",
                    title = "Minimum 3 Stickers Required",
                    detail = "Pack has ${stickers.size}/${WhatsAppConstants.MIN_STICKERS_PER_PACK} stickers. " +
                        "WhatsApp requires at least 3 stickers per pack.",
                    severity = ValidationSeverity.ERROR
                )
                stickers.size > WhatsAppConstants.MAX_STICKERS_PER_PACK -> ValidationCheckItem(
                    id = "pack_count",
                    title = "Maximum 30 Stickers Exceeded",
                    detail = "Pack has ${stickers.size} stickers. Remove ${stickers.size - 30} stickers.",
                    severity = ValidationSeverity.ERROR
                )
                else -> ValidationCheckItem(
                    id = "pack_count",
                    title = "Pack Size Valid (${stickers.size}/30)",
                    detail = "Meets WhatsApp's 3–30 animated stickers requirement.",
                    severity = ValidationSeverity.PASS
                )
            }
        )

        // 3. Tray Icon (96x96 <= 50 KB)
        val trayFile = storage.getTrayIconFile(pack.id, pack.trayImageFile)
        val trayValid = validateTrayIcon(trayFile)
        checks.add(trayValid)

        // 4. Individual Animated WebP validation
        val stickerChecks = stickers.map { validateSingleSticker(it) }
        val invalidStickerCount = stickerChecks.count { it.severity == ValidationSeverity.ERROR }
        checks.add(
            if (stickers.isEmpty()) {
                ValidationCheckItem(
                    id = "webp_specs",
                    title = "Animated WebP Assets",
                    detail = "Create stickers from videos to populate this pack.",
                    severity = ValidationSeverity.ERROR
                )
            } else if (invalidStickerCount == 0) {
                ValidationCheckItem(
                    id = "webp_specs",
                    title = "All ${stickers.size} Animated WebP Files Valid",
                    detail = "512×512 px, VP8X+ANIM+ANMF verified, <= 500 KB each, <= 10s.",
                    severity = ValidationSeverity.PASS
                )
            } else {
                ValidationCheckItem(
                    id = "webp_specs",
                    title = "$invalidStickerCount Invalid Sticker File(s)",
                    detail = stickerChecks.first { it.severity == ValidationSeverity.ERROR }.detail,
                    severity = ValidationSeverity.ERROR
                )
            }
        )

        // 5. Honest Audio Limitation Notice (ALWAYS transparent, never hidden)
        val audioCount = stickers.count { it.hasOriginalAudio }
        checks.add(
            ValidationCheckItem(
                id = "audio_limitation",
                title = "Original Audio & WhatsApp API Notice",
                detail = if (audioCount > 0) {
                    "$audioCount sticker(s) contain preserved original audio in MP4 format. " +
                        "WhatsApp's official third-party Sticker Pack API only imports silent Animated WebP packs. " +
                        "Adding the pack requires your consent; your audio MP4s stay intact for direct sharing."
                } else {
                    "WhatsApp's third-party Sticker Pack API imports silent 512×512 Animated WebP packs."
                },
                severity = ValidationSeverity.WARNING
            )
        )

        val blockingError = checks.firstOrNull { it.severity == ValidationSeverity.ERROR }
        val canAddPack = anyWaInstalled && countValid &&
            trayValid.severity == ValidationSeverity.PASS &&
            invalidStickerCount == 0

        return PackValidationReport(
            packId = pack.id,
            packName = pack.name,
            isWhatsAppInstalled = hasConsumerWa,
            isWhatsAppBusinessInstalled = hasBusinessWa,
            isAlreadyAddedInWhatsApp = alreadyAdded,
            checks = checks,
            canAddSilentAnimatedPackToWhatsApp = canAddPack,
            audioStickerCount = audioCount,
            blockingReason = blockingError?.detail
        )
    }

    private fun validateTrayIcon(trayFile: File): ValidationCheckItem {
        if (!trayFile.exists()) {
            return ValidationCheckItem(
                id = "tray_icon",
                title = "Pack Tray Icon Missing",
                detail = "96×96 tray icon file could not be found.",
                severity = ValidationSeverity.ERROR
            )
        }
        val sizeBytes = trayFile.length()
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(trayFile.absolutePath, opts)
        val widthOk = opts.outWidth == WhatsAppConstants.TRAY_ICON_DIMENSION_PX
        val heightOk = opts.outHeight == WhatsAppConstants.TRAY_ICON_DIMENSION_PX
        val sizeOk = sizeBytes in 1..WhatsAppConstants.MAX_TRAY_ICON_BYTES

        return if (widthOk && heightOk && sizeOk) {
            ValidationCheckItem(
                id = "tray_icon",
                title = "Tray Icon Valid (96×96 px)",
                detail = "${sizeBytes / 1024} KB (under WhatsApp's 50 KB cap).",
                severity = ValidationSeverity.PASS
            )
        } else {
            ValidationCheckItem(
                id = "tray_icon",
                title = "Tray Icon Spec Mismatch",
                detail = "Found ${opts.outWidth}×${opts.outHeight} px (${sizeBytes / 1024} KB); " +
                    "must be 96×96 px and <= 50 KB.",
                severity = ValidationSeverity.ERROR
            )
        }
    }
}
