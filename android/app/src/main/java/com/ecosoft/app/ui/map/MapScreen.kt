package com.ecosoft.app.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecosoft.app.core.designsystem.component.EcoFab
import com.ecosoft.app.core.designsystem.component.EcoPrimaryButton
import com.ecosoft.app.core.designsystem.component.EcoSecondaryButton
import com.ecosoft.app.core.designsystem.component.FilterPill
import com.ecosoft.app.core.designsystem.component.MapLegend
import com.ecosoft.app.core.designsystem.component.PriorityChip
import com.ecosoft.app.core.designsystem.component.StatusChip
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoShape
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoTheme
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.ui.common.EcoAsyncImage
import com.ecosoft.app.domain.map.MAX_MAP_ZOOM
import com.ecosoft.app.domain.map.MapViewport
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportSummary
import com.ecosoft.app.ui.common.EcoShell
import com.ecosoft.app.ui.home.formatRelative
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.graphics.toArgb
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView

/**
 * Mapa (D5-T1..T4): OpenStreetMap tiles via osmdroid with priority markers,
 * grid clusters, filters, legend and preview sheet. No API key required.
 */
@Composable
fun MapScreen(
    municipal: Boolean,
    selectedRoute: String?,
    destinations: List<com.ecosoft.app.core.designsystem.component.EcoBottomDestination>,
    onSelect: (String) -> Unit,
    onOpenReport: (String) -> Unit,
    onStartCapture: () -> Unit,
    onOpenZones: (() -> Unit)? = null,
    viewModel: MapViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    EcoShell(
        title = if (municipal) "Mapa municipal" else "Mapa",
        destinations = destinations,
        selectedRoute = selectedRoute,
        onSelect = onSelect,
        actions = {
            if (municipal && onOpenZones != null) {
                com.ecosoft.app.core.designsystem.component.EcoTextAction(
                    text = "Zonas",
                    onClick = onOpenZones,
                )
            }
        },
    ) {
        MapCanvas(state = state, viewModel = viewModel, onStartCapture = onStartCapture)
        if (state.selected != null) {
            ReportPreviewSheet(
                report = state.selected!!,
                onDismiss = { viewModel.select(null) },
                onOpenReport = { reportId ->
                    viewModel.select(null)
                    onOpenReport(reportId)
                },
            )
        }
    }
}

