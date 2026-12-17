package com.ecosoft.app.ui.capture

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.core.session.SessionManager
import com.ecosoft.app.data.sync.ConnectivityObserver
import com.ecosoft.app.domain.model.UserRole
import com.ecosoft.app.data.location.LocationProvider
import com.ecosoft.app.data.sync.SyncTrigger
import com.ecosoft.app.data.vision.ImageLabelerClient
import com.ecosoft.app.data.vision.LabelCategoryMapper
import com.ecosoft.app.domain.capture.CaptureDraftValidator
import com.ecosoft.app.domain.model.CategorySuggestion
import com.ecosoft.app.domain.model.CreatedReport
import com.ecosoft.app.domain.model.DetectedLabel
import com.ecosoft.app.domain.model.DraftStatus
import com.ecosoft.app.domain.model.GeoPoint
import com.ecosoft.app.domain.model.ReportCategory
import com.ecosoft.app.domain.model.ReportDraft
import com.ecosoft.app.domain.model.ReportArea
import com.ecosoft.app.domain.model.Severity
import com.ecosoft.app.domain.repository.Catalog
import com.ecosoft.app.domain.repository.CatalogRepository
import com.ecosoft.app.domain.repository.DraftRepository
import com.ecosoft.app.domain.repository.ReportRepository
import com.ecosoft.app.domain.repository.SubmitOutcome
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeoutException

internal enum class LocationTarget { POINT, START, END }

data class ConfirmUiState(
    val loading: Boolean = true,
    val draft: ReportDraft? = null,
    val catalog: Catalog? = null,
    val catalogError: String? = null,
    val labeling: Boolean = false,
    val labels: List<DetectedLabel> = emptyList(),
    val suggestions: List<CategorySuggestion> = emptyList(),
    val aiUnavailable: Boolean = false,
    val location: GeoPoint? = null,
    val locationLoading: Boolean = false,
    val locationError: String? = null,
    val sending: Boolean = false,
    val formError: String? = null,
    val created: CreatedReport? = null,
    val queued: Boolean = false,
) {
    val selectedCategory: ReportCategory?
        get() = catalog?.categories?.firstOrNull { it.id == draft?.categoryId }

    val hasLocation: Boolean
        get() = draft?.let { CaptureDraftValidator.validateArea(it) == null } == true

    val canSubmit: Boolean
        get() = draft != null &&
            draft.categoryId != null &&
            hasLocation &&
            !sending
}

/**
 * Confirm step (D4-T3/T4/T5/T6): catalog + ML Kit + location in parallel,
 * editable category/severity/notes, and the presign→PUT→POST submit flow.
 */
