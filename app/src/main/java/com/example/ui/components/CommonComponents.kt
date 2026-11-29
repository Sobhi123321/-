package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CharcoalOutline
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
import com.example.whatsapp.PackValidationReport
import java.util.Locale
import kotlin.math.roundToInt

fun formatTimeMs(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = (safeMs % 1000L) / 100L
    return String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
}

fun formatBytesReadable(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}

@Composable
fun StudioBadge(
    text: String,
    icon: ImageVector,
    containerColor: Color = EmeraldContainer,
    contentColor: Color = EmeraldOnContainer,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AddToWhatsAppButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    testTag: String = "add_to_whatsapp_button"
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = EmeraldPrimary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = CharcoalSurfaceElevated,
            disabledContentColor = InkMuted
        ),
        contentPadding = PaddingValues(horizontal = 20.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Send,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "ADD TO WHATSAPP",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun HonestCompatibilityBanner(
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AmberContainer.copy(alpha = 0.65f)),
        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = "Compatibility info",
                tint = AmberWarning,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "WhatsApp Sticker API vs. Sound Stickers",
                    style = MaterialTheme.typography.titleSmall,
                    color = AmberOnContainer,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "WhatsApp's official third-party sticker pack API only supports silent 512×512 Animated WebP packs—not embedded audio. SoundStick preserves your original audio in a synchronized MP4 Sound Sticker for direct WhatsApp sharing, and only exports a silent Animated WebP pack with your explicit consent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberOnContainer.copy(alpha = 0.9f)
                )
            }
        }
    }
}

/**
 * Interactive dual-handle video trim timeline rendering real video filmstrip frames
 * alongside the real extracted audio energy waveform envelope.
 */
@Composable
fun VideoTrimTimeline(
    durationMs: Long,
    startMs: Long,
    endMs: Long,
    playheadMs: Long,
    filmstripFrames: List<Bitmap>,
    audioWaveform: List<Float>,
    hasAudio: Boolean,
    onRangeChange: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val latestStart by rememberUpdatedState(startMs)
    val latestEnd by rememberUpdatedState(endMs)
    val latestCallback by rememberUpdatedState(onRangeChange)
    val density = LocalDensity.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "IN ${formatTimeMs(startMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldBright
            )
            StudioBadge(
                text = "CLIP ${formatTimeMs(endMs - startMs)} / 10.0s MAX",
                icon = Icons.Filled.GraphicEq
            )
            Text(
                text = "OUT ${formatTimeMs(endMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldBright
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(CharcoalSurfaceElevated)
                .border(1.dp, CharcoalOutline, RoundedCornerShape(14.dp))
                .testTag("video_trim_timeline")
        ) {
            val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val handleWidthDp = 24.dp
            val handleWidthPx = with(density) { handleWidthDp.toPx() }
            val trackWidthPx = (totalWidthPx - handleWidthPx).coerceAtLeast(1f)

            val startFraction = (startMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            val endFraction = (endMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            val playheadFraction = (playheadMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

            val startX = startFraction * trackWidthPx
            val endX = endFraction * trackWidthPx

            // Layer 1: Filmstrip + Real Audio Waveform
            Column(modifier = Modifier.fillMaxSize()) {
                // Top 62dp: Real Video Frames
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .background(Color(0xFF0C1012))
                ) {
                    if (filmstripFrames.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Extracting filmstrip frames...",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted
                            )
                        }
                    } else {
                        filmstripFrames.forEach { bitmap ->
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }

                // Bottom 42dp: Real Extracted Audio Waveform
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color(0xFF101619))
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (!hasAudio) {
                        Text(
                            text = "No audio track detected in source video",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkMuted
                        )
                    } else if (audioWaveform.isEmpty()) {
                        Text(
                            text = "Analyzing original audio waveform...",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                    } else {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val count = audioWaveform.size
                            val step = size.width / count.toFloat()
                            val barWidth = (step * 0.56f).coerceAtLeast(2f)
                            audioWaveform.forEachIndexed { idx, amp ->
                                val barFraction = idx.toFloat() / count.toFloat()
                                val inRange = barFraction in startFraction..endFraction
                                val barHeight = (size.height * amp).coerceAtLeast(4f)
                                val top = (size.height - barHeight) / 2f
                                drawRoundRect(
                                    color = if (inRange) EmeraldPrimary else InkMuted.copy(alpha = 0.35f),
                                    topLeft = Offset(idx * step + (step - barWidth) / 2f, top),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                                )
                            }
                        }
                    }
                }
            }

            // Layer 2: Dimmed outside regions + active emerald selection frame + playhead
            Canvas(modifier = Modifier.fillMaxSize()) {
                val leftEdge = startX + handleWidthPx / 2f
                val rightEdge = endX + handleWidthPx / 2f

                // Left scrim
                if (leftEdge > 0f) {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.62f),
                        topLeft = Offset.Zero,
                        size = Size(leftEdge, size.height)
                    )
                }
                // Right scrim
                if (rightEdge < size.width) {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.62f),
                        topLeft = Offset(rightEdge, 0f),
                        size = Size(size.width - rightEdge, size.height)
                    )
                }
                // Top & bottom emerald rails
                drawRect(
                    color = EmeraldPrimary,
                    topLeft = Offset(leftEdge, 0f),
                    size = Size((rightEdge - leftEdge).coerceAtLeast(0f), 3.dp.toPx())
                )
                drawRect(
                    color = EmeraldPrimary,
                    topLeft = Offset(leftEdge, size.height - 3.dp.toPx()),
                    size = Size((rightEdge - leftEdge).coerceAtLeast(0f), 3.dp.toPx())
                )
                // Playhead line
                val playX = (playheadFraction * trackWidthPx) + handleWidthPx / 2f
                drawLine(
                    color = Color.White,
                    start = Offset(playX, 0f),
                    end = Offset(playX, size.height),
                    strokeWidth = 2.dp.toPx()
                )
            }

            // Layer 3: Start Trim Handle
            Box(
                modifier = Modifier
                    .offset { IntOffset(startX.roundToInt(), 0) }
                    .width(handleWidthDp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp))
                    .background(EmeraldPrimary)
                    .pointerInput(safeDuration, trackWidthPx) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val deltaMs = ((dragAmount / trackWidthPx) * safeDuration).toLong()
                            latestCallback(latestStart + deltaMs, latestEnd)
                        }
                    }
                    .testTag("trim_start_handle"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF031F16))
                )
            }

            // Layer 4: End Trim Handle
            Box(
                modifier = Modifier
                    .offset { IntOffset(endX.roundToInt(), 0) }
                    .width(handleWidthDp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                    .background(EmeraldPrimary)
                    .pointerInput(safeDuration, trackWidthPx) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val deltaMs = ((dragAmount / trackWidthPx) * safeDuration).toLong()
                            latestCallback(latestStart, latestEnd + deltaMs)
                        }
                    }
                    .testTag("trim_end_handle"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF031F16))
                )
            }
        }
    }
}

