package com.example.whatsapp

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.data.local.StickerDatabase
import com.example.data.local.StickerFileStorage
import com.example.data.local.StickerPackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.FileNotFoundException

/**
 * Official WhatsApp Third-Party Sticker ContentProvider implementation.
 * Exposes user-created Animated WebP sticker packs stored in Room + internal storage
 * using the exact URI paths and column names defined in github.com/WhatsApp/stickers.
 */
class StickerContentProvider : ContentProvider() {

    private lateinit var uriMatcher: UriMatcher
    private lateinit var database: StickerDatabase
    private lateinit var storage: StickerFileStorage

    override fun onCreate(): Boolean {
        val ctx = context ?: return false
        database = StickerDatabase.getInstance(ctx)
        storage = StickerFileStorage(ctx)
        val authority = WhatsAppConstants.CONTENT_PROVIDER_AUTHORITY
        uriMatcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(authority, WhatsAppConstants.METADATA, METADATA_CODE)
            addURI(authority, "${WhatsAppConstants.METADATA}/*", METADATA_CODE_FOR_SINGLE_PACK)
            addURI(authority, "${WhatsAppConstants.STICKERS}/*", STICKERS_CODE)
            addURI(authority, "${WhatsAppConstants.STICKERS_ASSET}/*/*", STICKERS_ASSET_CODE)
        }
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        return when (uriMatcher.match(uri)) {
            METADATA_CODE -> getPackForAllStickerPacks(uri)
            METADATA_CODE_FOR_SINGLE_PACK -> getCursorForSingleStickerPack(uri)
            STICKERS_CODE -> getStickersForAStickerPack(uri)
            else -> throw IllegalArgumentException("Unknown URI: $uri")
        }
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        val matchCode = uriMatcher.match(uri)
        if (matchCode != STICKERS_ASSET_CODE) {
            throw FileNotFoundException("Unsupported asset URI: $uri")
        }
        val pathSegments = uri.pathSegments
        if (pathSegments.size != 3) {
            throw FileNotFoundException("Invalid sticker asset path: $uri")
        }
        val packId = pathSegments[1]
        val fileName = pathSegments[2]

        // Ensure default tray icon exists if requested
        if (fileName == StickerFileStorage.DEFAULT_TRAY_FILE) {
            storage.writeDefaultTrayIcon(packId, fileName)
        }

        val assetFile = storage.resolvePackAsset(packId, fileName)
            ?: throw FileNotFoundException("Sticker asset not found: $packId/$fileName")

        // WhatsApp needs the real file length (like the official sample, which serves assets
        // with a known length) to check file-size limits; UNKNOWN_LENGTH can make it reject the pack.
        val pfd = ParcelFileDescriptor.open(assetFile, ParcelFileDescriptor.MODE_READ_ONLY)
        return AssetFileDescriptor(pfd, 0, assetFile.length())
    }

    override fun getType(uri: Uri): String {
        val authority = WhatsAppConstants.CONTENT_PROVIDER_AUTHORITY
        return when (uriMatcher.match(uri)) {
            METADATA_CODE -> "vnd.android.cursor.dir/vnd.$authority.${WhatsAppConstants.METADATA}"
            METADATA_CODE_FOR_SINGLE_PACK ->
                "vnd.android.cursor.item/vnd.$authority.${WhatsAppConstants.METADATA}"
            STICKERS_CODE -> "vnd.android.cursor.dir/vnd.$authority.${WhatsAppConstants.STICKERS}"
            STICKERS_ASSET_CODE -> {
                val fileName = uri.lastPathSegment.orEmpty()
                if (fileName.endsWith(".png", ignoreCase = true)) "image/png" else "image/webp"
            }
            else -> throw IllegalArgumentException("Unknown URI: $uri")
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("Read-only sticker provider")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read-only sticker provider")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = throw UnsupportedOperationException("Read-only sticker provider")

    private fun getPackForAllStickerPacks(uri: Uri): Cursor {
        val packs = runBlocking(Dispatchers.IO) { database.stickerDao().getAllPacksSync() }
        return buildStickerPackCursor(uri, packs)
    }

    private fun getCursorForSingleStickerPack(uri: Uri): Cursor {
        val identifier = uri.lastPathSegment ?: return buildStickerPackCursor(uri, emptyList())
        val pack = runBlocking(Dispatchers.IO) { database.stickerDao().getPackByIdSync(identifier) }
        return buildStickerPackCursor(uri, listOfNotNull(pack))
    }

    private fun buildStickerPackCursor(uri: Uri, packs: List<StickerPackEntity>): Cursor {
        val cursor = MatrixCursor(
            arrayOf(
                WhatsAppConstants.STICKER_PACK_IDENTIFIER_IN_QUERY,
                WhatsAppConstants.STICKER_PACK_NAME_IN_QUERY,
                WhatsAppConstants.STICKER_PACK_PUBLISHER_IN_QUERY,
                WhatsAppConstants.STICKER_PACK_ICON_IN_QUERY,
                WhatsAppConstants.ANDROID_APP_DOWNLOAD_LINK_IN_QUERY,
                WhatsAppConstants.IOS_APP_DOWNLOAD_LINK_IN_QUERY,
                WhatsAppConstants.PUBLISHER_EMAIL,
                WhatsAppConstants.PUBLISHER_WEBSITE,
                WhatsAppConstants.PRIVACY_POLICY_WEBSITE,
                WhatsAppConstants.LICENSE_AGREEMENT_WEBSITE,
                WhatsAppConstants.IMAGE_DATA_VERSION,
                WhatsAppConstants.AVOID_CACHE,
                WhatsAppConstants.ANIMATED_STICKER_PACK
            )
        )
        for (pack in packs) {
            cursor.newRow().apply {
                add(pack.id)
                add(pack.name)
                add(pack.publisher)
                add(pack.trayImageFile)
                add("") // android_play_store_link
                add("") // ios_app_download_link
                add("") // publisher_email
                add("") // publisher_website
                add("") // privacy_policy_website
                add("") // license_agreement_website
                add(pack.imageDataVersion.toString())
                add(1) // avoid_cache = 1 so WhatsApp refreshes dynamically edited packs
                add(1) // animated_sticker_pack = 1 (all SoundStick packs are Animated WebP)
            }
        }
        context?.contentResolver?.let { cursor.setNotificationUri(it, uri) }
        return cursor
    }

    private fun getStickersForAStickerPack(uri: Uri): Cursor {
        val identifier = uri.lastPathSegment.orEmpty()
        val stickers = runBlocking(Dispatchers.IO) { database.stickerDao().getStickersForPackSync(identifier) }
        val cursor = MatrixCursor(
            arrayOf(
                WhatsAppConstants.STICKER_FILE_NAME_IN_QUERY,
                WhatsAppConstants.STICKER_FILE_EMOJI_IN_QUERY,
                WhatsAppConstants.STICKER_FILE_ACCESSIBILITY_TEXT_IN_QUERY
            )
        )
        for (sticker in stickers) {
            cursor.newRow().apply {
                add(sticker.animatedWebpFileName)
                add(sticker.emojis)
                add("") // accessibility text (optional)
            }
        }
        context?.contentResolver?.let { cursor.setNotificationUri(it, uri) }
        return cursor
    }

    companion object {
        private const val METADATA_CODE = 1
        private const val METADATA_CODE_FOR_SINGLE_PACK = 2
        private const val STICKERS_CODE = 3
        private const val STICKERS_ASSET_CODE = 4
    }
}
