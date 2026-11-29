package com.example.ui.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.StickerDatabase
import com.example.data.local.StickerEntity
import com.example.data.local.StickerFileStorage
import com.example.data.local.StickerPackWithStickers
import com.example.data.repository.StickerRepository
import com.example.media.AnimatedWebpMuxer
import com.example.media.ImportedVideoInfo
import com.example.media.ProcessingProgress
import com.example.media.SoundStickerProcessor
import com.example.media.VideoMetadataExtractor
import com.example.whatsapp.PackValidationReport
import com.example.whatsapp.WhatsAppStickerValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

data class EditorSessionState(
    val videoInfo: ImportedVideoInfo? = null,
    val isLoadingVideo: Boolean = false,
    val loadError: String? = null,
    val filmstripFrames: List<Bitmap> = emptyList(),
    val audioWaveform: List<Float> = emptyList(),
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val stickerTitle: String = "",
    val stickerEmojis: String = "🔊,🎬",
    val selectedPackId: String? = null,
    val isProcessing: Boolean = false,
    val processingProgress: ProcessingProgress? = null,
    val processingError: String? = null
)

data class ExportFeedbackBanner(
    val isSuccess: Boolean,
    val title: String,
    val message: String
)

class SoundStickViewModel(application: Application) : AndroidViewModel(application) {

    private val database = StickerDatabase.getInstance(application)
    val storage = StickerFileStorage(application)
    val repository = StickerRepository(database.stickerDao(), storage)
    private val metadataExtractor = VideoMetadataExtractor(application)
    private val processor = SoundStickerProcessor(application, storage, metadataExtractor)
    val validator = WhatsAppStickerValidator(application, storage)

    val packsWithStickers: StateFlow<List<StickerPackWithStickers>> =
        repository.packsWithStickers.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val allStickers: StateFlow<List<StickerEntity>> =
        repository.allStickers.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _editorState = MutableStateFlow(EditorSessionState())
    val editorState: StateFlow<EditorSessionState> = _editorState.asStateFlow()

    private val _selectedExportPackId = MutableStateFlow<String?>(null)
    val selectedExportPackId: StateFlow<String?> = _selectedExportPackId.asStateFlow()

    private val _validationReport = MutableStateFlow<PackValidationReport?>(null)
    val validationReport: StateFlow<PackValidationReport?> = _validationReport.asStateFlow()

    private val _exportFeedback = MutableStateFlow<ExportFeedbackBanner?>(null)
    val exportFeedback: StateFlow<ExportFeedbackBanner?> = _exportFeedback.asStateFlow()

    init {
        viewModelScope.launch {
            val defaultPack = repository.ensureDefaultPackExists()
            _editorState.update { state ->
                if (state.selectedPackId == null) state.copy(selectedPackId = defaultPack.id) else state
            }
            if (_selectedExportPackId.value == null) {
                _selectedExportPackId.value = defaultPack.id
            }
        }
    }

