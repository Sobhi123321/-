package com.example.data.repository

import android.graphics.BitmapFactory
import com.example.data.local.StickerDao
import com.example.data.local.StickerEntity
import com.example.data.local.StickerFileStorage
import com.example.data.local.StickerPackEntity
import com.example.data.local.StickerPackWithStickers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class StickerRepository(
    private val dao: StickerDao,
    val storage: StickerFileStorage
) {
    val packsWithStickers: Flow<List<StickerPackWithStickers>> = dao.observePacksWithStickers()
    val allStickers: Flow<List<StickerEntity>> = dao.observeAllStickers()

    fun observeSticker(stickerId: String): Flow<StickerEntity?> = dao.observeStickerById(stickerId)
    fun observePack(packId: String): Flow<StickerPackWithStickers?> = dao.observePackWithStickers(packId)

    /**
     * Ensures there is always at least one empty user pack available so newly converted
     * sound stickers have a default destination without pre-seeding any fake stickers.
     */
    suspend fun ensureDefaultPackExists(): StickerPackEntity = withContext(Dispatchers.IO) {
        val existing = dao.getAllPacks()
        if (existing.isNotEmpty()) {
            val first = existing.first()
            storage.writeDefaultTrayIcon(first.id, first.trayImageFile)
            return@withContext first
        }
        createPack(name = "My Sound Stickers", publisher = "SoundStick Creator")
    }

    suspend fun createPack(name: String, publisher: String): StickerPackEntity =
        withContext(Dispatchers.IO) {
            val cleanName = name.trim().ifEmpty { "Untitled Pack" }.take(128)
            val cleanPublisher = publisher.trim().ifEmpty { "SoundStick Creator" }.take(128)
            val id = "pack_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val now = System.currentTimeMillis()
            val entity = StickerPackEntity(
                id = id,
                name = cleanName,
                publisher = cleanPublisher,
                trayImageFile = StickerFileStorage.DEFAULT_TRAY_FILE,
                imageDataVersion = 1,
                createdAtMs = now,
                updatedAtMs = now
            )
            storage.writeDefaultTrayIcon(id, entity.trayImageFile)
            dao.insertPack(entity)
            entity
        }

    suspend fun renamePack(packId: String, newName: String, newPublisher: String? = null) =
        withContext(Dispatchers.IO) {
            val current = dao.getPackWithStickers(packId)?.pack ?: return@withContext
            val updated = current.copy(
                name = newName.trim().ifEmpty { current.name }.take(128),
                publisher = newPublisher?.trim()?.ifEmpty { current.publisher }?.take(128)
                    ?: current.publisher,
                imageDataVersion = current.imageDataVersion + 1,
                updatedAtMs = System.currentTimeMillis()
            )
            dao.updatePack(updated)
        }

    suspend fun deletePack(packId: String) = withContext(Dispatchers.IO) {
        val packWithStickers = dao.getPackWithStickers(packId)
        packWithStickers?.stickers?.forEach { storage.deleteStickerFiles(it) }
        storage.deletePackDirectory(packId)
        dao.deletePackById(packId)
    }

    suspend fun saveSticker(sticker: StickerEntity) = withContext(Dispatchers.IO) {
        dao.insertSticker(sticker)
        val pack = dao.getPackWithStickers(sticker.packId)
        // Update pack tray icon using the first sticker's thumbnail if this is the first sticker
        if (pack != null && pack.stickers.size <= 1) {
            val thumbFile = File(sticker.thumbnailPath)
            if (thumbFile.exists()) {
                BitmapFactory.decodeFile(thumbFile.absolutePath)?.let { bmp ->
                    storage.writeTrayIconFromBitmap(sticker.packId, bmp, pack.pack.trayImageFile)
                    bmp.recycle()
                }
            }
        }
        dao.bumpPackVersion(sticker.packId)
    }

    suspend fun moveStickerToPack(stickerId: String, targetPackId: String) =
        withContext(Dispatchers.IO) {
            val sticker = dao.getStickerById(stickerId) ?: return@withContext
            if (sticker.packId == targetPackId) return@withContext
            val oldPackId = sticker.packId
            val oldWebpFile = File(sticker.animatedWebpPath)
            val newWebpFile = storage.copyFileToPack(
                sourceFile = oldWebpFile,
                targetPackId = targetPackId,
                fileName = sticker.animatedWebpFileName
            )
            if (oldWebpFile.absolutePath != newWebpFile.absolutePath) {
                runCatching { oldWebpFile.delete() }
            }
            dao.updateSticker(
                sticker.copy(
                    packId = targetPackId,
                    animatedWebpPath = newWebpFile.absolutePath
                )
            )
            dao.bumpPackVersion(oldPackId)
            dao.bumpPackVersion(targetPackId)
        }

    suspend fun deleteSticker(stickerId: String) = withContext(Dispatchers.IO) {
        val sticker = dao.getStickerById(stickerId) ?: return@withContext
        storage.deleteStickerFiles(sticker)
        dao.deleteStickerById(stickerId)
        dao.bumpPackVersion(sticker.packId)
    }

    suspend fun getPackWithStickers(packId: String): StickerPackWithStickers? =
        withContext(Dispatchers.IO) {
            dao.getPackWithStickers(packId)
        }

    suspend fun getSticker(stickerId: String): StickerEntity? = withContext(Dispatchers.IO) {
        dao.getStickerById(stickerId)
    }
}
