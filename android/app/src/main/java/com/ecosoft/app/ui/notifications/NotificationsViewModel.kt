package com.ecosoft.app.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.domain.model.AppNotification
import com.ecosoft.app.domain.repository.NotificationsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Citizen notification inbox (D8): paginated, unread badge, mark-as-read. */
@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val repository: NotificationsRepository,
) : ViewModel() {

    data class UiState(
        val items: List<AppNotification> = emptyList(),
        val page: Int = 1,
        val total: Int = 0,
        val unreadCount: Int = 0,
        val endReached: Boolean = false,
        val loading: Boolean = false,
        val refreshing: Boolean = false,
        val loadingMore: Boolean = false,
        val markingAll: Boolean = false,
        val error: String? = null,
    ) {
        val showEmpty: Boolean
            get() = !loading && error == null && items.isEmpty()
    }

    private val _state = MutableStateFlow(UiState())
    val state = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (_state.value.refreshing || _state.value.loading) return
        _state.update { it.copy(refreshing = true, error = null) }
        viewModelScope.launch {
            runCatching { repository.list(page = 1, pageSize = PAGE_SIZE) }
                .onSuccess { page ->
                    _state.update {
                        it.copy(
                            items = page.items,
                            page = page.page,
                            total = page.total,
                            unreadCount = page.unreadCount,
                            endReached = page.items.size >= page.total,
                            refreshing = false,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(refreshing = false, error = error.toMessage())
                    }
                }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.endReached || current.loadingMore || current.loading || current.refreshing) return
        _state.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            runCatching { repository.list(page = current.page + 1, pageSize = PAGE_SIZE) }
                .onSuccess { page ->
                    _state.update {
                        val combined = (it.items + page.items).distinctBy(AppNotification::id)
                        it.copy(
                            items = combined,
                            page = page.page,
                            total = page.total,
                            unreadCount = page.unreadCount,
                            endReached = page.items.isEmpty() || combined.size >= page.total,
                            loadingMore = false,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(loadingMore = false, error = error.toMessage())
                    }
                }
        }
    }

    fun markRead(notificationId: String) {
        val target = _state.value.items.firstOrNull { it.id == notificationId } ?: return
        if (!target.isUnread) return
        // Optimistic: the tap also navigates, so the badge must update now.
        _state.update { state ->
            state.copy(
                items = state.items.map {
                    if (it.id == notificationId) it.copy(readAt = java.time.Instant.now()) else it
                },
                unreadCount = (state.unreadCount - 1).coerceAtLeast(0),
            )
        }
        viewModelScope.launch {
            runCatching { repository.markRead(notificationId) }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            error = error.toMessage(),
                            items = it.items.map {
                                if (it.id == notificationId) it.copy(readAt = null) else it
                            },
                            unreadCount = it.unreadCount + 1,
                        )
                    }
                }
        }
    }

    fun markAllRead() {
        if (_state.value.unreadCount == 0 || _state.value.markingAll) return
        _state.update { it.copy(markingAll = true) }
        viewModelScope.launch {
            runCatching { repository.markAllRead() }
                .onSuccess {
                    _state.update { state ->
                        state.copy(
                            items = state.items.map { it.copy(readAt = java.time.Instant.now()) },
                            unreadCount = 0,
                            markingAll = false,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(markingAll = false, error = error.toMessage())
                    }
                }
        }
    }

    fun consumeError() {
        _state.update { it.copy(error = null) }
    }

    private fun Throwable.toMessage(): String = when (this) {
        is DomainError.Network -> "Sin conexión. Revisa tu red e inténtalo de nuevo."
        is DomainError.Timeout -> "La consulta tardó demasiado. Reintenta."
        is DomainError.Api -> detail ?: "No pudimos cargar la bandeja."
        else -> "No pudimos cargar la bandeja."
    }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