    fun onVideoSelected(uri: Uri) {
        viewModelScope.launch {
            // Recycle any previous filmstrip bitmaps before loading a new clip
            _editorState.value.filmstripFrames.forEach { runCatching { it.recycle() } }
            _editorState.update {
                it.copy(
                    isLoadingVideo = true,
                    loadError = null,
                    processingError = null,
                    filmstripFrames = emptyList(),
                    audioWaveform = emptyList()
                )
            }

            val result = metadataExtractor.extractMetadata(uri)
            result.fold(
                onSuccess = { info ->
                    val defaultEnd = min(
                        info.durationMs,
                        min(5_000L, AnimatedWebpMuxer.WHATSAPP_MAX_DURATION_MS.toLong())
                    ).coerceAtLeast(
                        min(info.durationMs, SoundStickerProcessor.MIN_CLIP_DURATION_MS)
                    )
                    val cleanTitle = info.displayName
                        .substringBeforeLast('.')
                        .replace('_', ' ')
                        .take(36)
                        .ifBlank { "Sound Sticker" }

                    val defaultPackId = _editorState.value.selectedPackId
                        ?: repository.ensureDefaultPackExists().id

                    _editorState.update {
                        it.copy(
                            videoInfo = info,
                            isLoadingVideo = false,
                            loadError = null,
                            startMs = 0L,
                            endMs = defaultEnd,
                            stickerTitle = cleanTitle,
                            selectedPackId = defaultPackId
                        )
                    }

                    // Load real video filmstrip & audio waveform asynchronously
                    launch {
                        val frames = metadataExtractor.extractFilmstrip(uri, info.durationMs, 10)
                        _editorState.update { current ->
                            if (current.videoInfo?.uri == uri) {
                                current.copy(filmstripFrames = frames)
                            } else {
                                frames.forEach { bmp -> runCatching { bmp.recycle() } }
                                current
                            }
                        }
                    }
                    launch {
                        val waveform = metadataExtractor.extractAudioWaveform(uri, info.durationMs, 48)
                        _editorState.update { current ->
                            if (current.videoInfo?.uri == uri) {
                                current.copy(audioWaveform = waveform)
                            } else {
                                current
                            }
                        }
                    }
                },
                onFailure = { error ->
                    _editorState.update {
                        it.copy(
                            videoInfo = null,
                            isLoadingVideo = false,
                            loadError = error.message ?: "Failed to inspect selected video."
                        )
                    }
                }
            )
        }
    }

    fun updateTrimRange(newStartMs: Long, newEndMs: Long) {
        val info = _editorState.value.videoInfo ?: return
        val maxDuration = AnimatedWebpMuxer.WHATSAPP_MAX_DURATION_MS.toLong()
        val minDuration = min(info.durationMs, SoundStickerProcessor.MIN_CLIP_DURATION_MS)

        var start = newStartMs.coerceIn(0L, (info.durationMs - minDuration).coerceAtLeast(0L))
        var end = newEndMs.coerceIn(start + minDuration, info.durationMs)
        if (end - start > maxDuration) {
            // Keep the handle being dragged within the 10s WhatsApp animated sticker cap
            if (start != _editorState.value.startMs) {
                end = min(info.durationMs, start + maxDuration)
            } else {
                start = (end - maxDuration).coerceAtLeast(0L)
            }
        }
        _editorState.update { it.copy(startMs = start, endMs = end) }
    }

    fun updateStickerTitle(title: String) {
        _editorState.update { it.copy(stickerTitle = title.take(64)) }
    }

    fun updateStickerEmojis(emojis: String) {
        _editorState.update { it.copy(stickerEmojis = emojis.take(24)) }
    }

    fun selectTargetPack(packId: String) {
        _editorState.update { it.copy(selectedPackId = packId) }
    }

    fun clearProcessingError() {
        _editorState.update { it.copy(processingError = null) }
    }

    fun createSoundSticker(onCreated: (String) -> Unit) {
        val state = _editorState.value
        val videoInfo = state.videoInfo ?: return
        if (state.isProcessing) return

        viewModelScope.launch {
            val packId = state.selectedPackId ?: repository.ensureDefaultPackExists().id
            _editorState.update {
                it.copy(
                    isProcessing = true,
                    processingError = null,
                    processingProgress = ProcessingProgress("Starting offline conversion...", 0.05f)
                )
            }

            val result = processor.processTrimmedVideo(
                sourceUri = videoInfo.uri,
                sourceInfo = videoInfo,
                packId = packId,
                title = state.stickerTitle.ifBlank { "Sound Sticker" },
                emojis = state.stickerEmojis.ifBlank { "🔊,🎬" },
                startMs = state.startMs,
                endMs = state.endMs,
                onProgress = { progress ->
                    _editorState.update { it.copy(processingProgress = progress) }
                }
            )

            result.fold(
                onSuccess = { sticker ->
                    repository.saveSticker(sticker)
                    _selectedExportPackId.value = sticker.packId
                    _editorState.update {
                        it.copy(
                            isProcessing = false,
                            processingProgress = null,
                            processingError = null
                        )
                    }
                    onCreated(sticker.id)
                },
                onFailure = { error ->
                    _editorState.update {
                        it.copy(
                            isProcessing = false,
                            processingProgress = null,
                            processingError = error.message ?: "Sticker conversion failed."
                        )
                    }
                }
            )
        }
    }

