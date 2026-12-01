package com.ecosoft.app.ui.municipal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecosoft.app.core.designsystem.component.EcoCard
import com.ecosoft.app.core.designsystem.component.EcoEmptyState
import com.ecosoft.app.core.designsystem.component.EcoErrorState
import com.ecosoft.app.core.designsystem.component.EcoLoading
import com.ecosoft.app.core.designsystem.component.EcoTextAction
import com.ecosoft.app.core.designsystem.component.FilterPill
import com.ecosoft.app.core.designsystem.component.PriorityChip
import com.ecosoft.app.core.designsystem.component.StatusChip
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoShape
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoTheme
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportSummary
import com.ecosoft.app.ui.common.EcoAsyncImage
import com.ecosoft.app.ui.common.EcoShell
import com.ecosoft.app.ui.common.MunicipalDestinations
import com.ecosoft.app.ui.home.formatRelative
import kotlin.math.roundToInt

/** Municipal prioritized inbox (D7-T2). */
@Composable
fun MunicipalInboxScreen(
    selectedRoute: String?,
    onSelect: (String) -> Unit,
    onOpenReport: (String) -> Unit,
    viewModel: MunicipalInboxViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var filtersOpen by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(listState, state.items.size, state.endReached) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { last ->
                if (last >= state.items.size - 3) viewModel.loadMore()
            }
    }

    EcoShell(
        title = "Reportes priorizados",
        destinations = MunicipalDestinations,
        selectedRoute = selectedRoute,
        onSelect = onSelect,
        actions = {
            EcoTextAction(
                text = if (state.filters.activeCount == 0) {
                    "Filtros"
                } else {
                    "Filtros (${state.filters.activeCount})"
                },
                onClick = { filtersOpen = true },
            )
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "${state.counts.pending} pendientes · ${state.counts.inAttention} en atención",
                style = EcoType.bodySm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = EcoSpacing.page, vertical = EcoSpacing.xs),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = EcoSpacing.page),
                horizontalArrangement = Arrangement.spacedBy(EcoSpacing.xs),
            ) {
                CountPill("Alta", state.counts.high, Priority.HIGH) { viewModel.togglePriority(Priority.HIGH) }
                CountPill("Media", state.counts.medium, Priority.MEDIUM) { viewModel.togglePriority(Priority.MEDIUM) }
                CountPill("Baja", state.counts.low, Priority.LOW) { viewModel.togglePriority(Priority.LOW) }
            }

            when {
                state.loading -> EcoLoading(
                    modifier = Modifier.padding(EcoSpacing.page),
                    rows = 4,
                )
                state.error != null -> EcoErrorState(
                    message = state.error!!,
                    onRetry = viewModel::refresh,
                    modifier = Modifier.padding(EcoSpacing.page),
                )
                state.items.isEmpty() -> EcoEmptyState(
                    icon = EcoIcons.Pending,
                    title = "No hay reportes con estos filtros",
                    body = "Prueba con otros filtros o vuelve a la bandeja completa.",
                    ctaLabel = "Limpiar filtros",
                    onCta = viewModel::clearFilters,
                    modifier = Modifier.padding(top = EcoSpacing.lg),
                )
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = EcoSpacing.page,
                        end = EcoSpacing.page,
                        top = EcoSpacing.sm,
                        bottom = EcoSpacing.xl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
                ) {
                    items(state.items, key = { it.id }) { report ->
                        PrioritizedCard(report = report, onClick = { onOpenReport(report.id) })
                    }
                    if (state.loadingMore) {
                        item(key = "loading-more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(EcoSpacing.md),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (filtersOpen) {
        InboxFiltersSheet(
            filters = state.filters,
            categories = state.categories,
            zones = state.zones,
            onDismiss = { filtersOpen = false },
            onApply = { filters ->
                filtersOpen = false
                viewModel.applyFilters(filters)
            },
            onClear = {
                filtersOpen = false
                viewModel.clearFilters()
            },
        )
    }
}

@Composable
private fun CountPill(
    label: String,
    count: Int,
    priority: Priority,
    onClick: () -> Unit,
) {
    val selected = false
    FilterPill(label = "$label $count", selected = selected, onClick = onClick)
}

@Composable
private fun PrioritizedCard(report: ReportSummary, onClick: () -> Unit) {
    EcoCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScoreBadge(report)
            Spacer(Modifier.width(EcoSpacing.md))
            EcoAsyncImage(
                model = report.thumbUrl,
                contentDescription = "Foto del reporte de ${report.category.name}",
                modifier = Modifier
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, EcoShape.md),
            )
            Spacer(Modifier.width(EcoSpacing.md))
            Column(Modifier.weight(1f)) {
                Text(
                    text = report.category.name,
                    style = EcoType.titleMd,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatRelative(report.capturedAtEpochMs),
                    style = EcoType.bodySm,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = EcoSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(EcoSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PriorityChip(report.priority)
            StatusChip(report.status)
        }
        report.nearestZone?.let { zone ->
            Text(
                text = zone.distanceToEdgeM?.let {
                    "A ${it.roundToInt()} m de ${zone.name}"
                } ?: zone.name,
                style = EcoType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (report.activeCount > 1) {
            Text(
                text = "${report.activeCount} reportes en este punto",
                style = EcoType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ScoreBadge(report: ReportSummary) {
    val (background, content) = when (report.priority) {
        Priority.HIGH -> MaterialTheme.colorScheme.errorContainer to
            MaterialTheme.colorScheme.onErrorContainer
        Priority.MEDIUM -> MaterialTheme.colorScheme.tertiaryContainer to
            MaterialTheme.colorScheme.onTertiaryContainer
        Priority.LOW -> EcoTheme.colors.successContainer to EcoTheme.colors.onSuccessContainer
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .background(background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = report.priorityScore.roundToInt().toString(),
            style = EcoType.labelLg,
            color = content,
        )
    }
}
