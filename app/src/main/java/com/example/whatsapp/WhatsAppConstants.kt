package com.example.whatsapp

import com.example.BuildConfig

/**
 * Exact constants matching WhatsApp's official third-party Android sticker specification
 * (github.com/WhatsApp/stickers).
 */
object WhatsAppConstants {
    const val CONSUMER_WHATSAPP_PACKAGE = "com.whatsapp"
    const val SMB_WHATSAPP_PACKAGE = "com.whatsapp.w4b"

    const val ACTION_ENABLE_STICKER_PACK = "com.whatsapp.intent.action.ENABLE_STICKER_PACK"
    const val EXTRA_STICKER_PACK_ID = "sticker_pack_id"
    const val EXTRA_STICKER_PACK_AUTHORITY = "sticker_pack_authority"
    const val EXTRA_STICKER_PACK_NAME = "sticker_pack_name"

    val CONTENT_PROVIDER_AUTHORITY: String
        get() = "${BuildConfig.APPLICATION_ID}.stickercontentprovider"

    val FILE_PROVIDER_AUTHORITY: String
        get() = "${BuildConfig.APPLICATION_ID}.fileprovider"

    // Exact ContentProvider column names expected by WhatsApp
    const val STICKER_PACK_IDENTIFIER_IN_QUERY = "sticker_pack_identifier"
    const val STICKER_PACK_NAME_IN_QUERY = "sticker_pack_name"
    const val STICKER_PACK_PUBLISHER_IN_QUERY = "sticker_pack_publisher"
    const val STICKER_PACK_ICON_IN_QUERY = "sticker_pack_icon"
    const val ANDROID_APP_DOWNLOAD_LINK_IN_QUERY = "android_play_store_link"
    const val IOS_APP_DOWNLOAD_LINK_IN_QUERY = "ios_app_download_link"
    const val PUBLISHER_EMAIL = "sticker_pack_publisher_email"
    const val PUBLISHER_WEBSITE = "sticker_pack_publisher_website"
    const val PRIVACY_POLICY_WEBSITE = "sticker_pack_privacy_policy_website"
    const val LICENSE_AGREEMENT_WEBSITE = "sticker_pack_license_agreement_website"
    const val IMAGE_DATA_VERSION = "image_data_version"
    const val AVOID_CACHE = "whatsapp_will_not_cache_stickers"
    const val ANIMATED_STICKER_PACK = "animated_sticker_pack"

    const val STICKER_FILE_NAME_IN_QUERY = "sticker_file_name"
    // Official column names from WhatsApp's sample StickerContentProvider:
    // "sticker_emoji" (NOT "sticker_file_emoji") and "sticker_accessibility_text".
    const val STICKER_FILE_EMOJI_IN_QUERY = "sticker_emoji"
    const val STICKER_FILE_ACCESSIBILITY_TEXT_IN_QUERY = "sticker_accessibility_text"

    // ContentProvider URI paths
    const val METADATA = "metadata"
    const val STICKERS = "stickers"
    const val STICKERS_ASSET = "stickers_asset"

    // Official WhatsApp sticker pack limits
    const val MIN_STICKERS_PER_PACK = 3
    const val MAX_STICKERS_PER_PACK = 30
    const val STICKER_DIMENSION_PX = 512
    const val MAX_ANIMATED_WEBP_BYTES = 500 * 1024
    const val TRAY_ICON_DIMENSION_PX = 96
    const val MAX_TRAY_ICON_BYTES = 50 * 1024
    const val MAX_ANIMATED_DURATION_MS = 10_000
    const val MIN_FRAME_DURATION_MS = 8

    // Whitelist check URI constants
    const val WHITELIST_QUERY_PATH = "is_whitelisted"
    const val QUERY_PARAM_AUTHORITY = "authority"
    const val QUERY_PARAM_IDENTIFIER = "identifier"
    const val QUERY_RESULT_COLUMN_NAME = "result"

    /**
     * Explicit honest capability flag derived from WhatsApp's official third-party sticker API:
     * WhatsApp's ContentProvider API supports static WebP and silent Animated WebP packs only.
     * It does NOT currently provide a third-party import schema for stickers with embedded audio.
     */
    const val THIRD_PARTY_AUDIO_STICKER_IMPORT_SUPPORTED = false
}