@Composable
private fun MapCanvas(
    state: MapUiState,
    viewModel: MapViewModel,
    onStartCapture: () -> Unit,
) {
    val context = LocalContext.current
    val priorityHigh = MaterialTheme.colorScheme.error.toArgb()
    val priorityMedium = MaterialTheme.colorScheme.tertiary.toArgb()
    val priorityLow = EcoTheme.colors.success.toArgb()
    val clusterColor = MaterialTheme.colorScheme.primaryContainer.toArgb()
    val labelColor = MaterialTheme.colorScheme.onPrimaryContainer.toArgb()

    val overlay = remember { ReportsOverlay() }
    var mapView by remember { mutableStateOf<MapView?>(null) }

    LaunchedEffect(mapView) {
        val map = mapView ?: return@LaunchedEffect
        if (!map.overlays.contains(overlay)) map.overlays.add(overlay)
        map.invalidate()
    }
    LaunchedEffect(overlay, viewModel) {
        overlay.onClusterClick = { cluster, map ->
            if (cluster.isCluster) {
                map.controller.animateTo(GeoPoint(cluster.latitude, cluster.longitude))
                map.controller.setZoom(
                    (map.zoomLevelDouble + 2).coerceAtMost(MAX_MAP_ZOOM.toDouble()),
                )
            } else {
                viewModel.select(cluster.reports.first())
            }
        }
    }
    LaunchedEffect(
        state.clusters,
        priorityHigh,
        priorityMedium,
        priorityLow,
        clusterColor,
        labelColor,
    ) {
        overlay.bitmapFor = { cluster ->
            MapMarkerPainter.bitmapFor(
                context = context,
                cluster = cluster,
                highColor = priorityHigh,
                mediumColor = priorityMedium,
                lowColor = priorityLow,
                clusterColor = clusterColor,
                clusterTextColor = labelColor,
            )
        }
        overlay.clusters = state.clusters
        mapView?.invalidate()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        EcoMapView(
            initialViewport = state.viewport,
            modifier = Modifier
                .fillMaxSize()
                .semantics {
                    contentDescription =
                        "Mapa con ${state.reports.size} reportes en ${state.clusters.size} grupos"
                },
            onViewportChanged = viewModel::onViewportChanged,
            onMapReady = { mapView = it },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(EcoSpacing.page),
            verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
        ) {
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), EcoShape.full)
                    .padding(horizontal = EcoSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(EcoSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterPill(
                    label = "Todas",
                    selected = state.filters.isEmpty(),
                    onClick = viewModel::clearFilters,
                )
                Priority.entries.forEach { priority ->
                    FilterPill(
                        label = priority.label,
                        selected = state.filters == setOf(priority),
                        onClick = { viewModel.setPriorityFilter(priority) },
                    )
                }
            }
            MapLegend()
        }

        Text(
            text = "© OpenStreetMap contributors",
            style = EcoType.caption,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = EcoSpacing.page, bottom = EcoSpacing.page)
                .background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    EcoShape.sm,
                )
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )

        if (state.tooMany) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 150.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = EcoShape.md,
            ) {
                Text(
                    text = "Acerca el mapa para ver todos los reportes",
                    style = EcoType.bodySm,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = EcoSpacing.md, vertical = EcoSpacing.sm),
                )
            }
        }

        state.error?.let { error ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 200.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                shape = EcoShape.md,
            ) {
                Row(
                    modifier = Modifier.padding(EcoSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = error,
                        style = EcoType.bodySm,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Spacer(Modifier.width(EcoSpacing.sm))
                    com.ecosoft.app.core.designsystem.component.EcoTextAction(
                        text = "Reintentar",
                        onClick = viewModel::retry,
                    )
                }
            }
        }

        if (state.clusters.isEmpty() && !state.loading && state.error == null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 170.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = EcoShape.md,
            ) {
                Text(
                    text = "No hay reportes en esta zona. Mueve el mapa o crea el primero.",
                    style = EcoType.bodySm,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(EcoSpacing.md),
                )
            }
        }

        EcoFab(
            onClick = onStartCapture,
            contentDescription = "Reportar punto",
            icon = EcoIcons.Add,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(EcoSpacing.page),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportPreviewSheet(
    report: ReportSummary,
    onDismiss: () -> Unit,
    onOpenReport: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = EcoSpacing.page)
                .padding(bottom = EcoSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(72.dp),
                ) {
                    if (report.thumbUrl != null) {
                        EcoAsyncImage(
                            model = report.thumbUrl,
                            contentDescription = "Foto del reporte de ${report.category.name}",
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(EcoIcons.Photo, contentDescription = null)
                        }
                    }
                }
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
                        text = "${formatRelative(report.capturedAtEpochMs)} · ${report.status.label}",
                        style = EcoType.bodySm,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(EcoSpacing.xs))
                    Row(horizontalArrangement = Arrangement.spacedBy(EcoSpacing.xs)) {
                        PriorityChip(report.priority)
                        StatusChip(report.status)
                    }
                }
            }
            if (report.activeCount > 1) {
                Text(
                    text = "${report.activeCount} reportes activos en este punto",
                    style = EcoType.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            EcoPrimaryButton(
                text = "Ver detalle",
                onClick = { onOpenReport(report.id) },
                fullWidth = true,
            )
        }
    }
}

private fun priorityLabel(priority: Priority): String = "Prioridad ${priority.label.lowercase()}"
