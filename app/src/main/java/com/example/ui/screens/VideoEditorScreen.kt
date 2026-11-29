package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.StickerPackWithStickers
import com.example.ui.components.Media3StickerPlayerCard
import com.example.ui.components.VideoTrimTimeline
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
import com.example.ui.viewmodel.EditorSessionState

@Composable
fun VideoEditorScreen(
    editorState: EditorSessionState,
    packs: List<StickerPackWithStickers>,
    onBack: () -> Unit,
    onPickAnotherVideo: () -> Unit,
    onTrimRangeChange: (Long, Long) -> Unit,
    onTitleChange: (String) -> Unit,
    onEmojisChange: (String) -> Unit,
    onSelectPack: (String) -> Unit,
    onCreateSoundSticker: () -> Unit
) {
    val videoInfo = editorState.videoInfo
    var playheadMs by remember(videoInfo?.uri) { mutableLongStateOf(editorState.startMs) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalBackground),
        contentAlignment = Alignment.TopCenter
    ) {
        if (videoInfo == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "No video loaded for editing",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onPickAnotherVideo,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Filled.VideoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import a Video")
                }
            }
            return@Box
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header with Back button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = InkPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "STEP 2 OF 3",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldBright
                        )
                        Text(
                            text = "Trim & Sync Editor",
                            style = MaterialTheme.typography.headlineSmall,
                            color = InkPrimary
                        )
                    }
                }
            }

            // Live Square Media3 Loop Preview of Trimmed Segment
            item {
                Media3StickerPlayerCard(
                    mediaUri = videoInfo.uri,
                    clipStartMs = editorState.startMs,
                    clipEndMs = editorState.endMs,
                    hasAudio = videoInfo.hasAudio,
                    onPositionChanged = { pos -> playheadMs = pos }
                )
            }

            // Interactive Filmstrip + Audio Waveform Trim Timeline
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, CharcoalOutline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        VideoTrimTimeline(
                            durationMs = videoInfo.durationMs,
                            startMs = editorState.startMs,
                            endMs = editorState.endMs,
                            playheadMs = playheadMs,
                            filmstripFrames = editorState.filmstripFrames,
                            audioWaveform = editorState.audioWaveform,
                            hasAudio = videoInfo.hasAudio,
                            onRangeChange = onTrimRangeChange
                        )

                        // Fine-precision nudge buttons for exact IN/OUT points
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PrecisionNudgePair(
                                label = "START",
                                onMinus = { onTrimRangeChange(editorState.startMs - 200L, editorState.endMs) },
                                onPlus = { onTrimRangeChange(editorState.startMs + 200L, editorState.endMs) },
                                modifier = Modifier.weight(1f),
                                tagPrefix = "nudge_start"
                            )
                            PrecisionNudgePair(
                                label = "END",
                                onMinus = { onTrimRangeChange(editorState.startMs, editorState.endMs - 200L) },
                                onPlus = { onTrimRangeChange(editorState.startMs, editorState.endMs + 200L) },
                                modifier = Modifier.weight(1f),
                                tagPrefix = "nudge_end"
                            )
                        }
                    }
                }
            }

            // Sticker Metadata & Target Pack Selector
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, CharcoalOutline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Sticker Details",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = editorState.stickerTitle,
                                onValueChange = onTitleChange,
                                label = { Text("Sticker Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.7f)
                                    .testTag("sticker_title_input"),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = EmeraldPrimary,
                                    unfocusedBorderColor = CharcoalOutline,
                                    focusedTextColor = InkPrimary,
                                    unfocusedTextColor = InkPrimary
                                )
                            )
                            OutlinedTextField(
                                value = editorState.stickerEmojis,
                                onValueChange = onEmojisChange,
                                label = { Text("Emojis") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sticker_emojis_input"),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = EmeraldPrimary,
                                    unfocusedBorderColor = CharcoalOutline,
                                    focusedTextColor = InkPrimary,
                                    unfocusedTextColor = InkPrimary
                                )
                            )
                        }

                        if (packs.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "SAVE TO PACK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkMuted
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(packs, key = { it.pack.id }) { packItem ->
                                        val selected = packItem.pack.id == editorState.selectedPackId
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onSelectPack(packItem.pack.id) },
                                            label = {
                                                Text(
                                                    "${packItem.pack.name} (${packItem.stickers.size})",
                                                    style = MaterialTheme.typography.labelMedium
                                                )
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
                                                selectedLeadingIconColor = EmeraldBright,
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
            }

            // Processing Progress or Error
            if (editorState.isProcessing && editorState.processingProgress != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = EmeraldContainer.copy(alpha = 0.45f)),
                        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = editorState.processingProgress.stage,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EmeraldOnContainer
                                )
                                Text(
                                    text = "${(editorState.processingProgress.fraction * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldBright
                                )
                            }
                            LinearProgressIndicator(
                                progress = { editorState.processingProgress.fraction.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp),
                                color = EmeraldPrimary,
                                trackColor = CharcoalSurfaceElevated
                            )
                        }
                    }
                }
            }

            if (editorState.processingError != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CoralContainer),
                        border = BorderStroke(1.dp, CoralError.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = CoralError)
                            Text(
                                text = editorState.processingError,
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralOnContainer
                            )
                        }
                    }
                }
            }

            // Primary Create Sound Sticker Action Button
            item {
                Button(
                    onClick = onCreateSoundSticker,
                    enabled = !editorState.isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("create_sound_sticker_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (editorState.isProcessing) {
                            "Generating Sound Sticker..."
                        } else {
                            "Create Sound Sticker"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun PrecisionNudgePair(
    label: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = CharcoalSurfaceElevated,
        border = BorderStroke(1.dp, CharcoalOutline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onMinus,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .size(40.dp)
                    .testTag("${tagPrefix}_minus"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CharcoalOutline)
            ) {
                Icon(
                    imageVector = Icons.Filled.FastRewind,
                    contentDescription = "Nudge $label backward",
                    tint = InkPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary
            )
            OutlinedButton(
                onClick = onPlus,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .size(40.dp)
                    .testTag("${tagPrefix}_plus"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CharcoalOutline)
            ) {
                Icon(
                    imageVector = Icons.Filled.FastForward,
                    contentDescription = "Nudge $label forward",
                    tint = InkPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