    fun createPack(name: String, publisher: String) {
        viewModelScope.launch {
            val created = repository.createPack(name, publisher)
            _editorState.update { it.copy(selectedPackId = created.id) }
            _selectedExportPackId.value = created.id
            refreshPackValidation(created.id)
        }
    }

    fun renamePack(packId: String, newName: String, newPublisher: String) {
        viewModelScope.launch {
            repository.renamePack(packId, newName, newPublisher)
            refreshPackValidation(packId)
        }
    }

    fun deletePack(packId: String) {
        viewModelScope.launch {
            repository.deletePack(packId)
            val fallback = repository.ensureDefaultPackExists()
            if (_editorState.value.selectedPackId == packId) {
                _editorState.update { it.copy(selectedPackId = fallback.id) }
            }
            if (_selectedExportPackId.value == packId) {
                _selectedExportPackId.value = fallback.id
                refreshPackValidation(fallback.id)
            }
        }
    }

    fun moveStickerToPack(stickerId: String, targetPackId: String) {
        viewModelScope.launch {
            repository.moveStickerToPack(stickerId, targetPackId)
            refreshPackValidation(targetPackId)
        }
    }

    fun deleteSticker(stickerId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            val existing = repository.getSticker(stickerId)
            repository.deleteSticker(stickerId)
            existing?.packId?.let { refreshPackValidation(it) }
            onDeleted()
        }
    }

    fun selectExportPack(packId: String) {
        _selectedExportPackId.value = packId
        refreshPackValidation(packId)
    }

    fun refreshPackValidation(packId: String?) {
        val targetId = packId ?: _selectedExportPackId.value ?: return
        viewModelScope.launch {
            val packWithStickers = repository.getPackWithStickers(targetId)
            if (packWithStickers == null) {
                _validationReport.value = null
                return@launch
            }
            val report = withContext(Dispatchers.IO) {
                validator.validatePack(packWithStickers)
            }
            _validationReport.value = report
        }
    }

    fun handleWhatsAppImportResult(resultCode: Int, data: Intent?) {
        val validationError = data?.getStringExtra("validation_error")
        when {
            resultCode == Activity.RESULT_OK -> {
                _exportFeedback.value = ExportFeedbackBanner(
                    isSuccess = true,
                    title = "Animated Pack Added to WhatsApp",
                    message = "WhatsApp confirmed the silent Animated WebP pack was added to your sticker tray. " +
                        "Your original-audio MP4 sound stickers remain saved here for direct sharing."
                )
            }
            !validationError.isNullOrBlank() -> {
                _exportFeedback.value = ExportFeedbackBanner(
                    isSuccess = false,
                    title = "WhatsApp Rejected Pack",
                    message = "WhatsApp validation message: $validationError"
                )
            }
            else -> {
                _exportFeedback.value = ExportFeedbackBanner(
                    isSuccess = false,
                    title = "WhatsApp Import Cancelled",
                    message = "The sticker pack was not added. You can retry anytime or share Sound Stickers with original audio directly."
                )
            }
        }
        refreshPackValidation(_selectedExportPackId.value)
    }

    fun postExportFeedback(isSuccess: Boolean, title: String, message: String) {
        _exportFeedback.value = ExportFeedbackBanner(isSuccess, title, message)
    }

    fun dismissExportFeedback() {
        _exportFeedback.value = null
    }

    override fun onCleared() {
        super.onCleared()
        _editorState.value.filmstripFrames.forEach { runCatching { it.recycle() } }
    }
}
