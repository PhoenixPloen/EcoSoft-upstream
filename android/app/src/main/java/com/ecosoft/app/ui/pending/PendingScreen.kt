package com.ecosoft.app.ui.pending

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecosoft.app.core.designsystem.component.EcoCard
import com.ecosoft.app.core.designsystem.component.EcoDialog
import com.ecosoft.app.core.designsystem.component.EcoPrimaryButton
import com.ecosoft.app.core.designsystem.component.EcoSecondaryButton
import com.ecosoft.app.core.designsystem.component.EcoTextAction
import com.ecosoft.app.core.designsystem.component.EcoTopBar
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoShape
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoTheme
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.core.designsystem.theme.streamFor
import com.ecosoft.app.domain.model.DraftStatus
import com.ecosoft.app.domain.model.ReportDraft
import com.ecosoft.app.ui.common.EcoFileImage
import com.ecosoft.app.ui.home.formatRelative
import java.text.DecimalFormat

/** "Reportes pendientes" (D6-T4): queue states, retry, review and discard. */
@Composable
fun PendingScreen(
    onBack: () -> Unit,
    onReview: (String) -> Unit,
    onStartCapture: () -> Unit,
    guest: Boolean,
    onLogin: () -> Unit,
    viewModel: PendingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var discardTarget by remember { mutableStateOf<ReportDraft?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        EcoTopBar(
            title = if (guest) "Reportes guardados" else "Reportes pendientes",
            navigationIcon = EcoIcons.Back,
            onNavigationClick = onBack,
        )
        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.items.isEmpty() -> SyncedState(onStartCapture = onStartCapture, guest = guest)
            else -> {
                Column(modifier = Modifier.padding(horizontal = EcoSpacing.page)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = buildSummary(state.saved, state.waiting, state.withError),
                            style = EcoType.bodySm,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (!guest && state.items.any { it.draft.userId != null && it.draft.status == DraftStatus.RETRYABLE }) {
                            EcoTextAction(text = "Reintentar todo", onClick = viewModel::retryAll)
                        }
                    }
                    if (guest) {
                        Text(
                            "Puedes revisar tus borradores sin conexión. Inicia sesión cuando tengas internet para enviarlos.",
                            style = EcoType.bodySm,
                            modifier = Modifier.padding(vertical = EcoSpacing.sm),
                        )
                        EcoPrimaryButton("Iniciar sesión para enviar", onLogin, fullWidth = true)
                    } else if (!state.online) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = EcoShape.md,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = EcoSpacing.sm),
                        ) {
                            Row(
                                modifier = Modifier.padding(EcoSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(EcoIcons.WifiOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(EcoSpacing.sm))
                                Text(
                                    text = "Se enviarán cuando recuperes conexión.",
                                    style = EcoType.bodySm,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                    }
                    if (!guest && state.items.any { it.draft.userId == null || it.draft.status == DraftStatus.LOCAL }) {
                        Text(
                            "Abre un borrador para confirmar los datos y enviarlo con tu cuenta.",
                            style = EcoType.bodySm,
                            modifier = Modifier.padding(top = EcoSpacing.sm),
                        )
                    }
                    if (state.storageWarning) {
                        Text(
                            text = "El almacenamiento local de reportes supera el límite recomendado. Sincroniza o descarta pendientes.",
                            style = EcoType.caption,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = EcoSpacing.xs),
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = EcoSpacing.page,
                        end = EcoSpacing.page,
                        top = EcoSpacing.md,
                        bottom = EcoSpacing.xl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
                ) {
                    items(state.items, key = { it.draft.clientUuid }) { item ->
                        PendingCard(
                            item = item,
                            onRetry = { viewModel.retry(item.draft) },
                            onReview = { onReview(item.draft.clientUuid) },
                            onDiscard = { discardTarget = item.draft },
                        )
                    }
                    item(key = "storage") {
                        Text(
                            text = "Uso local: ${DecimalFormat("0.0").format(state.storageBytes / 1024.0 / 1024.0)} MB",
                            style = EcoType.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = EcoSpacing.sm),
                        )
                    }
                }
            }
        }
    }

    discardTarget?.let { draft ->
        EcoDialog(
            title = "¿Descartar reporte?",
            text = "Se eliminará este reporte y su foto del dispositivo. Esta acción no se puede deshacer.",
            confirmLabel = "Descartar",
            onConfirm = {
                viewModel.discard(draft)
                discardTarget = null
            },
            onDismissRequest = { discardTarget = null },
            dismissLabel = "Cancelar",
            destructive = true,
        )
    }
}

