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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.StickerEntity
import com.example.data.local.StickerPackEntity
import com.example.data.local.StickerPackWithStickers
import com.example.ui.components.StudioBadge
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
import com.example.whatsapp.WhatsAppConstants
import java.io.File

@Composable
fun MyPacksScreen(
    packs: List<StickerPackWithStickers>,
    onCreatePack: (name: String, publisher: String) -> Unit,
    onRenamePack: (packId: String, name: String, publisher: String) -> Unit,
    onDeletePack: (packId: String) -> Unit,
    onOpenSticker: (String) -> Unit,
    onExportPack: (String) -> Unit,
    onImportIntoPack: (String) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var packToRename by remember { mutableStateOf<StickerPackEntity?>(null) }
    var packToDelete by remember { mutableStateOf<StickerPackEntity?>(null) }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "LIBRARY",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldBright
                        )
                        Text(
                            text = "My Sticker Packs",
                            style = MaterialTheme.typography.headlineMedium,
                            color = InkPrimary
                        )
                    }
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("create_pack_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Pack", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            items(packs, key = { it.pack.id }) { item ->
                StickerPackCard(
                    packWithStickers = item,
                    onRename = { packToRename = item.pack },
                    onDelete = { packToDelete = item.pack },
                    onOpenSticker = onOpenSticker,
                    onExport = { onExportPack(item.pack.id) },
                    onImport = { onImportIntoPack(item.pack.id) }
                )
            }
        }
    }

    if (showCreateDialog) {
        PackEditorDialog(
            title = "Create Sticker Pack",
            initialName = "",
            initialPublisher = "SoundStick Creator",
            confirmLabel = "Create Pack",
            onConfirm = { name, publisher ->
                showCreateDialog = false
                onCreatePack(name, publisher)
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    packToRename?.let { target ->
        PackEditorDialog(
            title = "Rename Sticker Pack",
            initialName = target.name,
            initialPublisher = target.publisher,
            confirmLabel = "Save Changes",
            onConfirm = { name, publisher ->
                packToRename = null
                onRenamePack(target.id, name, publisher)
            },
            onDismiss = { packToRename = null }
        )
    }

    packToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { packToDelete = null },
            containerColor = CharcoalSurfaceElevated,
            title = { Text("Delete \"${target.name}\"?", color = InkPrimary) },
            text = {
                Text(
                    text = "All sound stickers and Animated WebP files inside this pack will be permanently removed from local storage.",
                    color = InkSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        packToDelete = null
                        onDeletePack(target.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralError),
                    modifier = Modifier.testTag("confirm_delete_pack_button")
                ) {
                    Text("Delete Pack", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { packToDelete = null }) {
                    Text("Cancel", color = InkSecondary)
                }
            }
        )
    }
}

@Composable
private fun StickerPackCard(
    packWithStickers: StickerPackWithStickers,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onOpenSticker: (String) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    val pack = packWithStickers.pack
    val stickers = packWithStickers.stickers
    val count = stickers.size
    val meetsMinimum = count >= WhatsAppConstants.MIN_STICKERS_PER_PACK
    val progress = (count.toFloat() / WhatsAppConstants.MIN_STICKERS_PER_PACK.toFloat()).coerceIn(0f, 1f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pack_card_${pack.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = BorderStroke(
            1.dp,
            if (meetsMinimum) EmeraldPrimary.copy(alpha = 0.4f) else CharcoalOutline
        )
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pack.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pack.publisher} • v${pack.imageDataVersion} • $count / 30 stickers",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
                Row {
                    IconButton(
                        onClick = onRename,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("rename_pack_${pack.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Rename pack",
                            tint = InkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_pack_${pack.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete pack",
                            tint = CoralError,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // WhatsApp minimum readiness bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioBadge(
                        text = if (meetsMinimum) {
                            "WHATSAPP PACK READY"
                        } else {
                            "NEED ${WhatsAppConstants.MIN_STICKERS_PER_PACK - count} MORE FOR PACK"
                        },
                        icon = Icons.Filled.CheckCircle,
                        containerColor = if (meetsMinimum) EmeraldContainer else AmberContainer,
                        contentColor = if (meetsMinimum) EmeraldOnContainer else AmberOnContainer
                    )
                    Text(
                        text = "$count / 3 min",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (meetsMinimum) EmeraldBright else InkMuted
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = if (meetsMinimum) EmeraldPrimary else AmberOnContainer,
                    trackColor = CharcoalSurfaceElevated
                )
            }

            // Stickers Strip
            if (stickers.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CharcoalSurfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Empty pack — import videos to add stickers",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onImport) {
                            Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Clip", color = EmeraldBright)
                        }
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(stickers, key = { it.id }) { sticker ->
                        PackStickerTile(
                            sticker = sticker,
                            onClick = { onOpenSticker(sticker.id) }
                        )
                    }
                }
            }

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onImport,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CharcoalOutline)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Video", color = InkPrimary)
                }
                Button(
                    onClick = onExport,
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("export_pack_${pack.id}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "WhatsApp Export",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PackStickerTile(
    sticker: StickerEntity,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(96.dp)
            .clickable(onClick = onClick)
            .testTag("pack_sticker_tile_${sticker.id}"),
        shape = RoundedCornerShape(14.dp),
        color = CharcoalSurfaceElevated,
        border = BorderStroke(1.dp, CharcoalOutline)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                AsyncImage(
                    model = File(sticker.thumbnailPath),
                    contentDescription = sticker.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (sticker.hasOriginalAudio) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.72f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "With audio",
                            tint = EmeraldBright,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(12.dp)
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(5.dp),
                    shape = RoundedCornerShape(4.dp),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = formatTimeMs(sticker.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = sticker.title,
                style = MaterialTheme.typography.labelSmall,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun PackEditorDialog(
    title: String,
    initialName: String,
    initialPublisher: String,
    confirmLabel: String,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var publisher by remember { mutableStateOf(initialPublisher) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurfaceElevated,
        title = { Text(title, color = InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(128) },
                    label = { Text("Pack Name") },
                    placeholder = { Text("e.g. Reaction Clips") },
                    singleLine = true,
                    modifier = Modifier.testTag("pack_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        unfocusedBorderColor = CharcoalOutline,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary
                    )
                )
                OutlinedTextField(
                    value = publisher,
                    onValueChange = { publisher = it.take(128) },
                    label = { Text("Publisher") },
                    singleLine = true,
                    modifier = Modifier.testTag("pack_publisher_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        unfocusedBorderColor = CharcoalOutline,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, publisher) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("pack_dialog_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = InkSecondary)
            }
        }
    )
}
