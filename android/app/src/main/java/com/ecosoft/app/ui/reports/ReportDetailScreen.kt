package com.ecosoft.app.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecosoft.app.core.designsystem.component.EcoCard
import com.ecosoft.app.core.designsystem.component.EcoErrorState
import com.ecosoft.app.core.designsystem.component.EcoLoading
import com.ecosoft.app.core.designsystem.component.EcoSecondaryButton
import com.ecosoft.app.core.designsystem.component.PriorityChip
import com.ecosoft.app.core.designsystem.component.StatusChip
import com.ecosoft.app.core.designsystem.component.StreamBadge
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoShape
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.ui.common.EcoAsyncImage
import com.ecosoft.app.domain.model.ReportDetail
import com.ecosoft.app.domain.model.ReportStatus
import com.ecosoft.app.core.designsystem.theme.reportStatusColors
import com.ecosoft.app.domain.model.WasteStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Detalle (D5-T5): photo, category + normative stream, chips, timeline, map,
 * AI labels, notes and the citizen-facing priority reason. Never shows who
 * reported it.
 */
@Composable
fun ReportDetailScreen(
    reportId: String,
    onBack: () -> Unit,
    onOpenMap: (latitude: Double, longitude: Double) -> Unit,
    viewModel: ReportDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var correctionOpen by rememberSaveable { mutableStateOf(false) }
    val current = state.detail
    if (correctionOpen && current?.canEditCategory == true) {
        com.ecosoft.app.ui.capture.WasteCategorySheet(
            categories = state.correctionChoices,
            selectedId = current.category.id,
            onDismiss = { correctionOpen = false },
            onSelect = {
                correctionOpen = false
                viewModel.correctCategory(it.id, current.category.id)
            },
            correcting = true,
            loading = state.loadingChoices,
            error = state.choicesError,
            onRetry = viewModel::loadCorrectionChoices,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        when {
            state.loading -> EcoLoading(modifier = Modifier.padding(EcoSpacing.page), rows = 4)
            state.error != null -> EcoErrorState(
                message = state.error.orEmpty(),
                onRetry = viewModel::retry,
                modifier = Modifier.align(Alignment.Center),
            )
            state.detail != null -> DetailContent(
                detail = state.detail!!,
                priorityReason = state.priorityReason,
                onOpenMap = onOpenMap,
                onCorrect = if (state.detail?.canEditCategory == true) {
                    { viewModel.loadCorrectionChoices(); correctionOpen = true }
                } else null,
                savingCategory = state.savingCategory,
                correctionMessage = state.correctionMessage,
            )
        }
        if (!state.notFound) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                modifier = Modifier
                    .padding(EcoSpacing.md)
                    .size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(EcoIcons.Back, contentDescription = "Volver")
                }
            }
        }
    }
}
@Composable
internal fun DetailContent(
    detail: ReportDetail,
    priorityReason: String,
    onOpenMap: (Double, Double) -> Unit,
    examplePhoto: Int? = null,
    exampleArea: String? = null,
    onCorrect: (() -> Unit)? = null,
    savingCategory: Boolean = false,
    correctionMessage: String? = null,
) {
    val dateFormat = rememberDateFormatter()
    var photoOpen by rememberSaveable { mutableStateOf(false) }
    val hasPhoto = examplePhoto != null || detail.imageUrl != null
    if (photoOpen && hasPhoto) {
        Dialog(onDismissRequest = { photoOpen = false }) {
            Surface(shape = EcoShape.lg) {
                Column {
                    DetailPhoto(
                        url = detail.imageUrl,
                        examplePhoto = examplePhoto,
                        contentDescription = "Fotografía ampliada del reporte",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(340.dp),
                    )
                    EcoSecondaryButton(
                        text = "Cerrar foto",
                        onClick = { photoOpen = false },
                        modifier = Modifier.fillMaxWidth().padding(EcoSpacing.md),
                    )
                }
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = EcoSpacing.xl),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(EcoShape.lg),
        ) {
            if (hasPhoto) {
                DetailPhoto(
                    url = detail.imageUrl,
                    examplePhoto = examplePhoto,
                    contentDescription = "Fotografía adjunta",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clickable(onClickLabel = "Ampliar foto") {
                        photoOpen = true
                    },
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(EcoIcons.Photo, contentDescription = null, modifier = Modifier.size(48.dp))
                }
            }
        }

        Column(
            modifier = Modifier.padding(EcoSpacing.page),
            verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
        ) {
            Text(
                text = detail.category.name,
                style = EcoType.headlineLg,
                color = MaterialTheme.colorScheme.onSurface,
            )
            StreamBadge(stream = streamEnumFor(detail.category.stream.code))
            Text(
                text = "Corriente: ${detail.category.stream.name} · ${detail.category.stream.color}",
                style = EcoType.bodySm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = dateFormat.format(Date(detail.capturedAtEpochMs)),
                style = EcoType.bodySm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(EcoSpacing.xs)) {
                PriorityChip(detail.priority)
                StatusChip(detail.status)
            }
            if (onCorrect != null) {
                EcoSecondaryButton(
                    text = if (savingCategory) "Guardando corrección…" else "Corregir tipo de residuo",
                    onClick = onCorrect,
                    enabled = !savingCategory,
                    fullWidth = true,
                )
            }
            correctionMessage?.let { Text(it, style = EcoType.bodyMd) }

            SectionTitle("Estado")
            Timeline(detail = detail, dateFormat = dateFormat)

            SectionTitle("Ubicación")
            LocationCard(detail = detail, onOpenMap = onOpenMap, exampleArea = exampleArea)

            if (!detail.notes.isNullOrBlank()) {
                SectionTitle("Notas")
                Text(
                    text = detail.notes,
                    style = EcoType.bodyMd,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            SectionTitle("Prioridad")
            Text("Severidad ${detail.severity.label} · Puntaje ${detail.priorityScore}/100", style = EcoType.bodyMd)
            Text(
                text = priorityReason,
                style = EcoType.bodyMd,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (detail.activeCount > 1) {
                Text(
                    text = "${detail.activeCount} reportes activos en este punto (radio ${detail.clusterRadiusM} m)",
                    style = EcoType.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            EcoSecondaryButton(
                text = "Ver en el mapa",
                onClick = { onOpenMap(detail.location.latitude, detail.location.longitude) },
                fullWidth = true,
            )
        }
    }
}

@Composable
private fun DetailPhoto(
    url: String?,
    examplePhoto: Int?,
    contentDescription: String,
    contentScale: ContentScale,
    modifier: Modifier,
) {
    if (examplePhoto != null) {
        Image(painterResource(examplePhoto), contentDescription, modifier, contentScale = contentScale)
    } else {
        EcoAsyncImage(url, contentDescription, modifier, contentScale)
    }
}

@Composable
private fun Timeline(detail: ReportDetail, dateFormat: SimpleDateFormat) {
    val statuses = detail.timeline.filter { it.categoryChange == null }
    val reached = statuses.map { it.toStatus }.toSet()
    val steps = listOf(
        ReportStatus.PENDING to "Reporte recibido",
        ReportStatus.IN_ATTENTION to "En atención",
        ReportStatus.RESOLVED to "Resuelto",
    )
    Column(verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm)) {
        steps.forEachIndexed { index, (status, label) ->
            val event = statuses.lastOrNull { it.toStatus == status }
            val isReached = status in reached
            Row(verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .background(
                                if (isReached) reportStatusColors(status).color
                                else MaterialTheme.colorScheme.outlineVariant,
                                CircleShape,
                            ),
                    )
                    if (index < steps.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(28.dp)
                                .background(
                                    if (isReached) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                ),
                        )
                    }
                }
                Spacer(Modifier.width(EcoSpacing.md))
                Column(modifier = Modifier.padding(bottom = EcoSpacing.sm)) {
                    Text(
                        text = label,
                        style = EcoType.labelLg,
                        color = if (isReached) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    if (event != null) {
                        Text(
                            text = dateFormat.format(Date(event.createdAtEpochMs)),
                            style = EcoType.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        event.note?.let { note ->
                            Text(
                                text = note,
                                style = EcoType.caption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        detail.timeline.forEach { event ->
            event.categoryChange?.let { change ->
                Text("Tipo corregido · ${change.previousName} → ${change.newName}", style = EcoType.bodySm)
                Text(dateFormat.format(Date(event.createdAtEpochMs)), style = EcoType.caption)
            }
        }
    }
}


@Composable
private fun LocationCard(detail: ReportDetail, onOpenMap: (Double, Double) -> Unit, exampleArea: String?) {
    EcoCard(modifier = Modifier.fillMaxWidth()) {
        com.ecosoft.app.ui.map.ReportPlacePreview(detail.location, detail.extentEnd, Modifier.fillMaxWidth().height(165.dp))
        com.ecosoft.app.ui.map.ReportAddressLines(detail.location, detail.extentEnd, fallback = exampleArea)
        com.ecosoft.app.core.designsystem.component.EcoTextAction(
            text = "Ver en el mapa",
            onClick = { onOpenMap(detail.location.latitude, detail.location.longitude) },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = EcoType.titleMd,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = EcoSpacing.sm),
    )
}

@Composable
private fun rememberDateFormatter(): SimpleDateFormat =
    androidx.compose.runtime.remember {
        SimpleDateFormat("d MMM yyyy, HH:mm", Locale.forLanguageTag("es"))
    }

private fun streamEnumFor(code: String): WasteStream = when (code) {
    "aprovechable" -> WasteStream.APROVECHABLE
    "no_aprovechable" -> WasteStream.NO_APROVECHABLE
    "organico" -> WasteStream.ORGANICO
    "peligroso" -> WasteStream.PELIGROSO
    else -> WasteStream.ESPECIAL
}
