package com.ecosoft.app.ui.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.ecosoft.app.core.designsystem.component.EcoBottomBar
import com.ecosoft.app.core.designsystem.component.EcoBottomDestination
import com.ecosoft.app.core.designsystem.component.EcoCard
import com.ecosoft.app.core.designsystem.component.EcoDialog
import com.ecosoft.app.core.designsystem.component.EcoEmptyState
import com.ecosoft.app.core.designsystem.component.EcoErrorState
import com.ecosoft.app.core.designsystem.component.EcoFab
import com.ecosoft.app.core.designsystem.component.EcoLoading
import com.ecosoft.app.core.designsystem.component.EcoPrimaryButton
import com.ecosoft.app.core.designsystem.component.EcoSecondaryButton
import com.ecosoft.app.core.designsystem.component.EcoSnackbar
import com.ecosoft.app.core.designsystem.component.EcoTextField
import com.ecosoft.app.core.designsystem.component.EcoTopBar
import com.ecosoft.app.core.designsystem.component.FilterPill
import com.ecosoft.app.core.designsystem.component.MapLegend
import com.ecosoft.app.core.designsystem.component.OfflineBanner
import com.ecosoft.app.core.designsystem.component.PhotoPreview
import com.ecosoft.app.core.designsystem.component.PriorityChip
import com.ecosoft.app.core.designsystem.component.SeveritySelector
import com.ecosoft.app.core.designsystem.component.StatusChip
import com.ecosoft.app.core.designsystem.component.StepIndicator
import com.ecosoft.app.core.designsystem.component.StreamBadge
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoShape
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoTheme
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.core.designsystem.theme.streamFor
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportStatus
import com.ecosoft.app.domain.model.Severity
import com.ecosoft.app.domain.model.WasteStream

/**
 * Debug-only visual contract for D4/D5/D7. Theme, font scale and reduced
 * motion can all be exercised here without changing device settings.
 */