/**
 * Explicit user consent dialog shown before launching WhatsApp's official ENABLE_STICKER_PACK
 * intent so the user is never misled about WhatsApp's third-party audio sticker limitation.
 */
@Composable
fun AddToWhatsAppConsentDialog(
    report: PackValidationReport,
    hasShareableSoundSticker: Boolean,
    onConfirmAddSilentAnimatedPack: () -> Unit,
    onShareSoundStickerWithAudio: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurfaceElevated,
        icon = {
            Icon(
                imageVector = if (report.canAddSilentAnimatedPackToWhatsApp) {
                    Icons.Filled.WarningAmber
                } else {
                    Icons.Filled.ErrorOutline
                },
                contentDescription = null,
                tint = if (report.canAddSilentAnimatedPackToWhatsApp) AmberWarning else CoralError,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = if (report.canAddSilentAnimatedPackToWhatsApp) {
                    "Confirm WhatsApp Pack Format"
                } else {
                    "Pack Not Ready for WhatsApp"
                },
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!report.canAddSilentAnimatedPackToWhatsApp && report.blockingReason != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CoralContainer
                    ) {
                        Text(
                            text = report.blockingReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = CoralOnContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text(
                    text = "WhatsApp's official third-party Sticker Pack API (StickerContentProvider) only accepts silent 512×512 Animated WebP packs. It does not support importing audio tracks into WhatsApp's sticker tray.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )

                if (report.audioStickerCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldContainer.copy(alpha = 0.6f)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = EmeraldBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Your ${report.audioStickerCount} original-audio MP4 sound sticker(s) will NOT be deleted or muted.",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldOnContainer
                            )
                        }
                    }
                }

                if (hasShareableSoundSticker) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onShareSoundStickerWithAudio()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("consent_share_audio_mp4_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EmeraldPrimary)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            tint = EmeraldBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Share With Original Audio (MP4)",
                            color = EmeraldBright
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (report.canAddSilentAnimatedPackToWhatsApp) {
                Button(
                    onClick = {
                        onDismiss()
                        onConfirmAddSilentAnimatedPack()
                    },
                    modifier = Modifier.testTag("consent_confirm_whatsapp_pack_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Silent WebP Pack")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = InkSecondary)
            }
        }
    )
}
