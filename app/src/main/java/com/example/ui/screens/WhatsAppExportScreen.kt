package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.StickerEntity
import com.example.data.local.StickerPackWithStickers
import com.example.ui.components.AddToWhatsAppButton
import com.example.ui.components.HonestCompatibilityBanner
import com.example.ui.components.StudioBadge
import com.example.ui.components.formatBytesReadable
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CharcoalBackground
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceElevated
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.viewmodel.ExportFeedbackBanner
import com.example.whatsapp.PackValidationReport
import com.example.whatsapp.ValidationCheckItem
import com.example.whatsapp.ValidationSeverity
import java.io.File

@Composable
fun WhatsAppExportScreen(
    packs: List<StickerPackWithStickers>,
    selectedPackId: String?,
    validationReport: PackValidationReport?,
    feedbackBanner: ExportFeedbackBanner?,
    onSelectPack: (String) -> Unit,
    onRefreshValidation: () -> Unit,
    onAddToWhatsAppClick: (StickerPackWithStickers) -> Unit,
    onShareSoundStickerWithAudio: (StickerEntity) -> Unit,
    onOpenSticker: (String) -> Unit,
    onDismissFeedback: () -> Unit
) {
    val activePack = packs.firstOrNull { it.pack.id == selectedPackId } ?: packs.firstOrNull()

    LaunchedEffect(activePack?.pack?.id, activePack?.stickers?.size) {
        activePack?.pack?.id?.let { onSelectPack(it) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBackground),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "OFFICIAL INTEGRATION",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldBright
                        )
                        Text(
                            text = "WhatsApp Export",
                            style = MaterialTheme.typography.headlineMedium,
                            color = InkPrimary
                        )
                    }
                    IconButton(
                        onClick = onRefreshValidation,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("refresh_validation_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Re-validate pack",
                            tint = InkSecondary
                        )
                    }
                }
            }

            // Live WhatsApp Return Result Banner (Success / Error / Cancelled)
            if (feedbackBanner != null) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_feedback_banner"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (feedbackBanner.isSuccess) EmeraldContainer else CoralContainer
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (feedbackBanner.isSuccess) EmeraldPrimary else CoralError
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (feedbackBanner.isSuccess) {
                                    Icons.Filled.Verified
                                } else {
                                    Icons.Filled.ErrorOutline
                                },
                                contentDescription = null,
                                tint = if (feedbackBanner.isSuccess) EmeraldBright else CoralError,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = feedbackBanner.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (feedbackBanner.isSuccess) EmeraldOnContainer else CoralOnContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = feedbackBanner.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (feedbackBanner.isSuccess) {
                                        EmeraldOnContainer.copy(alpha = 0.9f)
                                    } else {
                                        CoralOnContainer.copy(alpha = 0.9f)
                                    }
                                )
                            }
                            IconButton(
                                onClick = onDismissFeedback,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss",
                                    tint = if (feedbackBanner.isSuccess) EmeraldOnContainer else CoralOnContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Pack Selector Chips
            if (packs.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SELECT STICKER PACK TO VALIDATE",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(packs, key = { it.pack.id }) { packItem ->
                                val selected = packItem.pack.id == activePack?.pack?.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectPack(packItem.pack.id) },
                                    label = {
                                        Text("${packItem.pack.name} (${packItem.stickers.size})")
                                    },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldContainer,
                                        selectedLabelColor = EmeraldOnContainer,
                                        containerColor = CharcoalSurface,
                                        labelColor = InkSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // CRITICAL FEATURE: Prominent Functional ADD TO WHATSAPP Card
            if (activePack != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activePack.pack.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = InkPrimary
                                    )
                                    Text(
                                        text = "${activePack.stickers.size} animated sticker(s) • Provider v${activePack.pack.imageDataVersion}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = InkSecondary
                                    )
                                }
                                if (validationReport?.isAlreadyAddedInWhatsApp == true) {
                                    StudioBadge(
                                        text = "IN WHATSAPP",
                                        icon = Icons.Filled.Verified
                                    )
                                }
                            }

                            AddToWhatsAppButton(
                                onClick = { onAddToWhatsAppClick(activePack) },
                                enabled = true,
                                testTag = "export_add_to_whatsapp_button"
                            )

                            Text(
                                text = "Uses WhatsApp's official ENABLE_STICKER_PACK intent & StickerContentProvider. Shows an explicit audio compatibility consent step before launching WhatsApp.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                    }
                }
            }

            // Real Validation Checklist
            if (validationReport != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                        border = BorderStroke(1.dp, CharcoalOutline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Pre-Flight Validation Checklist",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary
                            )
                            HorizontalDivider(color = CharcoalOutline)
                            validationReport.checks.forEach { check ->
                                ValidationRow(check = check)
                            }
                        }
                    }
                }
            }

            // Separate Sound-Preserved Export Section (Original Audio MP4)
            if (activePack != null && activePack.stickers.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Share Sound Stickers With Original Audio",
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary
                        )
                        Text(
                            text = "Keep your original synchronized audio intact by sharing individual 512×512 MP4 sound stickers directly to WhatsApp chats.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }

                items(activePack.stickers, key = { it.id }) { sticker ->
                    SoundStickerShareRow(
                        sticker = sticker,
                        onPreview = { onOpenSticker(sticker.id) },
                        onShareAudio = { onShareSoundStickerWithAudio(sticker) }
                    )
                }
            }

            item {
                HonestCompatibilityBanner()
            }
        }
    }
}

@Composable
private fun ValidationRow(check: ValidationCheckItem) {
    val (icon, tint) = when (check.severity) {
        ValidationSeverity.PASS -> Icons.Filled.CheckCircle to EmeraldBright
        ValidationSeverity.WARNING -> Icons.Filled.WarningAmber to AmberWarning
        ValidationSeverity.ERROR -> Icons.Filled.ErrorOutline to CoralError
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("validation_check_${check.id}"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = check.severity.name,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = check.title,
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary
            )
            Text(
                text = check.detail,
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
        }
    }
}

@Composable
private fun SoundStickerShareRow(
    sticker: StickerEntity,
    onPreview: () -> Unit,
    onShareAudio: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPreview),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(1.dp, CharcoalOutline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AsyncImage(
                model = File(sticker.thumbnailPath),
                contentDescription = sticker.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CharcoalSurfaceElevated)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = sticker.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (sticker.hasOriginalAudio) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Audio preserved",
                            tint = EmeraldBright,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = "${formatTimeMs(sticker.durationMs)} • MP4 ${formatBytesReadable(sticker.soundVideoSizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
            }
            OutlinedButton(
                onClick = onShareAudio,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EmeraldPrimary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(40.dp)
                    .testTag("share_audio_sticker_${sticker.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = null,
                    tint = EmeraldBright,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Share Audio",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldBright
                )
            }
        }
    }
}
