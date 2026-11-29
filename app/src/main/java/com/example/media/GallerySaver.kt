package com.example.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File

/**
 * Saves a Sound Sticker MP4 (with its original audio intact) into the phone's gallery
 * so it can be picked inside WhatsApp's own "Create sticker" editor, which is currently the
 * only way to make a real WhatsApp sound sticker.
 */
object GallerySaver {

    const val GALLERY_FOLDER = "SoundStick"

    fun saveVideoToGallery(context: Context, source: File, displayName: String): Result<Uri> =
        runCatching {
            require(source.exists() && source.length() > 0L) {
                "Sound sticker MP4 file is missing on disk."
            }
            require(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                "Saving to the gallery needs Android 10 or newer. Use the Share button instead."
            }

            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/$GALLERY_FOLDER")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create a gallery entry.")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Could not open the gallery file for writing.")

                val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
            uri
        }
}