@Composable
fun GalleryScreen(onBack: () -> Unit) {
    var darkTheme by remember { mutableStateOf(true) }
    var fontScale by remember { mutableFloatStateOf(1f) }
    var reducedMotion by remember { mutableStateOf(false) }
    var dialogVisible by remember { mutableStateOf(false) }

    val baseDensity = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density = baseDensity.density, fontScale = fontScale),
    ) {
        EcoTheme(darkTheme = darkTheme, reducedMotion = reducedMotion) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                EcoTopBar(
                    title = "Galería de componentes",
                    navigationIcon = EcoIcons.Back,
                    onNavigationClick = onBack,
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = EcoSpacing.page),
                    verticalArrangement = Arrangement.spacedBy(EcoSpacing.lg),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = EcoSpacing.md),
                ) {
                    item {
                        SectionHeader("Controles de revisión")
                        Row(horizontalArrangement = Arrangement.spacedBy(EcoSpacing.sm)) {
                            FilterPill("Oscuro", darkTheme, { darkTheme = true })
                            FilterPill("Claro", !darkTheme, { darkTheme = false })
                        }
                        Spacer(Modifier.height(EcoSpacing.sm))
                        Row(horizontalArrangement = Arrangement.spacedBy(EcoSpacing.sm)) {
                            FilterPill("100%", fontScale == 1f, { fontScale = 1f })
                            FilterPill("150%", fontScale == 1.5f, { fontScale = 1.5f })
                            FilterPill("200%", fontScale == 2f, { fontScale = 2f })
                        }
                        Spacer(Modifier.height(EcoSpacing.sm))
                        FilterPill(
                            label = "Movimiento reducido",
                            selected = reducedMotion,
                            onClick = { reducedMotion = !reducedMotion },
                        )
                    }

                    item {
                        SectionHeader("Color")
                        Text("Superficies", style = EcoType.labelMd)
                        SwatchRow(
                            listOf(
                                "surface" to MaterialTheme.colorScheme.surface,
                                "low" to MaterialTheme.colorScheme.surfaceContainerLow,
                                "container" to MaterialTheme.colorScheme.surfaceContainer,
                                "high" to MaterialTheme.colorScheme.surfaceContainerHigh,
                                "highest" to MaterialTheme.colorScheme.surfaceContainerHighest,
                            ),
                        )
                        Text("Marca y semántica", style = EcoType.labelMd)
                        SwatchRow(
                            listOf(
                                "primary" to MaterialTheme.colorScheme.primary,
                                "secondary" to MaterialTheme.colorScheme.secondary,
                                "tertiary" to MaterialTheme.colorScheme.tertiary,
                                "error" to MaterialTheme.colorScheme.error,
                                "success" to EcoTheme.colors.success,
                            ),
                        )
                        Text("Corrientes normativas", style = EcoType.labelMd)
                        WasteStream.entries.forEach { stream ->
                            val streamColors = EcoTheme.colors.streamFor(stream.colorToken)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .size(24.dp)
                                        .background(streamColors.color, EcoShape.sm)
                                        .border(1.dp, streamColors.container, EcoShape.sm),
                                )
                                Spacer(Modifier.width(EcoSpacing.sm))
                                Text(stream.label, style = EcoType.labelMd)
                                Spacer(Modifier.weight(1f))
                                Box(
                                    Modifier
                                        .height(24.dp)
                                        .width(96.dp)
                                        .background(streamColors.container, EcoShape.sm),
                                )
                            }
                        }
                    }

                    item {
                        SectionHeader("Tipografía")
                        TypographySample("display-lg", EcoType.displayLg)
                        TypographySample("display-lg-mobile", EcoType.displayLgMobile)
                        TypographySample("headline-lg", EcoType.headlineLg)
                        TypographySample("headline-md", EcoType.headlineMd)
                        TypographySample("title-md", EcoType.titleMd)
                        TypographySample("body-lg", EcoType.bodyLg)
                        TypographySample("body-md", EcoType.bodyMd)
                        TypographySample("body-sm", EcoType.bodySm)
                        TypographySample("label-lg", EcoType.labelLg)
                        TypographySample("label-md", EcoType.labelMd)
                        TypographySample("label-sm", EcoType.labelSm)
                        TypographySample("caption", EcoType.caption)
                    }

                    item {
                        SectionHeader("Formas")
                        Row(horizontalArrangement = Arrangement.spacedBy(EcoSpacing.sm)) {
                            ShapeSample("4", EcoShape.sm)
                            ShapeSample("8", EcoShape.default)
                            ShapeSample("12", EcoShape.md)
                            ShapeSample("16", EcoShape.lg)
                            ShapeSample("24", EcoShape.xl)
                            ShapeSample("full", EcoShape.full)
                        }
                    }

                    item {
                        SectionHeader("Botones")
                        EcoPrimaryButton("Enviar reporte", onClick = {}, fullWidth = true)
                        Spacer(Modifier.height(EcoSpacing.sm))
                        EcoPrimaryButton("Enviando", onClick = {}, loading = true, fullWidth = true)
                        Spacer(Modifier.height(EcoSpacing.sm))
                        EcoPrimaryButton("No disponible", onClick = {}, enabled = false, fullWidth = true)
                        Spacer(Modifier.height(EcoSpacing.sm))
                        EcoSecondaryButton("Cambiar selección", onClick = {}, fullWidth = true)
                        Spacer(Modifier.height(EcoSpacing.sm))
                        EcoSecondaryButton("Cargando", onClick = {}, loading = true, fullWidth = true)
                    }

                    item {
                        SectionHeader("Campos")
                        EcoTextField(value = "", onValueChange = {}, label = "Correo electrónico")
                        Spacer(Modifier.height(EcoSpacing.sm))
                        EcoTextField(
                            value = "correo",
                            onValueChange = {},
                            label = "Correo electrónico",
                            isError = true,
                            errorMessage = "Ingresa un correo válido",
                        )
                        Spacer(Modifier.height(EcoSpacing.sm))
                        EcoTextField(
                            value = "Deshabilitado",
                            onValueChange = {},
                            label = "Campo deshabilitado",
                            enabled = false,
                        )
                    }

                    item {
                        SectionHeader("Chips y estados")
                        Column(verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm)) {
                            Priority.entries.forEach { PriorityChip(it) }
                            ReportStatus.entries.forEach { StatusChip(it) }
                            WasteStream.entries.forEach { StreamBadge(it) }
                            WasteStream.entries.forEach { StreamBadge(it, compact = true) }
                            Row(horizontalArrangement = Arrangement.spacedBy(EcoSpacing.sm)) {
                                FilterPill("Prioridad alta", true, {})
                                FilterPill("Resueltos", false, {})
                            }
                        }
                    }

                    item {
                        SectionHeader("Selectores y progreso")
                        StepIndicator(currentStep = 1, totalSteps = 2)
                        Spacer(Modifier.height(EcoSpacing.sm))
                        SeveritySelector(selected = Severity.MEDIUM, onSelect = {})
                        Spacer(Modifier.height(EcoSpacing.sm))
                        StepIndicator(currentStep = 2, totalSteps = 2)
                    }

                    item {
                        SectionHeader("Cards y medios")
                        EcoCard(onClick = {}) {
                            PriorityChip(Priority.HIGH)
                            Spacer(Modifier.height(EcoSpacing.xs))
                            Text("Acumulación frente al colegio", style = EcoType.titleMd)
                            Text(
                                "Hace 12 minutos · 4.609710, -74.081750",
                                style = EcoType.caption,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(EcoSpacing.sm))
                        EcoCard {
                            StreamBadge(WasteStream.APROVECHABLE)
                            Spacer(Modifier.height(EcoSpacing.xs))
                            Text("Residuos aprovechables", style = EcoType.titleMd)
                            Text("Bolsas y cartón acumulados", style = EcoType.bodyMd)
                        }
                        Spacer(Modifier.height(EcoSpacing.sm))
                        PhotoPreview()
                    }

                    item {
                        SectionHeader("Estados")
                        EcoLoading(rows = 2)
                        Spacer(Modifier.height(EcoSpacing.md))
                        EcoEmptyState(
                            icon = EcoIcons.Map,
                            title = "Aún no hay reportes",
                            body = "Cuando registres un reporte aparecerá aquí.",
                            ctaLabel = "Crear reporte",
                            onCta = {},
                        )
                        Spacer(Modifier.height(EcoSpacing.md))
                        EcoErrorState(
                            message = "No pudimos cargar tus reportes. Revisa tu conexión.",
                            onRetry = {},
                        )
                    }

                    item {
                        SectionHeader("Navegación")
                        EcoTopBar(
                            title = "Inicio",
                            navigationIcon = EcoIcons.Back,
                            onNavigationClick = {},
                            actions = {
                                androidx.compose.material3.IconButton(onClick = {}) {
                                    androidx.compose.material3.Icon(
                                        EcoIcons.Filter,
                                        contentDescription = "Filtros",
                                    )
                                }
                            },
                        )
                        Spacer(Modifier.height(EcoSpacing.md))
                        EcoFab(onClick = {}, contentDescription = "Crear reporte", icon = EcoIcons.Add)
                        Spacer(Modifier.height(EcoSpacing.md))
                        EcoBottomBar(
                            destinations = listOf(
                                EcoBottomDestination("map", "Mapa", EcoIcons.Map),
                                EcoBottomDestination("home", "Inicio", EcoIcons.Home),
                                EcoBottomDestination("profile", "Perfil", EcoIcons.Person),
                            ),
                            selectedRoute = "home",
                            onSelect = {},
                        )
                    }

                    item {
                        SectionHeader("Overlays")
                        MapLegend()
                        Spacer(Modifier.height(EcoSpacing.sm))
                        OfflineBanner(onView = {})
                        Spacer(Modifier.height(EcoSpacing.sm))
                        EcoSnackbar(
                            message = "Reporte guardado para sincronizar",
                            actionLabel = "Ver",
                            onAction = {},
                        )
                        Spacer(Modifier.height(EcoSpacing.sm))
                        EcoSecondaryButton(
                            text = "Mostrar diálogo",
                            onClick = { dialogVisible = true },
                            fullWidth = true,
                        )
                    }

                    item { Spacer(Modifier.height(EcoSpacing.xl)) }
                }
            }

            if (dialogVisible) {
                EcoDialog(
                    title = "¿Enviar reporte?",
                    text = "Se enviará la foto y la ubicación a la entidad municipal.",
                    confirmLabel = "Enviar",
                    onConfirm = { dialogVisible = false },
                    onDismissRequest = { dialogVisible = false },
                    dismissLabel = "Cancelar",
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = EcoType.headlineMd,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(bottom = EcoSpacing.sm),
    )
}

@Composable
private fun SwatchRow(colors: List<Pair<String, Color>>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        colors.forEach { (name, color) ->
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .background(color, EcoShape.sm)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, EcoShape.sm),
                )
                Text(
                    text = name,
                    style = EcoType.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TypographySample(token: String, style: androidx.compose.ui.text.TextStyle) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(token, style = EcoType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = "Reporte de residuos",
            style = style,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun ShapeSample(label: String, shape: androidx.compose.ui.graphics.Shape) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(48.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape),
        )
        Text(label, style = EcoType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
