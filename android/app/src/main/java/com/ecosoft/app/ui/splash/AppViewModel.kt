package com.ecosoft.app.ui.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecosoft.app.core.session.SessionManager
import com.ecosoft.app.domain.model.SessionState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** App-level session observer for the navigation shell (D2-T11). */
@HiltViewModel
class AppViewModel @Inject constructor(
    private val sessionManager: SessionManager,
) : ViewModel() {

    val sessionState: StateFlow<SessionState> = sessionManager.state

    /** Warm-app deep-link events (D8): notification/deep link while logged in. */
    val deepLinkReport: StateFlow<String?> = sessionManager.deepLinkReport

    /** Reads the persisted session once; never blocks on the network. */
    fun restore() {
        viewModelScope.launch { sessionManager.restore() }
    }

    /** Returns and clears the pending deep-link report id, if any. */
    fun consumePendingReportId(): String? = sessionManager.consumePendingReportId()

    /** Returns and clears the warm-app deep-link event, if any. */
    fun consumeDeepLinkEvent(): String? = sessionManager.consumeDeepLinkEvent()
}
