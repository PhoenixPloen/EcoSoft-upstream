package com.ecosoft.app.ui.pending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecosoft.app.core.session.SessionManager
import com.ecosoft.app.domain.model.UserRole
import kotlinx.coroutines.flow.combine
import com.ecosoft.app.data.sync.ConnectivityObserver
import com.ecosoft.app.data.sync.ReportSyncScheduler
import com.ecosoft.app.data.sync.StorageMaintenance
import com.ecosoft.app.domain.model.DraftStatus
import com.ecosoft.app.domain.model.ReportCategory
import com.ecosoft.app.domain.model.ReportDraft
import com.ecosoft.app.domain.repository.CatalogRepository
import com.ecosoft.app.domain.repository.DraftRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PendingItem(
    val draft: ReportDraft,
    val categoryName: String,
    val streamName: String,
    val streamColorToken: String,
    val hasPhoto: Boolean,
)

data class PendingUiState(
    val items: List<PendingItem> = emptyList(),
    val online: Boolean = true,
    val loading: Boolean = true,
    val waiting: Int = 0,
    val saved: Int = 0,
    val withError: Int = 0,
    val storageBytes: Long = 0,
    val storageWarning: Boolean = false,
)

/** Offline queue screen state (D6-T4). */
@HiltViewModel
class PendingViewModel @Inject constructor(
    private val drafts: DraftRepository,
    private val catalogRepository: CatalogRepository,
    private val connectivity: ConnectivityObserver,
    private val scheduler: ReportSyncScheduler,
    private val storage: StorageMaintenance,
    private val sessions: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(PendingUiState())
    val state: StateFlow<PendingUiState> = _state.asStateFlow()

    private var categories: Map<String, ReportCategory> = emptyMap()

    init {
        viewModelScope.launch {
            categories = runCatching { catalogRepository.load() }.getOrNull()
                ?.categories
                ?.associateBy { it.slug }
                .orEmpty()
            refreshStorage()
            combine(drafts.observeQueue(), sessions.currentUser) { queue, user ->
                queue.filter { draft ->
                    draft.userId == null || (user?.role == UserRole.CITIZEN && draft.userId == user.id)
                }
            }.collect { queue -> apply(queue) }
        }
        viewModelScope.launch {
            connectivity.isOnline.collect { online -> _state.update { it.copy(online = online) } }
        }
    }

    private fun apply(queue: List<ReportDraft>) {
        val items = queue.map { draft ->
            val category = draft.categorySlug?.let(categories::get)
            PendingItem(
                draft = draft,
                categoryName = category?.name ?: draft.categorySlug?.replaceFirstChar { it.uppercase() }
                    ?: "Reporte",
                streamName = category?.stream?.name.orEmpty(),
                streamColorToken = category?.stream?.colorToken ?: "stream-special",
                hasPhoto = draft.imagePath.isNotBlank() && File(draft.imagePath).exists(),
            )
        }
        _state.update {
            it.copy(
                items = items,
                loading = false,
                waiting = items.count {
                    it.draft.status == DraftStatus.QUEUED ||
                        it.draft.status == DraftStatus.RETRYABLE ||
                        it.draft.status == DraftStatus.SYNCING
                },
                saved = items.count { it.draft.status in setOf(DraftStatus.LOCAL, DraftStatus.DRAFT) },
                withError = items.count {
                    it.draft.status == DraftStatus.NEEDS_REVIEW ||
                        it.draft.status == DraftStatus.PERMANENT_FAILURE
                },
            )
        }
    }

    fun retry(draft: ReportDraft) {
        viewModelScope.launch {
            drafts.resetForRetry(draft.clientUuid)
            scheduler.forceRun()
        }
    }

    fun retryAll() {
        viewModelScope.launch {
            _state.value.items
                .filter { it.draft.userId != null && it.draft.status == DraftStatus.RETRYABLE }
                .forEach { drafts.resetForRetry(it.draft.clientUuid) }
            scheduler.forceRun()
        }
    }

    fun discard(draft: ReportDraft) {
        viewModelScope.launch {
            runCatching { File(draft.imagePath).delete() }
            runCatching { File(draft.thumbPath).delete() }
            drafts.delete(draft.clientUuid)
            refreshStorage()
        }
    }

    private fun refreshStorage() {
        val stats = storage.stats()
        _state.update {
            it.copy(
                storageBytes = stats.usedBytes,
                storageWarning = stats.usedBytes > StorageMaintenance.WARN_BYTES ||
                    stats.fileCount > StorageMaintenance.WARN_DRAFTS * 2,
            )
        }
    }
}
