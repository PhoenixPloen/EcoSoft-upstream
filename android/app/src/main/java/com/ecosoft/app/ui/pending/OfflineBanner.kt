package com.ecosoft.app.ui.pending

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecosoft.app.core.designsystem.component.EcoTextAction
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.data.sync.ConnectivityObserver
import com.ecosoft.app.domain.repository.DraftRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SyncBannerState(
    val online: Boolean = true,
    val pending: Int = 0,
) {
    val visible: Boolean get() = !online || pending > 0
    val text: String
        get() = when {
            !online && pending > 0 -> "Sin conexión · $pending reportes pendientes"
            !online -> "Sin conexión"
            pending == 1 -> "Sincronizando 1 reporte…"
            else -> "Sincronizando $pending reportes…"
        }
}

@HiltViewModel
class SyncBannerViewModel @Inject constructor(
    drafts: DraftRepository,
    connectivity: ConnectivityObserver,
) : ViewModel() {
    val state: StateFlow<SyncBannerState> = combine(
        connectivity.isOnline,
        drafts.observePendingCount(),
    ) { online, pending -> SyncBannerState(online, pending) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncBannerState())
}

/** 40 dp tertiary banner shown on Home and "Mis reportes" (D6 §4.1). */
@Composable
fun OfflineBanner(
    onSee: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SyncBannerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!state.visible) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .background(MaterialTheme.colorScheme.tertiaryContainer)
            .padding(horizontal = EcoSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (state.online) EcoIcons.InProgress else EcoIcons.Offline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(EcoSpacing.sm))
        Text(
            text = state.text,
            style = EcoType.bodySm,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.weight(1f),
        )
        EcoTextAction(text = "Ver", onClick = onSee)
    }
}
