package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.media.ImportedVideoInfo
import com.example.ui.components.Media3StickerPlayerCard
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
import com.example.ui.viewmodel.EditorSessionState

@Composable
fun ImportVideoScreen(
    editorState: EditorSessionState,
    onVideoPicked: (android.net.Uri) -> Unit,
    onOpenEditor: () -> Unit
) {
    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onVideoPicked(uri)
        }
    }

    val launchPicker = {
        videoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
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
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "STEP 1 OF 3",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldBright
                    )
                    Text(
                        text = "Import Video",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "Select an MP4 or gallery video. SoundStick inspects and preserves the original audio stream offline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            }

            // Primary Picker Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    border = BorderStroke(1.dp, CharcoalOutline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = EmeraldContainer.copy(alpha = 0.6f),
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.VideoLibrary,
                                    contentDescription = null,
                                    tint = EmeraldBright,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        Text(
                            text = if (editorState.videoInfo == null) {
                                "Choose a Video Clip"
                            } else {
                                "Video Loaded — Change Clip?"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary
                        )

                        Text(
                            text = "Uses Android Photo Picker (zero broad storage permissions required). Supports MP4, MOV, WebM, and MKV.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )

                        if (editorState.videoInfo == null) {
                            Button(
                                onClick = launchPicker,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("pick_video_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VideoFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Pick Video from Gallery",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = launchPicker,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("change_video_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CharcoalOutline)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VideoLibrary,
                                    contentDescription = null,
                                    tint = InkPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Select a Different Video", color = InkPrimary)
                            }
                        }
                    }
                }
            }

            // Loading state
            if (editorState.isLoadingVideo) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CharcoalSurface)
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = EmeraldPrimary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = "Inspecting video & original audio track...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkPrimary
                            )
                        }
                    }
                }
            }

            // Error state
            if (editorState.loadError != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CoralContainer),
                        border = BorderStroke(1.dp, CoralError.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = "Error",
                                tint = CoralError
                            )
                            Text(
                                text = editorState.loadError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoralOnContainer
                            )
                        }
                    }
                }
            }

            // Selected Video Preview & Audio Track Verification
            val videoInfo = editorState.videoInfo
            if (videoInfo != null && !editorState.isLoadingVideo) {
                item {
                    Media3StickerPlayerCard(
                        mediaUri = videoInfo.uri,
                        hasAudio = videoInfo.hasAudio
                    )
                }

                item {
                    VideoInspectionCard(info = videoInfo)
                }

                item {
                    Button(
                        onClick = onOpenEditor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("open_trimming_editor_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCut,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Open Trimming Editor",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoInspectionCard(info: ImportedVideoInfo) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = info.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                StudioBadge(
                    text = if (info.hasAudio) "AUDIO FOUND" else "NO AUDIO",
                    icon = if (info.hasAudio) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    containerColor = if (info.hasAudio) EmeraldContainer else AmberContainer,
                    contentColor = if (info.hasAudio) EmeraldOnContainer else AmberOnContainer
                )
            }

            HorizontalDivider(color = CharcoalOutline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SpecPair("DURATION", formatTimeMs(info.durationMs))
                SpecPair("RESOLUTION", "${info.width}×${info.height}")
                SpecPair("SIZE", if (info.fileSizeBytes > 0) formatBytesReadable(info.fileSizeBytes) else "—")
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (info.hasAudio) CharcoalSurfaceElevated else AmberContainer.copy(alpha = 0.4f),
                border = BorderStroke(
                    1.dp,
                    if (info.hasAudio) EmeraldPrimary.copy(alpha = 0.35f) else AmberWarning.copy(alpha = 0.4f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (info.hasAudio) Icons.Filled.CheckCircle else Icons.Filled.AudioFile,
                        contentDescription = null,
                        tint = if (info.hasAudio) EmeraldBright else AmberWarning,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = if (info.hasAudio) {
                                "Original Audio Track Preserved"
                            } else {
                                "Source Video Has No Audio Track"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (info.hasAudio) InkPrimary else AmberOnContainer
                        )
                        Text(
                            text = if (info.hasAudio) {
                                val sr = if (info.audioSampleRateHz > 0) "${info.audioSampleRateHz} Hz" else "Native Hz"
                                val ch = when (info.audioChannels) {
                                    1 -> "Mono"
                                    2 -> "Stereo"
                                    else -> if (info.audioChannels > 0) "${info.audioChannels}ch" else "Original"
                                }
                                "${info.audioCodec} • $sr • $ch — will stay synced during trim."
                            } else {
                                "You can still trim and convert this video into an animated sticker."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (info.hasAudio) InkSecondary else AmberOnContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecPair(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = InkPrimary
        )
    }
}
