package com.ecosoft.app.ui.municipal

import android.graphics.drawable.BitmapDrawable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecosoft.app.core.designsystem.component.EcoCard
import com.ecosoft.app.core.designsystem.component.EcoErrorState
import com.ecosoft.app.core.designsystem.component.EcoLoading
import com.ecosoft.app.core.designsystem.component.EcoPrimaryButton
import com.ecosoft.app.core.designsystem.component.EcoSecondaryButton
import com.ecosoft.app.core.designsystem.component.EcoSnackbar
import com.ecosoft.app.core.designsystem.component.EcoTextField
import com.ecosoft.app.core.designsystem.component.EcoTopBar
import com.ecosoft.app.core.designsystem.component.PriorityChip
import com.ecosoft.app.core.designsystem.component.StatusChip
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoShape
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoTheme
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.domain.map.MapViewport
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.PriorityBreakdown
import com.ecosoft.app.domain.model.ReportDetail
import com.ecosoft.app.domain.model.ReportStatus
import com.ecosoft.app.ui.common.EcoAsyncImage
import com.ecosoft.app.ui.map.EcoMapView
import com.ecosoft.app.ui.map.MapMarkerPainter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import kotlin.math.roundToInt

/** Municipal detail: breakdown, context and audited actions (D7-T4). */
@Composable
fun MunicipalReportDetailScreen(
    onBack: () -> Unit,
    viewModel: MunicipalReportDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val rewards: com.ecosoft.app.ui.rewards.RewardsViewModel = hiltViewModel()
    val rewardsState by rewards.state.collectAsStateWithLifecycle()
    var verifyReward by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<StatusAction?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        EcoTopBar(
            title = "Reporte municipal",
            navigationIcon = EcoIcons.Back,
            onNavigationClick = onBack,
        )
        when {
            state.loading && state.detail == null -> EcoLoading(
                modifier = Modifier.padding(EcoSpacing.page),
                rows = 5,
            )
            state.error != null && state.detail == null -> EcoErrorState(
                message = state.error!!,
                onRetry = viewModel::load,
                modifier = Modifier.padding(EcoSpacing.page),
            )
            state.detail != null -> {
                val detail = state.detail!!
                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = EcoSpacing.page)
                            .padding(bottom = EcoSpacing.xl),
                        verticalArrangement = Arrangement.spacedBy(EcoSpacing.md),
                    ) {
                        DetailHero(detail)
                        Row(horizontalArrangement = Arrangement.spacedBy(EcoSpacing.xs)) {
                            PriorityChip(detail.priority)
                            StatusChip(detail.status)
                        }
                        ScoreCard(detail)
                        if (detail.status != ReportStatus.PENDING) {
                            EcoSecondaryButton(
                                text = if (rewardsState.verified) "Reporte validado para ecopuntos" else "Validar para ecopuntos",
                                onClick = { verifyReward = true },
                                enabled = !rewardsState.verified,
                                loading = rewardsState.working,
                                fullWidth = true,
                            )
                            rewardsState.message?.let { Text(it, style = EcoType.bodySm) }
                        }
                        detail.breakdown?.let { breakdown ->
                            BreakdownCard(breakdown)
                        }
                        detail.nearestZone?.let { zone ->
                            EcoCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Zona más influyente",
                                    style = EcoType.labelLg,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = zone.name,
                                    style = EcoType.titleMd,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                val distance = zone.distanceToEdgeM?.roundToInt()
                                Text(
                                    text = listOfNotNull(
                                        com.ecosoft.app.domain.model.SensitiveZone.typeLabel(zone.type),
                                        distance?.let { "a $it m del borde" },
                                    ).joinToString(" · "),
                                    style = EcoType.bodySm,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (detail.activeCount > 1) {
                            EcoCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "${detail.activeCount} reportes activos en este punto",
                                    style = EcoType.titleMd,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Radio del grupo: ${detail.clusterRadiusM} m en los últimos 30 días.",
                                    style = EcoType.bodySm,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (detail.aiLabels.isNotEmpty()) {
                            EcoCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Analizado con IA",
                                    style = EcoType.labelLg,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = detail.aiLabels.joinToString(", ") {
                                        "${it.text} ${(it.confidence * 100).roundToInt()}%"
                                    },
                                    style = EcoType.bodySm,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Sugerencia automática, sujeta a verificación.",
                                    style = EcoType.caption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        detail.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                            EcoCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Notas del ciudadano",
                                    style = EcoType.labelLg,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = notes,
                                    style = EcoType.bodyMd,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        LocationSection(detail)
                        TimelineSection(detail)
                    }
                    state.message?.let { message ->
                        EcoSnackbar(
                            message = message,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(EcoSpacing.page),
                        )
                        LaunchedEffect(message) {
                            kotlinx.coroutines.delay(4_000)
                            viewModel.consumeMessage()
                        }
                    }
                }
                ActionBar(
                    status = detail.status,
                    inProgress = state.actionInProgress,
                    onAction = { pendingAction = it },
                )
            }
        }
    }

    pendingAction?.let { action ->
        StatusDialog(
            action = action,
            detail = state.detail,
            inProgress = state.actionInProgress,
            onDismiss = { pendingAction = null },
            onConfirm = { note ->
                pendingAction = null
                viewModel.changeStatus(action.target, note)
            },
        )
    }
    if (verifyReward) {
        AlertDialog(
            onDismissRequest = { verifyReward = false },
            title = { Text("Acreditar ecopuntos") },
            text = { Text("Confirma que el reporte fue verificado y que no duplica un incidente ya acreditado.") },
            confirmButton = {
                TextButton(onClick = {
                    verifyReward = false
                    state.detail?.let { rewards.verify(it.id) }
                }) { Text("Acreditar") }
            },
            dismissButton = { TextButton(onClick = { verifyReward = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun DetailHero(detail: ReportDetail) {
    Column(verticalArrangement = Arrangement.spacedBy(EcoSpacing.xs)) {
        EcoAsyncImage(
            model = detail.imageUrl ?: detail.thumbUrl,
            contentDescription = "Foto del reporte de ${detail.category.name}",
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, EcoShape.lg),
        )
        Text(
            text = detail.category.name,
            style = EcoType.headlineLg,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Reportado el ${formatDate(detail.capturedAtEpochMs)} · ${detail.category.stream.name}",
            style = EcoType.bodySm,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ScoreCard(detail: ReportDetail) {
    val (container, content) = when (detail.priority) {
        Priority.HIGH -> MaterialTheme.colorScheme.errorContainer to
            MaterialTheme.colorScheme.onErrorContainer
        Priority.MEDIUM -> MaterialTheme.colorScheme.tertiaryContainer to
            MaterialTheme.colorScheme.onTertiaryContainer
        Priority.LOW -> EcoTheme.colors.successContainer to EcoTheme.colors.onSuccessContainer
    }
    EcoCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(container, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = detail.priorityScore.roundToInt().toString(),
                    style = EcoType.headlineMd,
                    color = content,
                )
            }
            Spacer(Modifier.width(EcoSpacing.md))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Prioridad ${detail.priority.label.lowercase()}",
                    style = EcoType.titleMd,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = detail.breakdown?.let { "Configuración v${it.configVersion}" }
                        ?: "Calculada por el servidor",
                    style = EcoType.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        detail.breakdown?.takeIf { it.appliedFloor }?.let { breakdown ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = EcoShape.md,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = EcoSpacing.sm),
            ) {
                Row(
                    modifier = Modifier.padding(EcoSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.Icon(
                        EcoIcons.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(EcoSpacing.sm))
                    Text(
                        text = "Score ajustado de ${breakdown.scoreBeforeFloor.roundToInt()} a 40: residuo peligroso",
                        style = EcoType.bodySm,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun BreakdownCard(breakdown: PriorityBreakdown) {
    EcoCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Cómo se calcula",
            style = EcoType.labelLg,
            color = MaterialTheme.colorScheme.onSurface,
        )
        BreakdownRow(
            label = "Tipo de residuo",
            value = breakdown.typeValue.roundToInt(),
            weight = breakdown.typeWeight,
        )
        BreakdownRow(
            label = "Severidad",
            value = breakdown.severityScore.roundToInt(),
            weight = breakdown.severityWeight,
        )
        BreakdownRow(
            label = "Proximidad",
            value = breakdown.proximityScore.roundToInt(),
            weight = breakdown.proximityWeight,
        )
        BreakdownRow(
            label = "Recurrencia",
            value = breakdown.frequencyScore.roundToInt(),
            weight = breakdown.frequencyWeight,
        )
        Text(
            text = "Pesos: tipo ${(breakdown.typeWeight * 100).roundToInt()}% · " +
                "severidad ${(breakdown.severityWeight * 100).roundToInt()}% · " +
                "proximidad ${(breakdown.proximityWeight * 100).roundToInt()}% · " +
                "recurrencia ${(breakdown.frequencyWeight * 100).roundToInt()}%",
            style = EcoType.caption,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BreakdownRow(label: String, value: Int, weight: Double) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row {
            Text(
                text = label,
                style = EcoType.bodySm,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$value / 100",
                style = EcoType.bodySm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { (value / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }
}

@Composable
private fun LocationSection(detail: ReportDetail) {
    Column(verticalArrangement = Arrangement.spacedBy(EcoSpacing.xs)) {
        Text(
            text = "Ubicación",
            style = EcoType.titleMd,
            color = MaterialTheme.colorScheme.onSurface,
        )
        val markerColor = MaterialTheme.colorScheme.primary.toArgb()
        EcoMapView(
            initialViewport = MapViewport(
                north = detail.location.latitude + 0.003,
                south = detail.location.latitude - 0.003,
                east = detail.location.longitude + 0.003,
                west = detail.location.longitude - 0.003,
                zoom = 16f,
            ),
            interactive = false,
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .semantics {
                    contentDescription = "Ubicación aproximada del reporte de ${detail.category.name}"
                },
            onMapReady = { map -> map.addMunicipalMarker(detail, markerColor) },
        )
        Text(
            text = "© OpenStreetMap contributors",
            style = EcoType.caption,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "%.6f, %.6f".format(
                Locale.ROOT,
                detail.location.latitude,
                detail.location.longitude,
            ),
            style = EcoType.bodySm,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TimelineSection(detail: ReportDetail) {
    Column(verticalArrangement = Arrangement.spacedBy(EcoSpacing.xs)) {
        Text(
            text = "Historial",
            style = EcoType.titleMd,
            color = MaterialTheme.colorScheme.onSurface,
        )
        detail.timeline.forEach { event ->
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(10.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
                Spacer(Modifier.width(EcoSpacing.sm))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = event.toStatus.label,
                        style = EcoType.labelLg,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = buildString {
                            append(formatDate(event.createdAtEpochMs))
                            event.changedBy?.let { append(" · $it") }
                        },
                        style = EcoType.caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    event.note?.takeIf { it.isNotBlank() }?.let { note ->
                        Text(
                            text = note,
                            style = EcoType.bodySm,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionBar(
    status: ReportStatus,
    inProgress: Boolean,
    onAction: (StatusAction) -> Unit,
) {
    val actions = MunicipalReportDetailViewModel.transitions(status)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(EcoSpacing.page),
            horizontalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
        ) {
            actions.forEach { action ->
                if (action.primary) {
                    EcoPrimaryButton(
                        text = action.label,
                        onClick = { onAction(action) },
                        loading = inProgress,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    EcoSecondaryButton(
                        text = action.label,
                        onClick = { onAction(action) },
                        enabled = !inProgress,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusDialog(
    action: StatusAction,
    detail: ReportDetail?,
    inProgress: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit,
) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = EcoShape.xl,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = action.label,
                style = EcoType.headlineMd,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm)) {
                Text(
                    text = when (action.target) {
                        ReportStatus.RESOLVED ->
                            "¿Confirmas que el punto fue atendido? El ciudadano recibirá una notificación."
                        ReportStatus.PENDING -> "El reporte volverá a la bandeja como pendiente."
                        ReportStatus.IN_ATTENTION -> "El reporte volverá a estar en atención."
                    },
                    style = EcoType.bodyMd,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                detail?.let {
                    Text(
                        text = "${it.category.name} · ${it.status.label} → ${action.target.label}",
                        style = EcoType.bodySm,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                EcoTextField(
                    value = note,
                    onValueChange = { if (it.length <= 280) note = it },
                    label = if (action.requiresNote) "Nota (obligatoria)" else "Nota (opcional)",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(note.takeIf { it.isNotBlank() }) },
                enabled = !inProgress && (!action.requiresNote || note.isNotBlank()),
            ) {
                Text(text = if (inProgress) "Guardando…" else action.label)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !inProgress) {
                Text("Cancelar")
            }
        },
    )
}

/** Static mini-map marker (mirrors the citizen detail card). */
private fun MapView.addMunicipalMarker(detail: ReportDetail, color: Int) {
    if (overlays.any { it is Marker }) return
    overlays.add(
        Marker(this).apply {
            position = GeoPoint(detail.location.latitude, detail.location.longitude)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = BitmapDrawable(
                resources,
                MapMarkerPainter.pin(
                    context = context,
                    color = color,
                    label = detail.category.name.take(1).uppercase(),
                ),
            )
            setInfoWindow(null)
            setOnMarkerClickListener { _, _ -> true }
        },
    )
    invalidate()
}

private fun formatDate(epochMs: Long): String {
    if (epochMs <= 0) return ""
    val formatter = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.forLanguageTag("es-CO"))
    return formatter.format(Date(epochMs))
}
