package com.ecosoft.app.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoTheme
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportStatus
import com.ecosoft.app.domain.model.Severity
import com.ecosoft.app.domain.model.WasteStream

@Composable
private fun PreviewFrame(
    dark: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    EcoTheme(darkTheme = dark) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(EcoSpacing.page),
                verticalArrangement = Arrangement.spacedBy(EcoSpacing.md),
                content = content,
            )
        }
    }
}

@Preview(name = "Buttons dark", showBackground = true, widthDp = 390)
@Composable
private fun ButtonsDarkPreview() {
    PreviewFrame(dark = true) {
        EcoPrimaryButton(text = "Enviar reporte", onClick = {}, fullWidth = true)
        EcoPrimaryButton(text = "Enviando", onClick = {}, loading = true, fullWidth = true)
        EcoPrimaryButton(text = "No disponible", onClick = {}, enabled = false, fullWidth = true)
        EcoSecondaryButton(text = "Cambiar selección", onClick = {}, fullWidth = true)
        EcoSecondaryButton(text = "Cargando", onClick = {}, loading = true, fullWidth = true)
    }
}

@Preview(name = "Buttons light", showBackground = true, widthDp = 390)
@Composable
private fun ButtonsLightPreview() {
    PreviewFrame(dark = false) {
        EcoPrimaryButton(text = "Ingresar", onClick = {}, fullWidth = true)
        EcoPrimaryButton(text = "Enviando", onClick = {}, loading = true, fullWidth = true)
        EcoPrimaryButton(text = "No disponible", onClick = {}, enabled = false, fullWidth = true)
        EcoSecondaryButton(text = "Ver mis reportes", onClick = {}, fullWidth = true)
    }
}

@Preview(name = "Fields dark", showBackground = true, widthDp = 390)
@Composable
private fun FieldsDarkPreview() {
    PreviewFrame(dark = true) {
        EcoTextField(value = "", onValueChange = {}, label = "Correo electrónico")
        EcoTextField(
            value = "correo",
            onValueChange = {},
            label = "Correo electrónico",
            isError = true,
            errorMessage = "Ingresa un correo válido",
        )
        EcoTextField(value = "Deshabilitado", onValueChange = {}, label = "Campo", enabled = false)
    }
}

@Preview(name = "Fields light", showBackground = true, widthDp = 390)
@Composable
private fun FieldsLightPreview() {
    PreviewFrame(dark = false) {
        EcoTextField(value = "", onValueChange = {}, label = "Correo electrónico")
        EcoTextField(
            value = "correo",
            onValueChange = {},
            label = "Correo electrónico",
            isError = true,
            errorMessage = "Ingresa un correo válido",
        )
    }
}

@Preview(name = "Chips dark", showBackground = true, widthDp = 390)
@Composable
private fun ChipsDarkPreview() {
    PreviewFrame(dark = true) {
        Priority.entries.forEach { PriorityChip(priority = it) }
        ReportStatus.entries.forEach { StatusChip(status = it) }
        WasteStream.entries.forEach { StreamBadge(stream = it) }
        WasteStream.entries.forEach { StreamBadge(stream = it, compact = true) }
        FilterPill(label = "Prioridad alta", selected = true, onClick = {})
        FilterPill(label = "Resueltos", selected = false, onClick = {})
    }
}

@Preview(name = "Chips light", showBackground = true, widthDp = 390)
@Composable
private fun ChipsLightPreview() {
    PreviewFrame(dark = false) {
        Priority.entries.forEach { PriorityChip(priority = it) }
        ReportStatus.entries.forEach { StatusChip(status = it) }
        WasteStream.entries.forEach { StreamBadge(stream = it) }
    }
}

@Preview(name = "Selectors dark", showBackground = true, widthDp = 390)
@Composable
private fun SelectorsDarkPreview() {
    PreviewFrame(dark = true) {
        StepIndicator(currentStep = 1, totalSteps = 2)
        SeveritySelector(selected = Severity.MEDIUM, onSelect = {})
        StepIndicator(currentStep = 2, totalSteps = 2)
    }
}

