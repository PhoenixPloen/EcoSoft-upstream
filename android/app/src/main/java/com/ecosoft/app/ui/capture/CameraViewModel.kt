package com.ecosoft.app.ui.capture

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecosoft.app.core.session.SessionManager
import com.ecosoft.app.data.media.CaptureError
import com.ecosoft.app.data.media.ImageProcessor
import com.ecosoft.app.domain.model.DraftStatus
import com.ecosoft.app.domain.model.ReportDraft
import com.ecosoft.app.domain.model.Severity
import com.ecosoft.app.domain.repository.DraftRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface CameraUiState {
    data object Idle : CameraUiState
    data object Processing : CameraUiState
    data class DraftReady(val draftId: String) : CameraUiState
    data class Failed(val message: String) : CameraUiState
}

/** Orchestrates capture → image pipeline → persisted draft (D4-T1/T2/T5). */
@HiltViewModel
class CameraViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val imageProcessor: ImageProcessor,
    private val drafts: DraftRepository,
    private val sessions: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow<CameraUiState>(CameraUiState.Idle)
    val state: StateFlow<CameraUiState> = _state.asStateFlow()

    fun onPhotoCaptured(tempPath: String) {
        if (_state.value is CameraUiState.Processing) return
        _state.value = CameraUiState.Processing
        val owner = sessions.currentUser.value?.id
        viewModelScope.launch {
            val clientUuid = UUID.randomUUID().toString()
            try {
                val image = imageProcessor.process(tempPath, clientUuid)
                val draft = ReportDraft(
                    clientUuid = clientUuid,
                    imagePath = image.filePath,
                    thumbPath = image.thumbPath,
                    imageWidth = image.width,
                    imageHeight = image.height,
                    imageBytes = image.sizeBytes,
                    latitude = null,
                    longitude = null,
                    accuracyM = null,
                    capturedAtEpochMs = System.currentTimeMillis(),
                    categoryId = null,
                    categorySlug = null,
                    severity = Severity.MEDIUM,
                    notes = "",
                    aiLabels = emptyList(),
                    aiSuggested = false,
                    status = DraftStatus.DRAFT,
                    userId = owner,
                )
                drafts.save(draft)
                _state.value = CameraUiState.DraftReady(clientUuid)
            } catch (error: CaptureError) {
                _state.value = CameraUiState.Failed(
                    error.message ?: "No pudimos procesar la foto",
                )
            } catch (error: Exception) {
                _state.value = CameraUiState.Failed("No pudimos procesar la foto. Intenta de nuevo.")
            }
        }
    }

    /** Copies the picked gallery image into cache before the same pipeline runs. */
    fun onGalleryPicked(uri: Uri) {
        viewModelScope.launch {
            _state.value = CameraUiState.Processing
            val copied = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.cacheDir, "capture").apply { mkdirs() }
                    val target = File(dir, "gallery-${UUID.randomUUID()}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("empty stream")
                    target.absolutePath
                }.getOrNull()
            }
            if (copied == null) {
                _state.value = CameraUiState.Failed("No pudimos leer la foto de la galería")
            } else {
                _state.value = CameraUiState.Idle
                onPhotoCaptured(copied)
            }
        }
    }

    fun consumeDraft(): String? {
        val ready = _state.value as? CameraUiState.DraftReady ?: return null
        _state.value = CameraUiState.Idle
        return ready.draftId
    }

    fun dismissError() {
        if (_state.value is CameraUiState.Failed) _state.value = CameraUiState.Idle
    }
}
