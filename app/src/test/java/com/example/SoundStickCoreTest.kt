package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.StickerDatabase
import com.example.data.local.StickerEntity
import com.example.data.local.StickerFileStorage
import com.example.data.local.StickerPackEntity
import com.example.data.local.StickerPackWithStickers
import com.example.media.AnimatedWebpMuxer
import com.example.whatsapp.StickerContentProvider
import com.example.whatsapp.ValidationSeverity
import com.example.whatsapp.WhatsAppConstants
import com.example.whatsapp.WhatsAppShareHelper
import com.example.whatsapp.WhatsAppStickerValidator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SoundStickCoreTest {

    /**
     * Builds a minimal valid single-frame RIFF WEBP (VP8L bitstream) for deterministic JVM tests
     * without relying on hardware graphics drivers.
     */
    private fun createMinimalSingleFrameWebp(): ByteArray {
        val vp8lPayload = byteArrayOf(0x2F, 0x00, 0x00, 0x00, 0x10, 0x07, 0x10, 0x11)
        val out = ByteArrayOutputStream()
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        val riffSize = 4 + 8 + vp8lPayload.size
        out.write(riffSize and 0xFF)
        out.write((riffSize ushr 8) and 0xFF)
        out.write((riffSize ushr 16) and 0xFF)
        out.write((riffSize ushr 24) and 0xFF)
        out.write("WEBP".toByteArray(Charsets.US_ASCII))
        out.write("VP8L".toByteArray(Charsets.US_ASCII))
        out.write(vp8lPayload.size and 0xFF)
        out.write((vp8lPayload.size ushr 8) and 0xFF)
        out.write((vp8lPayload.size ushr 16) and 0xFF)
        out.write((vp8lPayload.size ushr 24) and 0xFF)
        out.write(vp8lPayload)
        return out.toByteArray()
    }

    @Test
    fun animatedWebpMuxer_producesSpecCompliant512x512AnimatedWebp() {
        val singleFrame = createMinimalSingleFrameWebp()
        val frames = List(6) { singleFrame }
        val animatedBytes = AnimatedWebpMuxer.muxEncodedFrames(
            singleFrameWebpPayloads = frames,
            canvasWidth = 512,
            canvasHeight = 512,
            frameDurationMs = 120
        )

        val inspection = AnimatedWebpMuxer.inspectAnimatedWebp(animatedBytes)
        assertTrue("Expected valid RIFF/WEBP header", inspection.isValidRiffWebp)
        assertTrue("Expected VP8X animation flag", inspection.hasVp8xAnimationFlag)
        assertTrue("Expected ANIM chunk", inspection.hasAnimChunk)
        assertEquals(512, inspection.canvasWidth)
        assertEquals(512, inspection.canvasHeight)
        assertEquals(6, inspection.frameCount)
        assertEquals(120, inspection.minFrameDurationMs)
        assertEquals(720, inspection.totalDurationMs)
        assertTrue("Must meet WhatsApp Animated WebP spec", inspection.meetsWhatsAppAnimatedSpec)
    }

    @Test
    fun validator_enforcesMinimumThreeStickers_andIncludesHonestAudioNotice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = StickerFileStorage(context)
        val validator = WhatsAppStickerValidator(context, storage)

        val packId = "pack_test_validator"
        storage.writeDefaultTrayIcon(packId)

        val validAnimatedBytes = AnimatedWebpMuxer.muxEncodedFrames(
            singleFrameWebpPayloads = List(4) { createMinimalSingleFrameWebp() },
            canvasWidth = 512,
            canvasHeight = 512,
            frameDurationMs = 100
        )

        val webpFile = storage.getAnimatedWebpFile(packId, "sticker_1.webp")
        webpFile.writeBytes(validAnimatedBytes)

        val singleSticker = StickerEntity(
            id = "s1",
            packId = packId,
            title = "Laugh Clip",
            emojis = "😂,🔊",
            soundVideoPath = File(storage.soundStickersRoot, "s1.mp4").absolutePath,
            animatedWebpFileName = "sticker_1.webp",
            animatedWebpPath = webpFile.absolutePath,
            thumbnailPath = storage.getTrayIconFile(packId).absolutePath,
            durationMs = 400L,
            startMs = 0L,
            endMs = 400L,
            hasOriginalAudio = true,
            audioCodec = "audio/mp4a-latm",
            audioSampleRateHz = 44100,
            audioChannels = 2,
            soundVideoSizeBytes = 120_000L,
            animatedWebpSizeBytes = validAnimatedBytes.size.toLong(),
            webpFrameCount = 4,
            webpFrameDurationMs = 100
        )

        val packEntity = StickerPackEntity(
            id = packId,
            name = "Test Pack",
            publisher = "SoundStick",
            trayImageFile = StickerFileStorage.DEFAULT_TRAY_FILE
        )

        val report = validator.validatePack(
            StickerPackWithStickers(pack = packEntity, stickers = listOf(singleSticker))
        )

        assertFalse("Pack with only 1 sticker must be blocked", report.canAddSilentAnimatedPackToWhatsApp)
        val countCheck = report.checks.first { it.id == "pack_count" }
        assertEquals(ValidationSeverity.ERROR, countCheck.severity)

        val webpCheck = report.checks.first { it.id == "webp_specs" }
        assertEquals(ValidationSeverity.PASS, webpCheck.severity)

        val audioNotice = report.checks.first { it.id == "audio_limitation" }
        assertEquals(ValidationSeverity.WARNING, audioNotice.severity)
        assertTrue(audioNotice.detail.contains("silent Animated WebP", ignoreCase = true))
        assertEquals(1, report.audioStickerCount)
    }

    @Test
    fun stickerContentProvider_servesOfficialWhatsAppColumnsAndAssets() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db = StickerDatabase.getInstance(context)
            val storage = StickerFileStorage(context)

            val packId = "pack_provider_check"
            storage.writeDefaultTrayIcon(packId)

            val validAnimatedBytes = AnimatedWebpMuxer.muxEncodedFrames(
                singleFrameWebpPayloads = List(3) { createMinimalSingleFrameWebp() },
                canvasWidth = 512,
                canvasHeight = 512,
                frameDurationMs = 100
            )
            val webpFile = storage.getAnimatedWebpFile(packId, "clip_01.webp")
            webpFile.writeBytes(validAnimatedBytes)

            db.stickerDao().insertPack(
                StickerPackEntity(
                    id = packId,
                    name = "Studio Clips",
                    publisher = "SoundStick Creator",
                    trayImageFile = StickerFileStorage.DEFAULT_TRAY_FILE,
                    imageDataVersion = 3
                )
            )
            db.stickerDao().insertSticker(
                StickerEntity(
                    id = "clip_01",
                    packId = packId,
                    title = "Clip 01",
                    emojis = "🔊,🎬",
                    soundVideoPath = File(storage.soundStickersRoot, "clip_01.mp4").absolutePath,
                    animatedWebpFileName = "clip_01.webp",
                    animatedWebpPath = webpFile.absolutePath,
                    thumbnailPath = storage.getTrayIconFile(packId).absolutePath,
                    durationMs = 300L,
                    startMs = 0L,
                    endMs = 300L,
                    hasOriginalAudio = true,
                    audioCodec = "audio/mp4a-latm",
                    audioSampleRateHz = 48000,
                    audioChannels = 2,
                    soundVideoSizeBytes = 50_000L,
                    animatedWebpSizeBytes = validAnimatedBytes.size.toLong(),
                    webpFrameCount = 3,
                    webpFrameDurationMs = 100
                )
            )

            val provider = Robolectric.setupContentProvider(
                StickerContentProvider::class.java,
                WhatsAppConstants.CONTENT_PROVIDER_AUTHORITY
            )

            val metadataUri = Uri.parse(
                "content://${WhatsAppConstants.CONTENT_PROVIDER_AUTHORITY}/${WhatsAppConstants.METADATA}/$packId"
            )
            provider.query(metadataUri, null, null, null, null)!!.use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(
                    packId,
                    cursor.getString(cursor.getColumnIndexOrThrow(WhatsAppConstants.STICKER_PACK_IDENTIFIER_IN_QUERY))
                )
                assertEquals(
                    "Studio Clips",
                    cursor.getString(cursor.getColumnIndexOrThrow(WhatsAppConstants.STICKER_PACK_NAME_IN_QUERY))
                )
                assertEquals(
                    "3",
                    cursor.getString(cursor.getColumnIndexOrThrow(WhatsAppConstants.IMAGE_DATA_VERSION))
                )
                assertEquals(
                    1,
                    cursor.getInt(cursor.getColumnIndexOrThrow(WhatsAppConstants.ANIMATED_STICKER_PACK))
                )
                assertEquals(
                    1,
                    cursor.getInt(cursor.getColumnIndexOrThrow(WhatsAppConstants.AVOID_CACHE))
                )
            }

            val stickersUri = Uri.parse(
                "content://${WhatsAppConstants.CONTENT_PROVIDER_AUTHORITY}/${WhatsAppConstants.STICKERS}/$packId"
            )
            provider.query(stickersUri, null, null, null, null)!!.use { cursor ->
                assertEquals(1, cursor.count)
                assertTrue(cursor.moveToFirst())
                assertEquals(
                    "clip_01.webp",
                    cursor.getString(cursor.getColumnIndexOrThrow(WhatsAppConstants.STICKER_FILE_NAME_IN_QUERY))
                )
                assertEquals(
                    "🔊,🎬",
                    cursor.getString(cursor.getColumnIndexOrThrow(WhatsAppConstants.STICKER_FILE_EMOJI_IN_QUERY))
                )
            }

            val assetUri = Uri.parse(
                "content://${WhatsAppConstants.CONTENT_PROVIDER_AUTHORITY}/${WhatsAppConstants.STICKERS_ASSET}/$packId/clip_01.webp"
            )
            val afd = provider.openAssetFile(assetUri, "r")
            assertNotNull("Expected valid AssetFileDescriptor for Animated WebP", afd)
            afd?.close()
        }
    }

    @Test
    fun shareHelper_buildsOfficialWhatsAppEnableStickerPackIntent() {
        val intent = WhatsAppShareHelper.createAddStickerPackIntent(
            packId = "pack_123",
            packName = "My Pack",
            targetPackage = WhatsAppConstants.CONSUMER_WHATSAPP_PACKAGE
        )
        assertEquals(WhatsAppConstants.ACTION_ENABLE_STICKER_PACK, intent.action)
        assertEquals("pack_123", intent.getStringExtra(WhatsAppConstants.EXTRA_STICKER_PACK_ID))
        assertEquals("My Pack", intent.getStringExtra(WhatsAppConstants.EXTRA_STICKER_PACK_NAME))
        assertEquals(
            WhatsAppConstants.CONTENT_PROVIDER_AUTHORITY,
            intent.getStringExtra(WhatsAppConstants.EXTRA_STICKER_PACK_AUTHORITY)
        )
        assertEquals(WhatsAppConstants.CONSUMER_WHATSAPP_PACKAGE, intent.`package`)
    }
}
