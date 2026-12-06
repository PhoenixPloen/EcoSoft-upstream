package com.ecosoft.app.ui.profile

import androidx.lifecycle.ViewModel
import com.ecosoft.app.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.lifecycle.viewModelScope
import com.ecosoft.app.core.session.SessionManager
import com.ecosoft.app.domain.model.User
import com.ecosoft.app.domain.repository.NotificationsRepository
import com.ecosoft.app.domain.usecase.LogoutUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val sessionManager: SessionManager,
    private val logoutUseCase: LogoutUseCase,
    private val authRepository: AuthRepository,
    notificationsRepository: NotificationsRepository,
) : ViewModel() {

    val user: StateFlow<User?> = sessionManager.currentUser

    /** D8: unread badge for the Notificaciones row (silent when offline). */
    val unreadCount: StateFlow<Int> = kotlinx.coroutines.flow.flow {
        while (true) {
            emit(runCatching { notificationsRepository.unreadCount() }.getOrDefault(0))
            kotlinx.coroutines.delay(60_000)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _deleting = MutableStateFlow(false)
    val deleting: StateFlow<Boolean> = _deleting.asStateFlow()

    private val _deleteError = MutableStateFlow<String?>(null)
    val deleteError: StateFlow<String?> = _deleteError.asStateFlow()

    fun logout() {
        viewModelScope.launch { logoutUseCase() }
    }

    fun deleteAccount() {
        if (_deleting.value) return
        _deleting.value = true
        _deleteError.value = null
        viewModelScope.launch {
            runCatching { authRepository.deleteAccount() }
                .onFailure { error ->
                    _deleteError.value = error.message ?: "No pudimos eliminar la cuenta."
                }
            _deleting.value = false
        }
    }

    fun clearDeleteError() {
        _deleteError.value = null
    }
}