@Preview(name = "Selectors light", showBackground = true, widthDp = 390)
@Composable
private fun SelectorsLightPreview() {
    PreviewFrame(dark = false) {
        StepIndicator(currentStep = 1, totalSteps = 3)
        SeveritySelector(selected = Severity.HIGH, onSelect = {})
    }
}

@Preview(name = "Cards and states dark", showBackground = true, widthDp = 390)
@Composable
private fun CardsDarkPreview() {
    PreviewFrame(dark = true) {
        EcoCard {
            PriorityChip(priority = Priority.HIGH)
            androidx.compose.material3.Text(
                text = "Acumulación frente al colegio",
                style = com.ecosoft.app.core.designsystem.theme.EcoType.titleMd,
            )
            androidx.compose.material3.Text(
                text = "Hace 12 minutos · 4.609710, -74.081750",
                style = com.ecosoft.app.core.designsystem.theme.EcoType.caption,
            )
        }
        EcoLoading(rows = 2)
    }
}

@Preview(name = "Cards and states light", showBackground = true, widthDp = 390)
@Composable
private fun CardsLightPreview() {
    PreviewFrame(dark = false) {
        EcoCard(onClick = {}) {
            StatusChip(status = ReportStatus.RESOLVED)
            androidx.compose.material3.Text(
                text = "Reporte resuelto",
                style = com.ecosoft.app.core.designsystem.theme.EcoType.titleMd,
            )
        }
        EcoEmptyState(
            icon = EcoIcons.Map,
            title = "Aún no hay reportes",
            body = "Cuando registres un reporte aparecerá aquí.",
            ctaLabel = "Crear reporte",
            onCta = {},
        )
    }
}

@Preview(name = "Navigation dark", showBackground = true, widthDp = 390)
@Composable
private fun NavigationDarkPreview() {
    PreviewFrame(dark = true) {
        EcoTopBar(
            title = "Inicio",
            navigationIcon = EcoIcons.Back,
            onNavigationClick = {},
            actions = {
                androidx.compose.material3.IconButton(onClick = {}) {
                    androidx.compose.material3.Icon(EcoIcons.Filter, contentDescription = "Filtros")
                }
            },
        )
        EcoFab(onClick = {}, contentDescription = "Crear reporte", icon = EcoIcons.Add)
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
}

@Preview(name = "Navigation light", showBackground = true, widthDp = 390)
@Composable
private fun NavigationLightPreview() {
    PreviewFrame(dark = false) {
        EcoTopBar(title = "Perfil")
        EcoBottomBar(
            destinations = listOf(
                EcoBottomDestination("map", "Mapa", EcoIcons.Map),
                EcoBottomDestination("home", "Inicio", EcoIcons.Home),
                EcoBottomDestination("profile", "Perfil", EcoIcons.Person),
            ),
            selectedRoute = "profile",
            onSelect = {},
        )
    }
}

@Preview(name = "Overlays dark", showBackground = true, widthDp = 390)
@Composable
private fun OverlaysDarkPreview() {
    PreviewFrame(dark = true) {
        MapLegend()
        OfflineBanner(onView = {})
        EcoSnackbar(message = "Reporte guardado para sincronizar", actionLabel = "Ver", onAction = {})
        EcoErrorState(message = "No pudimos cargar tus reportes.", onRetry = {})
        PhotoPreview(modifier = Modifier.fillMaxSize(), painter = null)
    }
}

@Preview(name = "Overlays light", showBackground = true, widthDp = 390)
@Composable
private fun OverlaysLightPreview() {
    PreviewFrame(dark = false) {
        MapLegend()
        OfflineBanner(onView = {})
        EcoSnackbar(message = "Reporte enviado", actionLabel = "Ver", onAction = {})
    }
}
