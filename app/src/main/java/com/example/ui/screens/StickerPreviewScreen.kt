package com.example.ui.screens

import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.example.data.local.StickerEntity
import com.example.data.local.StickerPackWithStickers
import com.example.ui.components.AddToWhatsAppButton
import com.example.ui.components.HonestCompatibilityBanner
import com.example.ui.components.Media3StickerPlayerCard
import com.example.ui.components.StudioBadge
import com.example.ui.components.formatBytesReadable
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CharcoalBackground
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceElevated
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import java.io.File

@Composable
fun StickerPreviewScreen(
    sticker: StickerEntity?,
    packs: List<StickerPackWithStickers>,
    onBack: () -> Unit,
    onAddToWhatsAppClick: (String) -> Unit,
    onShareSoundStickerWithAudio: (StickerEntity) -> Unit,
    onShareAnimatedWebp: (StickerEntity) -> Unit,
    onSaveToGallery: (StickerEntity) -> Unit,
    onMoveToPack: (String, String) -> Unit,
    onDeleteSticker: (String) -> Unit
) {
    val context = LocalContext.current
    var previewTab by remember { mutableIntStateOf(0) } // 0 = Sound Sticker MP4, 1 = WhatsApp Animated WebP

    val animatedImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBackground),
        contentAlignment = Alignment.TopCenter
    ) {
        if (sticker == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Sticker not found", style = MaterialTheme.typography.titleLarge, color = InkPrimary)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(onClick = onBack) {
                    Text("Go Back", color = InkPrimary)
                }
            }
            return@Box
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("preview_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = InkPrimary
                            )
                        }
                        Column {
                            Text(
                                text = "STICKER PREVIEW",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldBright
                            )
                            Text(
                                text = sticker.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = InkPrimary
                            )
                        }
                    }

                    IconButton(
                        onClick = { onDeleteSticker(sticker.id) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_sticker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete sticker",
                            tint = CoralError
                        )
                    }
                }
            }

            // Format Preview Switcher (Sound Sticker MP4 vs Silent WhatsApp Animated WebP)
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = previewTab == 0,
                        onClick = { previewTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = EmeraldContainer,
                            activeContentColor = EmeraldOnContainer,
                            inactiveContainerColor = CharcoalSurface,
                            inactiveContentColor = InkSecondary
                        ),
                        modifier = Modifier.testTag("tab_sound_mp4")
                    ) {
                        Text("Sound Sticker (Audio)", style = MaterialTheme.typography.labelMedium)
                    }
                    SegmentedButton(
                        selected = previewTab == 1,
                        onClick = { previewTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = EmeraldContainer,
                            activeContentColor = EmeraldOnContainer,
                            inactiveContainerColor = CharcoalSurface,
                            inactiveContentColor = InkSecondary
                        ),
                        modifier = Modifier.testTag("tab_animated_webp")
                    ) {
                        Text("WhatsApp WebP (Silent)", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Visual Preview Card
            item {
                if (previewTab == 0) {
                    Media3StickerPlayerCard(
                        mediaUri = Uri.fromFile(File(sticker.soundVideoPath)),
                        hasAudio = sticker.hasOriginalAudio
                    )
                } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFF101518),
                        border = BorderStroke(1.5.dp, CharcoalOutline)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(File(sticker.animatedWebpPath))
                                    .crossfade(false)
                                    .build(),
                                imageLoader = animatedImageLoader,
                                contentDescription = "Animated WebP preview of ${sticker.title}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            )
                            StudioBadge(
                                text = "512×512 ANIMATED WEBP • SILENT",
                                icon = Icons.Filled.Animation,
                                containerColor = AmberContainer.copy(alpha = 0.9f),
                                contentColor = AmberOnContainer,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }

            // Primary Critical CTA: ADD TO WHATSAPP + Share Sound Sticker (With Original Audio)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AddToWhatsAppButton(
                        onClick = { onAddToWhatsAppClick(sticker.packId) },
                        testTag = "preview_add_to_whatsapp_button"
                    )

                    OutlinedButton(
                        onClick = { onShareSoundStickerWithAudio(sticker) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("preview_share_sound_mp4_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EmeraldPrimary)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = EmeraldBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (sticker.hasOriginalAudio) {
                                "Share Sound Sticker With Original Audio"
                            } else {
                                "Share Video Clip (MP4)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldBright
                        )
                    }

                    OutlinedButton(
                        onClick = { onSaveToGallery(sticker) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("preview_save_to_gallery_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EmeraldPrimary)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            tint = EmeraldBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Save & Open WhatsApp (Sound Sticker)",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldBright
                        )
                    }

                    OutlinedButton(
                        onClick = { onShareAnimatedWebp(sticker) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("preview_share_webp_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CharcoalOutline)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            tint = InkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Export Raw Animated WebP File",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                    }
                }
            }

            // Technical Inspection Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, CharcoalOutline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Verified Output Diagnostics",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        HorizontalDivider(color = CharcoalOutline)
                        DiagnosticRow(
                            label = "Original Audio Track",
                            value = if (sticker.hasOriginalAudio) {
                                "Preserved (${sticker.audioCodec})"
                            } else {
                                "None in source"
                            },
                            highlight = sticker.hasOriginalAudio
                        )
                        if (sticker.hasOriginalAudio) {
                            DiagnosticRow(
                                label = "Audio Format",
                                value = "${if (sticker.audioSampleRateHz > 0) "${sticker.audioSampleRateHz} Hz" else "Native"} • " +
                                    if (sticker.audioChannels == 1) "Mono" else "Stereo"
                            )
                        }
                        DiagnosticRow(
                            label = "Sound Sticker (MP4)",
                            value = "${formatTimeMs(sticker.durationMs)} • ${formatBytesReadable(sticker.soundVideoSizeBytes)}"
                        )
                        DiagnosticRow(
                            label = "WhatsApp Animated WebP",
                            value = "512×512 • ${formatBytesReadable(sticker.animatedWebpSizeBytes)} / 500 KB",
                            highlight = sticker.animatedWebpSizeBytes <= 500 * 1024
                        )
                        DiagnosticRow(
                            label = "Animation Cadence",
                            value = "${sticker.webpFrameCount} frames • ${sticker.webpFrameDurationMs} ms/frame"
                        )
                    }
                }
            }

            // Pack Assignment Selector
            if (packs.size > 1) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                        border = BorderStroke(1.dp, CharcoalOutline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Assigned Sticker Pack",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(packs, key = { it.pack.id }) { packItem ->
                                    val isCurrent = packItem.pack.id == sticker.packId
                                    FilterChip(
                                        selected = isCurrent,
                                        onClick = { onMoveToPack(sticker.id, packItem.pack.id) },
                                        label = { Text(packItem.pack.name) },
                                        leadingIcon = if (isCurrent) {
                                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = EmeraldContainer,
                                            selectedLabelColor = EmeraldOnContainer,
                                            containerColor = CharcoalSurfaceElevated,
                                            labelColor = InkSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                HonestCompatibilityBanner()
            }
        }
    }
}

@Composable
private fun DiagnosticRow(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlight) EmeraldBright else InkPrimary
        )
    }
}
