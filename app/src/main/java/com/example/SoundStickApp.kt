package com.example

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.StickerEntity
import com.example.data.local.StickerPackWithStickers
import com.example.navigation.SoundStickRoute
import com.example.ui.components.AddToWhatsAppConsentDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImportVideoScreen
import com.example.ui.screens.MyPacksScreen
import com.example.ui.screens.StickerPreviewScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.screens.WhatsAppExportScreen
import com.example.ui.theme.CharcoalBackground
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.viewmodel.SoundStickViewModel
import com.example.whatsapp.PackValidationReport
import com.example.whatsapp.WhatsAppConstants
import com.example.whatsapp.WhatsAppShareHelper
import kotlinx.coroutines.launch

private data class TopLevelDestination(
    val route: SoundStickRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(
        route = SoundStickRoute.Home,
        label = "Studio",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    TopLevelDestination(
        route = SoundStickRoute.ImportVideo,
        label = "Import",
        selectedIcon = Icons.Filled.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary,
        testTag = "nav_import"
    ),
    TopLevelDestination(
        route = SoundStickRoute.MyPacks,
        label = "Packs",
        selectedIcon = Icons.Filled.Collections,
        unselectedIcon = Icons.Outlined.Collections,
        testTag = "nav_packs"
    ),
    TopLevelDestination(
        route = SoundStickRoute.WhatsAppExport(),
        label = "Export",
        selectedIcon = Icons.Filled.Send,
        unselectedIcon = Icons.Outlined.Send,
        testTag = "nav_export"
    )
)

@Composable
fun SoundStickApp(
    viewModel: SoundStickViewModel = viewModel()
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val packs by viewModel.packsWithStickers.collectAsStateWithLifecycle()
    val allStickers by viewModel.allStickers.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val selectedExportPackId by viewModel.selectedExportPackId.collectAsStateWithLifecycle()
    val validationReport by viewModel.validationReport.collectAsStateWithLifecycle()
    val exportFeedback by viewModel.exportFeedback.collectAsStateWithLifecycle()

    // Explicit Consent Dialog state before launching WhatsApp's official ENABLE_STICKER_PACK intent
    var pendingConsentPack by remember { mutableStateOf<StickerPackWithStickers?>(null) }
    var pendingConsentReport by remember { mutableStateOf<PackValidationReport?>(null) }

    // Official WhatsApp ENABLE_STICKER_PACK ActivityResult launcher
    val whatsappAddPackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.handleWhatsAppImportResult(result.resultCode, result.data)
    }

    val shareSoundStickerMp4: (StickerEntity) -> Unit = { sticker ->
        val preferWhatsApp = when {
            viewModel.validator.isPackageInstalled(WhatsAppConstants.CONSUMER_WHATSAPP_PACKAGE) ->
                WhatsAppConstants.CONSUMER_WHATSAPP_PACKAGE
            viewModel.validator.isPackageInstalled(WhatsAppConstants.SMB_WHATSAPP_PACKAGE) ->
                WhatsAppConstants.SMB_WHATSAPP_PACKAGE
            else -> null
        }
        WhatsAppShareHelper.createShareSoundStickerVideoIntent(
            context = context,
            sticker = sticker,
            preferWhatsAppPackage = preferWhatsApp
        ).fold(
            onSuccess = { intent ->
                try {
                    context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    // Fallback to generic system share sheet if direct WhatsApp target fails
                    WhatsAppShareHelper.createShareSoundStickerVideoIntent(
                        context = context,
                        sticker = sticker,
                        preferWhatsAppPackage = null
                    ).onSuccess { fallback -> context.startActivity(fallback) }
                }
            },
            onFailure = { err ->
                scope.launch {
                    snackbarHostState.showSnackbar(err.message ?: "Unable to share sound sticker.")
                }
            }
        )
    }

    val saveSoundStickerToGallery: (StickerEntity) -> Unit = { sticker ->
        scope.launch {
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.example.media.GallerySaver.saveVideoToGallery(
                    context = context,
                    source = java.io.File(sticker.soundVideoPath),
                    displayName = "SoundStick_${sticker.id}.mp4"
                )
            }
            result.fold(
                onSuccess = {
                    val whatsappPackage = when {
                        viewModel.validator.isPackageInstalled(WhatsAppConstants.CONSUMER_WHATSAPP_PACKAGE) ->
                            WhatsAppConstants.CONSUMER_WHATSAPP_PACKAGE
                        viewModel.validator.isPackageInstalled(WhatsAppConstants.SMB_WHATSAPP_PACKAGE) ->
                            WhatsAppConstants.SMB_WHATSAPP_PACKAGE
                        else -> null
                    }
                    val launchIntent = whatsappPackage?.let {
                        context.packageManager.getLaunchIntentForPackage(it)
                    }
                    if (launchIntent != null) {
                        android.widget.Toast.makeText(
                            context,
                            "Saved. In WhatsApp: sticker panel → Create sticker → pick the newest video → keep original audio.",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                        runCatching { context.startActivity(launchIntent) }
                    } else {
                        snackbarHostState.showSnackbar(
                            message = "Saved to Gallery (Movies/SoundStick), but WhatsApp wasn't found to open.",
                            duration = androidx.compose.material3.SnackbarDuration.Long
                        )
                    }
                },
                onFailure = {
                    snackbarHostState.showSnackbar(
                        message = it.message ?: "Couldn't save the video to the gallery.",
                        duration = androidx.compose.material3.SnackbarDuration.Long
                    )
                }
            )
        }
    }

    val shareAnimatedWebp: (StickerEntity) -> Unit = { sticker ->
        WhatsAppShareHelper.createShareAnimatedWebpIntent(context, sticker).fold(
            onSuccess = { intent ->
                runCatching { context.startActivity(intent) }
                    .onFailure {
                        scope.launch { snackbarHostState.showSnackbar("No app found to handle WebP export.") }
                    }
            },
            onFailure = { err ->
                scope.launch { snackbarHostState.showSnackbar(err.message ?: "WebP file unavailable.") }
            }
        )
    }

    val beginAddToWhatsAppFlow: (StickerPackWithStickers) -> Unit = { packWithStickers ->
        val report = viewModel.validator.validatePack(packWithStickers)
        pendingConsentPack = packWithStickers
        pendingConsentReport = report
    }

    val launchOfficialWhatsAppImport: (StickerPackWithStickers, PackValidationReport) -> Unit =
        { packWithStickers, report ->
            val targetPackage = when {
                report.isWhatsAppInstalled && !report.isWhatsAppBusinessInstalled ->
                    WhatsAppConstants.CONSUMER_WHATSAPP_PACKAGE
                !report.isWhatsAppInstalled && report.isWhatsAppBusinessInstalled ->
                    WhatsAppConstants.SMB_WHATSAPP_PACKAGE
                else -> null // Let Android chooser select between WhatsApp & WhatsApp Business
            }
            val intent = WhatsAppShareHelper.createAddStickerPackIntent(
                packId = packWithStickers.pack.id,
                packName = packWithStickers.pack.name,
                targetPackage = targetPackage
            )
            try {
                whatsappAddPackLauncher.launch(intent)
            } catch (_: ActivityNotFoundException) {
                viewModel.postExportFeedback(
                    isSuccess = false,
                    title = "WhatsApp Not Installed",
                    message = "No compatible WhatsApp app responded to ENABLE_STICKER_PACK. " +
                        "Install WhatsApp or share your Sound Sticker MP4 with original audio instead."
                )
            }
        }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isTopLevelScreen = TopLevelDestinations.any { dest ->
        currentDestination?.hasRoute(dest.route::class) == true
    }

    val navigateToTopLevel: (SoundStickRoute) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.startDestinationId) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = CharcoalBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (isTopLevelScreen && !useNavRail) {
                    NavigationBar(
                        containerColor = CharcoalSurface,
                        tonalElevation = 0.dp
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldBright,
                                    selectedTextColor = EmeraldBright,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = InkMuted,
                                    unselectedTextColor = InkMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevelScreen && useNavRail) {
                    NavigationRail(
                        containerColor = CharcoalSurface
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EmeraldBright,
                                    selectedTextColor = InkPrimary,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = InkMuted,
                                    unselectedTextColor = InkMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = SoundStickRoute.Home,
                    modifier = Modifier.weight(1f)
                ) {
                    // 1. Home
                    composable<SoundStickRoute.Home> {
                        HomeScreen(
                            packs = packs,
                            recentStickers = allStickers,
                            onImportVideoClick = { navigateToTopLevel(SoundStickRoute.ImportVideo) },
                            onOpenStickerPreview = { stickerId ->
                                navController.navigate(SoundStickRoute.StickerPreview(stickerId))
                            },
                            onOpenPacks = { navigateToTopLevel(SoundStickRoute.MyPacks) },
                            onOpenWhatsAppExport = { packId ->
                                if (packId != null) viewModel.selectExportPack(packId)
                                navigateToTopLevel(SoundStickRoute.WhatsAppExport(packId))
                            }
                        )
                    }

                    // 2. Import Video
                    composable<SoundStickRoute.ImportVideo> {
                        ImportVideoScreen(
                            editorState = editorState,
                            onVideoPicked = { uri -> viewModel.onVideoSelected(uri) },
                            onOpenEditor = {
                                navController.navigate(SoundStickRoute.VideoEditor)
                            }
                        )
                    }

                    // 3. Video Editor
                    composable<SoundStickRoute.VideoEditor> {
                        VideoEditorScreen(
                            editorState = editorState,
                            packs = packs,
                            onBack = { navController.popBackStack() },
                            onPickAnotherVideo = {
                                navController.popBackStack()
                            },
                            onTrimRangeChange = { start, end -> viewModel.updateTrimRange(start, end) },
                            onTitleChange = { viewModel.updateStickerTitle(it) },
                            onEmojisChange = { viewModel.updateStickerEmojis(it) },
                            onSelectPack = { viewModel.selectTargetPack(it) },
                            onCreateSoundSticker = {
                                viewModel.createSoundSticker { createdStickerId ->
                                    navController.navigate(SoundStickRoute.StickerPreview(createdStickerId)) {
                                        popUpTo(SoundStickRoute.VideoEditor) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    // 4. Sticker Preview
                    composable<SoundStickRoute.StickerPreview> { backStackEntry ->
                        val args = backStackEntry.toRoute<SoundStickRoute.StickerPreview>()
                        val sticker by viewModel.repository
                            .observeSticker(args.stickerId)
                            .collectAsStateWithLifecycle(initialValue = null)

                        StickerPreviewScreen(
                            sticker = sticker,
                            packs = packs,
                            onBack = { navController.popBackStack() },
                            onAddToWhatsAppClick = { packId ->
                                val packItem = packs.firstOrNull { it.pack.id == packId }
                                if (packItem != null) {
                                    viewModel.selectExportPack(packId)
                                    beginAddToWhatsAppFlow(packItem)
                                }
                            },
                            onShareSoundStickerWithAudio = shareSoundStickerMp4,
                            onShareAnimatedWebp = shareAnimatedWebp,
                            onSaveToGallery = saveSoundStickerToGallery,
                            onMoveToPack = { stickerId, targetPackId ->
                                viewModel.moveStickerToPack(stickerId, targetPackId)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Sticker moved to pack")
                                }
                            },
                            onDeleteSticker = { stickerId ->
                                viewModel.deleteSticker(stickerId) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }

                    // 5. My Sticker Packs
                    composable<SoundStickRoute.MyPacks> {
                        MyPacksScreen(
                            packs = packs,
                            onCreatePack = { name, publisher -> viewModel.createPack(name, publisher) },
                            onRenamePack = { id, name, publisher -> viewModel.renamePack(id, name, publisher) },
                            onDeletePack = { id -> viewModel.deletePack(id) },
                            onOpenSticker = { stickerId ->
                                navController.navigate(SoundStickRoute.StickerPreview(stickerId))
                            },
                            onExportPack = { packId ->
                                viewModel.selectExportPack(packId)
                                navigateToTopLevel(SoundStickRoute.WhatsAppExport(packId))
                            },
                            onImportIntoPack = { packId ->
                                viewModel.selectTargetPack(packId)
                                navigateToTopLevel(SoundStickRoute.ImportVideo)
                            }
                        )
                    }

                    // 6. WhatsApp Export
                    composable<SoundStickRoute.WhatsAppExport> { backStackEntry ->
                        val args = backStackEntry.toRoute<SoundStickRoute.WhatsAppExport>()
                        val effectivePackId = selectedExportPackId ?: args.packId ?: packs.firstOrNull()?.pack?.id

                        WhatsAppExportScreen(
                            packs = packs,
                            selectedPackId = effectivePackId,
                            validationReport = validationReport,
                            feedbackBanner = exportFeedback,
                            onSelectPack = { viewModel.selectExportPack(it) },
                            onRefreshValidation = { viewModel.refreshPackValidation(effectivePackId) },
                            onAddToWhatsAppClick = { packItem -> beginAddToWhatsAppFlow(packItem) },
                            onShareSoundStickerWithAudio = shareSoundStickerMp4,
                            onOpenSticker = { stickerId ->
                                navController.navigate(SoundStickRoute.StickerPreview(stickerId))
                            },
                            onDismissFeedback = { viewModel.dismissExportFeedback() }
                        )
                    }
                }
            }
        }
    }

    // Explicit Consent Dialog before launching WhatsApp ENABLE_STICKER_PACK
    val consentPack = pendingConsentPack
    val consentReport = pendingConsentReport
    if (consentPack != null && consentReport != null) {
        val shareableSticker = consentPack.stickers.firstOrNull { it.hasOriginalAudio }
            ?: consentPack.stickers.firstOrNull()
        AddToWhatsAppConsentDialog(
            report = consentReport,
            hasShareableSoundSticker = shareableSticker != null,
            onConfirmAddSilentAnimatedPack = {
                launchOfficialWhatsAppImport(consentPack, consentReport)
            },
            onShareSoundStickerWithAudio = {
                shareableSticker?.let(shareSoundStickerMp4)
            },
            onDismiss = {
                pendingConsentPack = null
                pendingConsentReport = null
            }
        )
    }
}
