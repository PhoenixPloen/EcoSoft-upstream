package com.ecosoft.app.ui.zones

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecosoft.app.BuildConfig
import com.ecosoft.app.core.designsystem.component.EcoCard
import com.ecosoft.app.core.designsystem.component.EcoDialog
import com.ecosoft.app.core.designsystem.component.EcoFab
import com.ecosoft.app.core.designsystem.component.EcoPrimaryButton
import com.ecosoft.app.core.designsystem.component.EcoSecondaryButton
import com.ecosoft.app.core.designsystem.component.EcoSnackbar
import com.ecosoft.app.core.designsystem.component.EcoTextAction
import com.ecosoft.app.core.designsystem.component.EcoTextField
import com.ecosoft.app.core.designsystem.component.EcoTopBar
import com.ecosoft.app.core.designsystem.component.FilterPill
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoShape
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.domain.map.MapViewport
import com.ecosoft.app.domain.model.SensitiveZone
import com.ecosoft.app.ui.map.EcoMapView
import kotlin.math.roundToInt
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView

/** Sensitive zones over the map (D7-T5). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZonesScreen(
    onBack: () -> Unit,
    viewModel: ZonesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var selectMode by remember { mutableStateOf(false) }
    var listOpen by remember { mutableStateOf(false) }

    val overlay = remember {
        ZonesOverlay(density = 2.6f).apply {
            onMapTap = { latitude, longitude ->
                if (selectMode) {
                    selectMode = false
                    viewModel.startCreate(latitude, longitude)
                }
            }
            onZoneTap = { zone -> viewModel.startEdit(zone) }
        }
    }
    val schoolColor = MaterialTheme.colorScheme.secondary.toArgb()
    val waterColor = MaterialTheme.colorScheme.tertiary.toArgb()
    val healthColor = MaterialTheme.colorScheme.primary.toArgb()
    val otherColor = MaterialTheme.colorScheme.outline.toArgb()

    LaunchedEffect(mapView) {
        val map = mapView ?: return@LaunchedEffect
        if (!map.overlays.contains(overlay)) map.overlays.add(overlay)
        map.invalidate()
    }
    LaunchedEffect(state.zones, schoolColor, waterColor, healthColor, otherColor) {
        overlay.zones = state.zones
        overlay.colorForType = { type ->
            when (type) {
                SensitiveZone.TYPE_SCHOOL -> schoolColor
                SensitiveZone.TYPE_WATER -> waterColor
                SensitiveZone.TYPE_HEALTH -> healthColor
                else -> otherColor
            }
        }
        mapView?.invalidate()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        EcoTopBar(
            title = "Zonas sensibles",
            navigationIcon = EcoIcons.Back,
            onNavigationClick = onBack,
            actions = { EcoTextAction(text = "Lista", onClick = { listOpen = true }) },
        )
        Box(modifier = Modifier.weight(1f)) {
            EcoMapView(
                initialViewport = MapViewport(
                    north = BuildConfig.DEFAULT_MAP_LAT + 0.006,
                    south = BuildConfig.DEFAULT_MAP_LAT - 0.006,
                    east = BuildConfig.DEFAULT_MAP_LNG + 0.006,
                    west = BuildConfig.DEFAULT_MAP_LNG - 0.006,
                    zoom = 15.5f,
                ),
                modifier = Modifier.fillMaxSize(),
                onMapReady = { mapView = it },
            )

            if (selectMode) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = EcoShape.md,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(EcoSpacing.page),
                ) {
                    Text(
                        text = "Toca el mapa para ubicar el centro de la zona",
                        style = EcoType.bodySm,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(EcoSpacing.sm),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(EcoSpacing.page),
            ) {
                ZoneLegend(schoolColor, waterColor, healthColor, otherColor)
            }

            EcoFab(
                onClick = { selectMode = true },
                contentDescription = "Agregar zona",
                icon = EcoIcons.Add,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(EcoSpacing.page),
            )

            state.message?.let { message ->
                EcoSnackbar(
                    message = message,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(EcoSpacing.page),
                )
                LaunchedEffect(message) {
                    kotlinx.coroutines.delay(4_500)
                    viewModel.consumeMessage()
                }
            }
        }
    }

    state.form?.let { form ->
        ZoneFormSheet(
            form = form,
            saving = state.saving,
            onChange = viewModel::updateForm,
            onDismiss = viewModel::dismissForm,
            onSave = viewModel::save,
            onDeactivate = form.id?.let { id ->
                state.zones.firstOrNull { it.id == id }?.let { zone -> { viewModel.askDeactivate(zone) } }
            },
        )
    }

    state.confirmDeactivate?.let { zone ->
        EcoDialog(
            title = "¿Desactivar zona?",
            text = "“${zone.name}” dejará de influir en las prioridades. Los reportes afectados se recalcularán.",
            confirmLabel = "Desactivar",
            onConfirm = viewModel::deactivate,
            onDismissRequest = viewModel::dismissDeactivate,
            dismissLabel = "Cancelar",
            destructive = true,
        )
    }

    if (listOpen) {
        ModalBottomSheet(onDismissRequest = { listOpen = false }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = EcoSpacing.page),
                verticalArrangement = Arrangement.spacedBy(EcoSpacing.xs),
            ) {
                item {
                    Text(
                        text = "Zonas sensibles",
                        style = EcoType.headlineMd,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = EcoSpacing.sm),
                    )
                }
                items(state.zones, key = { it.id }) { zone ->
                    EcoCard(
                        onClick = {
                            listOpen = false
                            mapView?.controller?.animateTo(GeoPoint(zone.latitude, zone.longitude))
                            mapView?.controller?.setZoom(16.0)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(
                                        when (zone.type) {
                                            SensitiveZone.TYPE_SCHOOL -> MaterialTheme.colorScheme.secondary
                                            SensitiveZone.TYPE_WATER -> MaterialTheme.colorScheme.tertiary
                                            SensitiveZone.TYPE_HEALTH -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.outline
                                        },
                                        CircleShape,
                                    ),
                            )
                            Spacer(Modifier.width(EcoSpacing.sm))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = zone.name,
                                    style = EcoType.titleMd,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${SensitiveZone.typeLabel(zone.type)} · ${zone.radiusM} m",
                                    style = EcoType.bodySm,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = if (zone.isActive) "Activa" else "Inactiva",
                                style = EcoType.caption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (state.zones.isEmpty()) {
                    item {
                        Text(
                            text = "Todavía no hay zonas. Agrega la primera con el botón +.",
                            style = EcoType.bodyMd,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(EcoSpacing.md),
                        )
                    }
                }
                item { Spacer(Modifier.height(EcoSpacing.xl)) }
            }
        }
    }
}

@Composable
private fun ZoneLegend(school: Int, water: Int, health: Int, other: Int) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        shape = EcoShape.md,
        modifier = Modifier.padding(bottom = EcoSpacing.sm),
    ) {
        Column(
            modifier = Modifier.padding(EcoSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            LegendRow(school, "Institución educativa")
            LegendRow(water, "Cuerpo de agua")
            LegendRow(health, "Centro de salud")
            LegendRow(other, "Otro receptor")
            Text(
                text = "© OpenStreetMap contributors",
                style = EcoType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LegendRow(color: Int, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(androidx.compose.ui.graphics.Color(color), CircleShape),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = EcoType.caption,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZoneFormSheet(
    form: ZoneForm,
    saving: Boolean,
    onChange: ((ZoneForm) -> ZoneForm) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDeactivate: (() -> Unit)?,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = EcoSpacing.page)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
        ) {
            Text(
                text = if (form.isNew) "Nueva zona" else "Editar zona",
                style = EcoType.headlineMd,
                color = MaterialTheme.colorScheme.onSurface,
            )
            EcoTextField(
                value = form.name,
                onValueChange = { name -> onChange { it.copy(name = name.take(80)) } },
                label = "Nombre",
                modifier = Modifier.fillMaxWidth(),
                isError = form.name.isNotEmpty() && form.name.trim().length < 3,
            )
            Text(
                text = "Tipo",
                style = EcoType.labelLg,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(EcoSpacing.xs)) {
                listOf(
                    SensitiveZone.TYPE_SCHOOL to "Colegio",
                    SensitiveZone.TYPE_WATER to "Agua",
                    SensitiveZone.TYPE_HEALTH to "Salud",
                    SensitiveZone.TYPE_OTHER to "Otro",
                ).forEach { (type, label) ->
                    FilterPill(
                        label = label,
                        selected = form.type == type,
                        onClick = { onChange { it.copy(type = type) } },
                    )
                }
            }
            Text(
                text = "Radio: ${form.radiusM} m",
                style = EcoType.labelLg,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Slider(
                value = form.radiusM.toFloat(),
                onValueChange = { value -> onChange { it.copy(radiusM = value.roundToInt()) } },
                valueRange = 20f..500f,
                steps = 47,
            )
            Text(
                text = "Peso ${SensitiveZone.weightFor(form.type)} (automático)",
                style = EcoType.bodySm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Centro: %.5f, %.5f".format(form.latitude, form.longitude),
                style = EcoType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            EcoPrimaryButton(
                text = if (saving) "Guardando…" else "Guardar zona",
                onClick = onSave,
                enabled = form.isValid && !saving,
                loading = saving,
                fullWidth = true,
            )
            if (onDeactivate != null) {
                EcoSecondaryButton(
                    text = "Desactivar zona",
                    onClick = onDeactivate,
                    enabled = !saving,
                    fullWidth = true,
                )
            }
            Spacer(Modifier.height(EcoSpacing.lg))
        }
    }
}
