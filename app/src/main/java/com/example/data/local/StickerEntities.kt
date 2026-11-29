package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "sticker_packs")
data class StickerPackEntity(
    @PrimaryKey val id: String,
    val name: String,
    val publisher: String,
    val trayImageFile: String,
    val imageDataVersion: Int = 1,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "stickers",
    foreignKeys = [
        ForeignKey(
            entity = StickerPackEntity::class,
            parentColumns = ["id"],
            childColumns = ["packId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["packId"])]
)
data class StickerEntity(
    @PrimaryKey val id: String,
    val packId: String,
    val title: String,
    val emojis: String,
    val soundVideoPath: String,
    val animatedWebpFileName: String,
    val animatedWebpPath: String,
    val thumbnailPath: String,
    val durationMs: Long,
    val startMs: Long,
    val endMs: Long,
    val hasOriginalAudio: Boolean,
    val audioCodec: String,
    val audioSampleRateHz: Int,
    val audioChannels: Int,
    val soundVideoSizeBytes: Long,
    val animatedWebpSizeBytes: Long,
    val webpFrameCount: Int,
    val webpFrameDurationMs: Int,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class StickerPackWithStickers(
    @Embedded val pack: StickerPackEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "packId"
    )
    val stickers: List<StickerEntity>
)