@Composable
private fun SyncedState(onStartCapture: () -> Unit, guest: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(EcoSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(EcoSpacing.md),
    ) {
        Icon(
            EcoIcons.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = EcoTheme.colors.success,
        )
        Text(
            text = if (guest) "Aún no hay reportes guardados" else "Todo está sincronizado",
            style = EcoType.titleMd,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = if (guest) "Puedes tomar una foto y guardar el reporte en este celular." else "No tienes reportes esperando conexión.",
            style = EcoType.bodyMd,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        EcoPrimaryButton(text = "Reportar un punto", onClick = onStartCapture)
    }
}

@Composable
private fun PendingCard(
    item: PendingItem,
    onRetry: () -> Unit,
    onReview: () -> Unit,
    onDiscard: () -> Unit,
) {
    val draft = item.draft
    val streamColors = EcoTheme.colors.streamFor(item.streamColorToken)
    EcoCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EcoFileImage(
                path = draft.thumbPath,
                contentDescription = "Foto del reporte de ${item.categoryName}",
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, EcoShape.md),
            )
            Spacer(Modifier.width(EcoSpacing.md))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.categoryName,
                    style = EcoType.titleMd,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.streamName.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(streamColors.color, EcoShape.full),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = item.streamName,
                            style = EcoType.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = "${formatRelative(draft.capturedAtEpochMs)} · " +
                        if (draft.userId == null) "Guardado en el celular" else localStatusLabel(draft.status),
                    style = EcoType.bodySm,
                    color = if (draft.status == DraftStatus.NEEDS_REVIEW ||
                        draft.status == DraftStatus.PERMANENT_FAILURE
                    ) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                draft.lastError?.let { error ->
                    Text(
                        text = error,
                        style = EcoType.caption,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (draft.status == DraftStatus.SYNCING) {
                    Spacer(Modifier.height(EcoSpacing.xs))
                    androidx.compose.material3.LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = EcoSpacing.xs),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                draft.status == DraftStatus.SYNCING -> Unit
                draft.userId == null || draft.status in setOf(
                    DraftStatus.DRAFT, DraftStatus.LOCAL, DraftStatus.NEEDS_REVIEW,
                ) -> EcoTextAction(text = "Revisar", onClick = onReview)
                draft.status == DraftStatus.QUEUED || draft.status == DraftStatus.RETRYABLE ->
                    EcoTextAction(text = "Reintentar", onClick = onRetry)
            }
            if (draft.status != DraftStatus.SYNCING && draft.status != DraftStatus.SYNCED) {
                EcoTextAction(text = "Descartar", onClick = onDiscard)
            }
        }
    }
}

private fun buildSummary(saved: Int, waiting: Int, withError: Int): String = buildList {
    if (saved > 0) add("$saved en el celular")
    if (waiting > 0) add("$waiting pendientes de envío")
    if (withError > 0) add("$withError por revisar")
}.joinToString(" · ").ifEmpty { "Reportes en este celular" }

private fun localStatusLabel(status: DraftStatus): String = when (status) {
    DraftStatus.QUEUED -> "Pendiente de envío"
    DraftStatus.SYNCING -> "Enviando…"
    DraftStatus.RETRYABLE -> "Se reintentará"
    DraftStatus.NEEDS_REVIEW -> "Revisar reporte"
    DraftStatus.PERMANENT_FAILURE -> "No se pudo enviar"
    DraftStatus.SYNCED -> "Sincronizado"
    DraftStatus.DRAFT, DraftStatus.LOCAL -> "Borrador"
}
