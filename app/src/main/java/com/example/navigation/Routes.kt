package com.example.navigation

import kotlinx.serialization.Serializable

sealed interface SoundStickRoute {
    @Serializable
    data object Home : SoundStickRoute

    @Serializable
    data object ImportVideo : SoundStickRoute

    @Serializable
    data object VideoEditor : SoundStickRoute

    @Serializable
    data class StickerPreview(val stickerId: String) : SoundStickRoute

    @Serializable
    data object MyPacks : SoundStickRoute

    @Serializable
    data class WhatsAppExport(val packId: String? = null) : SoundStickRoute
}
