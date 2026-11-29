package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StickerDao {

    @Transaction
    @Query("SELECT * FROM sticker_packs ORDER BY updatedAtMs DESC")
    fun observePacksWithStickers(): Flow<List<StickerPackWithStickers>>

    @Transaction
    @Query("SELECT * FROM sticker_packs WHERE id = :packId LIMIT 1")
    fun observePackWithStickers(packId: String): Flow<StickerPackWithStickers?>

    @Query("SELECT * FROM stickers ORDER BY createdAtMs DESC")
    fun observeAllStickers(): Flow<List<StickerEntity>>

    @Query("SELECT * FROM stickers WHERE id = :stickerId LIMIT 1")
    fun observeStickerById(stickerId: String): Flow<StickerEntity?>

    @Query("SELECT * FROM sticker_packs ORDER BY updatedAtMs DESC")
    suspend fun getAllPacks(): List<StickerPackEntity>

    @Transaction
    @Query("SELECT * FROM sticker_packs WHERE id = :packId LIMIT 1")
    suspend fun getPackWithStickers(packId: String): StickerPackWithStickers?

    @Query("SELECT * FROM stickers WHERE id = :stickerId LIMIT 1")
    suspend fun getStickerById(stickerId: String): StickerEntity?

    // Synchronous queries used strictly by StickerContentProvider (called on binder threads by WhatsApp)
    @Query("SELECT * FROM sticker_packs ORDER BY createdAtMs ASC")
    fun getAllPacksSync(): List<StickerPackEntity>

    @Query("SELECT * FROM sticker_packs WHERE id = :packId LIMIT 1")
    fun getPackByIdSync(packId: String): StickerPackEntity?

    @Query("SELECT * FROM stickers WHERE packId = :packId ORDER BY createdAtMs ASC")
    fun getStickersForPackSync(packId: String): List<StickerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPack(pack: StickerPackEntity)

    @Update
    suspend fun updatePack(pack: StickerPackEntity)

    @Query("DELETE FROM sticker_packs WHERE id = :packId")
    suspend fun deletePackById(packId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSticker(sticker: StickerEntity)

    @Update
    suspend fun updateSticker(sticker: StickerEntity)

    @Query("DELETE FROM stickers WHERE id = :stickerId")
    suspend fun deleteStickerById(stickerId: String)

    @Query(
        "UPDATE sticker_packs SET imageDataVersion = imageDataVersion + 1, updatedAtMs = :now WHERE id = :packId"
    )
    suspend fun bumpPackVersion(packId: String, now: Long = System.currentTimeMillis())
}
