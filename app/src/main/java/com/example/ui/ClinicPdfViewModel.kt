package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pdf.PatchEngineMode
import com.example.pdf.PdfCenterEditor
import com.example.pdf.PdfPatchConfig
import com.example.pdf.PdfStorageRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PreviewUiState {
    data object Empty : PreviewUiState
    data object Loading : PreviewUiState
    data class Ready(val bitmap: Bitmap) : PreviewUiState
    data class Error(val message: String) : PreviewUiState
}

data class ClinicPdfUiState(
    val config: PdfPatchConfig = PdfPatchConfig(),
    val fileName: String? = null,
    val isSampleFile: Boolean = false,
    val originalBytes: ByteArray? = null,
    val patchedBytes: ByteArray? = null,
    val engineMode: PatchEngineMode = PatchEngineMode.VECTOR_LOSSLESS,
    val autoDetectedCoords: Boolean = false,
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val showAfter: Boolean = true,
    val headerZoom: Boolean = true,
    val isPatching: Boolean = false,
    val previewState: PreviewUiState = PreviewUiState.Empty,
    val processedCount: Int = 0,
    val showAdvancedTuning: Boolean = false,
    val lastPatchedAtLabel: String? = null
) {
    val suggestedOutputFileName: String
        get() {
            val base = (fileName ?: "prescription.pdf").removeSuffix(".pdf").removeSuffix(".PDF")
            return "${base}_Serum_Digital_Health_Care.pdf"
        }

    val hasDocument: Boolean get() = originalBytes != null
    val hasPatchedOutput: Boolean get() = patchedBytes != null
}

sealed interface UiEvent {
    data class ShowMessage(val text: String) : UiEvent
    data class LaunchShare(val intent: Intent) : UiEvent
}

class ClinicPdfViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = PdfStorageRepository(application)

    private val _uiState = MutableStateFlow(ClinicPdfUiState(config = repo.loadSavedConfig()))
    val uiState: StateFlow<ClinicPdfUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var patchDebounceJob: Job? = null
    private var previewJob: Job? = null

    init {
        // Pre-load the user's attached sample prescription and auto-apply Serum Digital Health Care / Masumganj
        loadSamplePrescription(announce = false)
    }

    fun loadSamplePrescription(announce: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(previewState = PreviewUiState.Loading, isPatching = true) }
            runCatching { repo.loadSamplePdf() }
                .onSuccess { doc ->
                    handleLoadedDocument(doc.fileName, doc.bytes, isSample = true, announce = announce)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isPatching = false,
                            previewState = PreviewUiState.Error(err.message ?: "Unable to load sample PDF")
                        )
                    }
                }
        }
    }

    fun onPdfPicked(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(previewState = PreviewUiState.Loading, isPatching = true) }
            runCatching { repo.readPdfFromUri(uri) }
                .onSuccess { doc ->
                    handleLoadedDocument(doc.fileName, doc.bytes, isSample = false, announce = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isPatching = false,
                            previewState = PreviewUiState.Error(err.message ?: "Could not open PDF")
                        )
                    }
                    _events.emit(UiEvent.ShowMessage("Could not read PDF file."))
                }
        }
    }

    private suspend fun handleLoadedDocument(
        fileName: String,
        bytes: ByteArray,
        isSample: Boolean,
        announce: Boolean
    ) {
        val currentConfig = _uiState.value.config
        _uiState.update {
            it.copy(
                fileName = fileName,
                isSampleFile = isSample,
                originalBytes = bytes,
                patchedBytes = null,
                currentPage = 0,
                showAfter = currentConfig.autoApplyOnUpload,
                headerZoom = true
            )
        }

        if (currentConfig.autoApplyOnUpload) {
            runPatchNow(announceText = if (announce) "Updated to ${currentConfig.centerName} • ${currentConfig.address}" else null)
        } else {
            _uiState.update { it.copy(isPatching = false) }
            refreshPreview()
            if (announce) {
                _events.emit(UiEvent.ShowMessage("PDF loaded. Tap Apply Update to replace header."))
            }
        }
    }

    fun updateCenterName(value: String) {
        updateConfig { it.copy(centerName = value) }
    }

    fun updateAddress(value: String) {
        updateConfig { it.copy(address = value) }
    }

    fun toggleAutoApply(enabled: Boolean) {
        updateConfig(repatchImmediately = enabled && _uiState.value.originalBytes != null) {
            it.copy(autoApplyOnUpload = enabled)
        }
    }

    fun toggleHighlightChanges(enabled: Boolean) {
        updateConfig(repatchImmediately = true) { it.copy(highlightChanges = enabled) }
    }

    fun updateYOffset(offsetPt: Float) {
        updateConfig { it.copy(yOffsetPt = offsetPt) }
    }

    fun updateFontSize(sizePt: Float) {
        updateConfig { it.copy(fontSize = sizePt) }
    }

    fun toggleAdvancedTuning() {
        _uiState.update { it.copy(showAdvancedTuning = !it.showAdvancedTuning) }
    }

    fun resetToDefaultPreset() {
        val fresh = PdfPatchConfig(
            centerName = PdfPatchConfig.DEFAULT_CENTER_NAME,
            address = PdfPatchConfig.DEFAULT_ADDRESS,
            autoApplyOnUpload = true,
            fontSize = 7.0f,
            yOffsetPt = 0.0f,
            highlightChanges = false
        )
        repo.saveConfig(fresh)
        _uiState.update { it.copy(config = fresh, showAfter = true) }
        if (_uiState.value.originalBytes != null) {
            viewModelScope.launch {
                runPatchNow("Reset to Serum Digital Health Care • Masumganj")
            }
        }
    }

    private fun updateConfig(
        repatchImmediately: Boolean = false,
        transform: (PdfPatchConfig) -> PdfPatchConfig
    ) {
        val next = transform(_uiState.value.config)
        repo.saveConfig(next)
        _uiState.update { it.copy(config = next) }

        if (_uiState.value.originalBytes == null) return
        if (repatchImmediately) {
            patchDebounceJob?.cancel()
            viewModelScope.launch { runPatchNow(announceText = null) }
        } else if (next.autoApplyOnUpload) {
            patchDebounceJob?.cancel()
            patchDebounceJob = viewModelScope.launch {
                delay(220)
                runPatchNow(announceText = null)
            }
        }
    }

    fun applyNow() {
        if (_uiState.value.originalBytes == null) return
        _uiState.update { it.copy(showAfter = true) }
        viewModelScope.launch {
            runPatchNow("Applied: ${_uiState.value.config.centerName} • ${_uiState.value.config.address}")
        }
    }

    private suspend fun runPatchNow(announceText: String?) {
        val orig = _uiState.value.originalBytes ?: return
        val cfg = _uiState.value.config
        _uiState.update { it.copy(isPatching = true) }

        runCatching {
            PdfCenterEditor.applyPatch(getApplication(), orig, cfg)
        }.onSuccess { result ->
            _uiState.update {
                it.copy(
                    patchedBytes = result.bytes,
                    engineMode = result.engineMode,
                    pageCount = result.pageCount,
                    autoDetectedCoords = result.autoDetectedCoords,
                    isPatching = false,
                    processedCount = it.processedCount + if (announceText != null) 1 else 0,
                    lastPatchedAtLabel = if (result.autoDetectedCoords) "Auto-detected layout" else "Exact EONbt template"
                )
            }
            refreshPreview()
            if (announceText != null) {
                _events.emit(UiEvent.ShowMessage(announceText))
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isPatching = false,
                    previewState = PreviewUiState.Error(err.message ?: "PDF patching failed")
                )
            }
            _events.emit(UiEvent.ShowMessage("Failed to update PDF: ${err.message}"))
        }
    }

    fun setShowAfter(showAfter: Boolean) {
        if (_uiState.value.showAfter == showAfter) return
        _uiState.update { it.copy(showAfter = showAfter) }
        refreshPreview()
    }

    fun setHeaderZoom(zoom: Boolean) {
        if (_uiState.value.headerZoom == zoom) return
        _uiState.update {
            it.copy(
                headerZoom = zoom,
                currentPage = if (zoom) 0 else it.currentPage
            )
        }
        refreshPreview()
    }

    fun selectPage(index: Int) {
        val maxPage = (_uiState.value.pageCount - 1).coerceAtLeast(0)
        val safe = index.coerceIn(0, maxPage)
        if (_uiState.value.currentPage == safe) return
        _uiState.update { it.copy(currentPage = safe, headerZoom = if (safe > 0) false else it.headerZoom) }
        refreshPreview()
    }

    private fun refreshPreview() {
        val state = _uiState.value
        val bytes = if (state.showAfter && state.patchedBytes != null) {
            state.patchedBytes
        } else {
            state.originalBytes
        } ?: return

        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            _uiState.update { it.copy(previewState = PreviewUiState.Loading) }
            val bmp = PdfCenterEditor.renderPreviewBitmap(
                context = getApplication(),
                pdfBytes = bytes,
                pageIndex = state.currentPage,
                headerZoom = state.headerZoom && state.currentPage == 0
            )
            if (bmp != null) {
                _uiState.update { it.copy(previewState = PreviewUiState.Ready(bmp)) }
            } else {
                _uiState.update { it.copy(previewState = PreviewUiState.Error("Could not render PDF preview")) }
            }
        }
    }

    fun saveUpdatedPdf(uri: Uri) {
        val bytes = _uiState.value.patchedBytes ?: return
        viewModelScope.launch {
            repo.savePdfToUri(uri, bytes)
                .onSuccess {
                    _events.emit(UiEvent.ShowMessage("Saved ${_uiState.value.suggestedOutputFileName}"))
                }
                .onFailure {
                    _events.emit(UiEvent.ShowMessage("Failed to save PDF"))
                }
        }
    }

    fun shareUpdatedPdf() {
        val state = _uiState.value
        val bytes = state.patchedBytes ?: return
        viewModelScope.launch {
            runCatching { repo.sharePdf(bytes, state.suggestedOutputFileName) }
                .onSuccess { _events.emit(UiEvent.LaunchShare(it)) }
                .onFailure { _events.emit(UiEvent.ShowMessage("Could not share PDF")) }
        }
    }

    fun saveWebAsset(assetPath: String, destUri: Uri, displayName: String) {
        viewModelScope.launch {
            repo.saveAssetToUri(assetPath, destUri)
                .onSuccess { _events.emit(UiEvent.ShowMessage("Saved $displayName")) }
                .onFailure { _events.emit(UiEvent.ShowMessage("Could not save $displayName")) }
        }
    }

    fun shareWebAsset(assetPath: String, shareName: String, mimeType: String) {
        viewModelScope.launch {
            runCatching { repo.shareAssetFile(assetPath, shareName, mimeType) }
                .onSuccess { _events.emit(UiEvent.LaunchShare(it)) }
                .onFailure { _events.emit(UiEvent.ShowMessage("Could not share $shareName")) }
        }
    }
}