@HiltViewModel
class ConfirmReportViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val drafts: DraftRepository,
    private val catalogRepository: CatalogRepository,
    private val labeler: ImageLabelerClient,
    private val locationProvider: LocationProvider,
    private val reportRepository: ReportRepository,
    private val syncTrigger: SyncTrigger,
    private val sessions: SessionManager,
    private val connectivity: ConnectivityObserver,
) : ViewModel() {

    private val draftId: String = savedStateHandle["draftId"] ?: ""
    private val mapper = LabelCategoryMapper()
    private val draftWrites = Mutex()
    private var locationJob: Job? = null

    private val _state = MutableStateFlow(ConfirmUiState())
    val state: StateFlow<ConfirmUiState> = _state.asStateFlow()

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val draft = drafts.find(draftId)
            if (draft == null || (draft.userId != null && draft.userId != sessions.currentUser.value?.id)) {
                _state.update { it.copy(loading = false, formError = "No encontramos el borrador") }
                return@launch
            }
            _state.update { it.copy(draft = draft, loading = false) }
            if (draft.area == ReportArea.POINT && !_state.value.hasLocation) refreshLocation()
            val catalogJob = async { loadCatalog() }
            val labelsJob = async { runLabeling(draft.imagePath) }
            val catalog = catalogJob.await()
            val labels = labelsJob.await()
            _state.update { current ->
                current.copy(
                    labels = labels,
                    suggestions = mapper.suggest(labels, catalog?.categories.orEmpty()),
                    aiUnavailable = labels.isEmpty(),
                )
            }
            if (labels.isNotEmpty()) editDraft { it.copy(aiLabels = labels, aiSuggested = true) }
        }
    }

    private suspend fun loadCatalog(): Catalog? = try {
        catalogRepository.load().also { catalog ->
            _state.update { it.copy(catalog = catalog, catalogError = null) }
        }
    } catch (error: DomainError) {
        _state.update {
            it.copy(
                catalogError = "No pudimos cargar el catálogo. Revisa tu conexión e inténtalo de nuevo.",
            )
        }
        null
    }

    private suspend fun runLabeling(path: String): List<DetectedLabel> {
        _state.update { it.copy(labeling = true) }
        val startedAt = android.os.SystemClock.elapsedRealtime()
        val labels = try {
            labeler.label(path)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: TimeoutException) {
            android.util.Log.e("EcoCapture", "ML Kit timed out after 8 s", error)
            emptyList()
        } catch (error: Exception) {
            android.util.Log.e(
                "EcoCapture",
                "ML Kit failed: ${error.javaClass.simpleName}: ${error.message}",
                error,
            )
            emptyList()
        }
        _state.update { it.copy(labeling = false) }
        if (com.ecosoft.app.BuildConfig.DEBUG) {
            android.util.Log.i(
                "EcoCapture",
                "mlKit labels=${labels.size} durationMs=${android.os.SystemClock.elapsedRealtime() - startedAt}",
            )
        }
        return labels
    }

    fun retryCatalog() {
        viewModelScope.launch { loadCatalog() }
    }

    internal fun selectArea(segment: Boolean) {
        val draft = _state.value.draft ?: return
        if (_state.value.sending || segment == (draft.area != ReportArea.POINT)) return
        locationJob?.cancel()
        editDraft {
            it.copy(
                area = if (segment) ReportArea.SEGMENT_NEEDS_START else ReportArea.POINT,
                extentEnd = null,
            )
        }
        _state.update { it.copy(locationLoading = false, locationError = null) }
    }

    internal fun refreshLocation(target: LocationTarget = LocationTarget.POINT) {
        val draft = _state.value.draft ?: return
        if (_state.value.sending || !supportsTarget(draft, target)) return
        locationJob?.cancel()
        _state.update { it.copy(locationLoading = true, locationError = null) }
        locationJob = viewModelScope.launch {
            val location = withTimeoutOrNull(15_000) {
                try {
                    locationProvider.current()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            }
            if (location == null) {
                _state.update {
                    it.copy(
                        locationLoading = false,
                        locationError = "No encontramos tu ubicación por GPS. Puedes marcar el punto en el mapa.",
                    )
                }
                return@launch
            }
            val applied = applyLocation(location, target)
            _state.update {
                it.copy(
                    location = location,
                    locationLoading = false,
                    locationError = if (applied) null else "El fin debe quedar a entre 5 metros y 2 kilómetros del inicio.",
                )
            }
        }
    }

    internal fun selectLocation(latitude: Double, longitude: Double, target: LocationTarget = LocationTarget.POINT): Boolean {
        if (CaptureDraftValidator.validateLocation(latitude, longitude) != null) return false
        locationJob?.cancel()
        val applied = applyLocation(GeoPoint(latitude, longitude, null, 0), target)
        _state.update {
            it.copy(locationLoading = false, locationError = null)
        }
        return applied
    }

    private fun applyLocation(point: GeoPoint, target: LocationTarget): Boolean {
        val draft = _state.value.draft ?: return false
        if (_state.value.sending || !supportsTarget(draft, target)) return false
        if (target == LocationTarget.END) {
            val start = GeoPoint(draft.latitude ?: return false, draft.longitude ?: return false, null, 0)
            if (!validSegment(start, point)) return false
            editDraft { it.copy(extentEnd = point) }
        } else {
            editDraft {
                it.copy(
                    latitude = point.latitude,
                    longitude = point.longitude,
                    accuracyM = point.accuracyM,
                    area = if (target == LocationTarget.START) ReportArea.SEGMENT else ReportArea.POINT,
                    extentEnd = it.extentEnd?.takeIf { end -> target == LocationTarget.START && validSegment(point, end) },
                )
            }
        }
        return true
    }

    private fun supportsTarget(draft: ReportDraft, target: LocationTarget): Boolean = when (target) {
        LocationTarget.POINT -> draft.area == ReportArea.POINT
        LocationTarget.START -> draft.area != ReportArea.POINT
        LocationTarget.END -> draft.area == ReportArea.SEGMENT
    }

    private fun validSegment(start: GeoPoint, end: GeoPoint): Boolean =
        org.osmdroid.util.GeoPoint(start.latitude, start.longitude)
            .distanceToAsDouble(org.osmdroid.util.GeoPoint(end.latitude, end.longitude)) in 5.0..2_000.0

    fun selectCategory(category: ReportCategory) {
        editDraft {
            it.copy(categoryId = category.id, categorySlug = category.slug, severity = category.defaultSeverity)
        }
    }

    fun selectSeverity(severity: Severity) {
        editDraft { it.copy(severity = severity) }
    }

    fun updateNotes(notes: String) {
        if (notes.length > CaptureDraftValidator.MAX_NOTES) return
        editDraft { it.copy(notes = notes) }
    }

    fun dismissError() {
        _state.update { it.copy(formError = null) }
    }

    fun saveLocal(onSaved: () -> Unit) {
        val draft = _state.value.draft ?: return
        if (_state.value.sending) return
        locationJob?.cancel()
        _state.update { it.copy(sending = true, locationLoading = false) }
        viewModelScope.launch {
            draftWrites.withLock {
                drafts.save(draft.copy(status = DraftStatus.LOCAL, lastError = null, lastErrorCode = null))
            }
            _state.update { it.copy(sending = false) }
            onSaved()
        }
    }

    fun submit(onCreated: (CreatedReport) -> Unit, onQueued: () -> Unit, onSaved: () -> Unit = {}) {
        val draft = _state.value.draft ?: return
        if (_state.value.sending) return
        val user = sessions.currentUser.value?.takeIf { it.role == UserRole.CITIZEN }
        if (user == null) {
            saveLocal(onSaved)
            return
        }
        if (draft.userId != null && draft.userId != user.id) return
        val currentCategory = _state.value.catalog?.categories?.firstOrNull { it.slug == draft.categorySlug }
        val ownedDraft = draft.copy(userId = user.id, categoryId = currentCategory?.id ?: draft.categoryId)
        CaptureDraftValidator.firstError(ownedDraft)?.let { error ->
            _state.update { it.copy(formError = error) }
            return
        }
        locationJob?.cancel()
        _state.update { it.copy(draft = ownedDraft, sending = true, formError = null, locationLoading = false) }
        viewModelScope.launch {
            draftWrites.withLock {
                drafts.save(ownedDraft)
                drafts.updateStatus(draft.clientUuid, DraftStatus.SYNCING)
            }
            val outcome = if (connectivity.isOnline.value) reportRepository.submit(ownedDraft)
            else SubmitOutcome.Queued("Guardado en este celular. Se enviará al recuperar la conexión.")
            when (outcome) {
                is SubmitOutcome.Created -> {
                    drafts.updateStatus(
                        draft.clientUuid,
                        DraftStatus.SYNCED,
                        serverReportId = outcome.report.id,
                    )
                    _state.update { it.copy(sending = false, created = outcome.report) }
                    onCreated(outcome.report)
                }
                is SubmitOutcome.Queued -> {
                    drafts.updateStatus(draft.clientUuid, DraftStatus.QUEUED, error = outcome.message)
                    syncTrigger.enqueue()
                    _state.update { it.copy(sending = false, queued = true) }
                    onQueued()
                }
                is SubmitOutcome.NeedsReview -> {
                    drafts.updateStatus(draft.clientUuid, DraftStatus.NEEDS_REVIEW, error = outcome.message)
                    _state.update { it.copy(sending = false, formError = outcome.message) }
                }
                is SubmitOutcome.AuthRequired -> {
                    drafts.updateStatus(
                        draft.clientUuid,
                        DraftStatus.RETRYABLE,
                        error = outcome.message,
                        errorCode = "AUTH_REQUIRED",
                    )
                    _state.update { it.copy(sending = false, formError = outcome.message) }
                }
                is SubmitOutcome.Failed -> {
                    drafts.updateStatus(draft.clientUuid, DraftStatus.PERMANENT_FAILURE, error = outcome.message)
                    _state.update { it.copy(sending = false, formError = outcome.message) }
                }
            }
        }
    }

    private fun editDraft(transform: (ReportDraft) -> ReportDraft) {
        if (_state.value.sending) return
        val draft = _state.value.draft ?: return
        val updated = transform(draft)
        _state.update { it.copy(draft = updated, formError = null) }
        viewModelScope.launch { draftWrites.withLock { drafts.save(updated) } }
    }
}
