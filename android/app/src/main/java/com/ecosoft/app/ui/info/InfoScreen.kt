package com.ecosoft.app.ui.info

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.ecosoft.app.core.designsystem.component.EcoCard
import com.ecosoft.app.core.designsystem.component.EcoTextAction
import com.ecosoft.app.core.designsystem.component.EcoTopBar
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoTheme
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.core.designsystem.theme.streamFor
import com.ecosoft.app.domain.model.SensitiveZone
import com.ecosoft.app.domain.model.WasteStream

/** How EcoSoft works: one place for priority, waste, zones, lifecycle and privacy. */
@Composable
fun InfoScreen(
    onBack: () -> Unit,
    onOpenCategories: () -> Unit,
    initialSection: String? = null,
) {
    var expanded by rememberSaveable { mutableStateOf<String?>(initialSection ?: SECTION_PRIORITY) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        EcoTopBar(
            title = "Cómo funciona EcoSoft",
            navigationIcon = EcoIcons.Back,
            onNavigationClick = onBack,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = EcoSpacing.page),
            verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
        ) {
            Text(
                text = "Todo lo importante, en un solo lugar. Las pantallas donde ya " +
                    "usabas esta información siguen funcionando igual.",
                style = EcoType.bodyMd,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = EcoSpacing.sm),
            )

            InfoSection(
                icon = EcoIcons.Warning,
                title = "Cómo se calcula la prioridad",
                expanded = expanded == SECTION_PRIORITY,
                onToggle = { expanded = toggle(expanded, SECTION_PRIORITY) },
            ) {
                PriorityContent()
            }

            InfoSection(
                icon = EcoIcons.Filter,
                title = "Residuos y colores",
                expanded = expanded == SECTION_WASTE,
                onToggle = { expanded = toggle(expanded, SECTION_WASTE) },
            ) {
                WasteContent(onOpenCategories = onOpenCategories)
            }

            InfoSection(
                icon = EcoIcons.Location,
                title = "Zonas sensibles",
                expanded = expanded == SECTION_ZONES,
                onToggle = { expanded = toggle(expanded, SECTION_ZONES) },
            ) {
                ZonesContent()
            }

            InfoSection(
                icon = EcoIcons.Schedule,
                title = "Ciclo del reporte",
                expanded = expanded == SECTION_LIFECYCLE,
                onToggle = { expanded = toggle(expanded, SECTION_LIFECYCLE) },
            ) {
                LifecycleContent()
            }

            InfoSection(
                icon = EcoIcons.Info,
                title = "Privacidad y datos",
                expanded = expanded == SECTION_PRIVACY,
                onToggle = { expanded = toggle(expanded, SECTION_PRIVACY) },
            ) {
                PrivacyContent()
            }

            Spacer(Modifier.height(EcoSpacing.lg))
        }
    }
}

private const val SECTION_PRIORITY = "priority"
private const val SECTION_WASTE = "waste"
private const val SECTION_ZONES = "zones"
private const val SECTION_LIFECYCLE = "lifecycle"
private const val SECTION_PRIVACY = "privacy"

private fun toggle(current: String?, section: String): String? =
    if (current == section) null else section

@Composable
private fun InfoSection(
    icon: ImageVector,
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    EcoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(EcoSpacing.sm))
            Text(
                text = title,
                style = EcoType.titleMd,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = EcoIcons.ChevronRight,
                contentDescription = if (expanded) "Contraer $title" else "Expandir $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(if (expanded) 90f else 0f),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = EcoSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun PriorityContent() {
    Paragraph(
        "Cada reporte recibe un puntaje de 0 a 100. El servidor combina cuatro " +
            "factores con estos pesos de referencia:",
    )
    Bullet("Severidad", "35 % · qué tan grave es el punto (baja, media o alta).")
    Bullet("Tipo de residuo", "25 % · el peso normativo de la categoría.")
    Bullet("Proximidad", "25 % · cercanía a una zona sensible.")
    Bullet("Recurrencia", "15 % · reportes activos en un radio de 75 m durante 30 días.")
    Paragraph(
        "El resultado se clasifica en alta (70 o más), media (40–69) o baja " +
            "(menos de 40). Los residuos peligrosos que quedarían en baja suben " +
            "al menos a media.",
    )
    Paragraph(
        "Los pesos pueden ajustarse por configuración del servidor. El desglose " +
            "exacto de un reporte, con su versión de configuración, sigue " +
            "disponible en el detalle municipal.",
        small = true,
    )
}

@Composable
private fun WasteContent(onOpenCategories: () -> Unit) {
    Paragraph(
        "La NTP 900.058:2019 agrupa los residuos en cinco corrientes. Separa " +
            "según el color del contenedor:",
    )
    WasteStream.entries.forEach { stream ->
        val colors = EcoTheme.colors.streamFor(stream.colorToken)
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .padding(top = 5.dp)
                    .size(12.dp)
                    .background(colors.color, CircleShape),
            )
            Spacer(Modifier.width(EcoSpacing.sm))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stream.label,
                    style = EcoType.labelLg,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stream.examples.take(3).joinToString(" · ") +
                        if (stream.examples.size > 3) "…" else "",
                    style = EcoType.bodySm,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    EcoTextAction(
        text = "Ver catálogo completo",
        onClick = onOpenCategories,
    )
}

@Composable
private fun ZonesContent() {
    Paragraph(
        "Las zonas sensibles son lugares que deben protegerse: colegios, cuerpos " +
            "de agua, centros de salud y otros receptores. La municipalidad las " +
            "crea y ajusta sobre el mapa.",
    )
    Paragraph(
        "Cada zona tiene un radio y un peso automático según su tipo:",
    )
    Bullet("Cuerpo de agua", "1.0 · la influencia más alta.")
    Bullet("Colegio y centro de salud", "0.9.")
    Bullet("Otro receptor", "0.5.")
    Paragraph(
        "Si el reporte cae dentro del radio de la zona o hasta 500 m de su " +
            "borde, su puntaje de proximidad sube; cuanto más cerca, mayor el " +
            "aporte.",
        small = true,
    )
    Text(
        text = "Tipos: " + listOf(
            SensitiveZone.TYPE_SCHOOL,
            SensitiveZone.TYPE_WATER,
            SensitiveZone.TYPE_HEALTH,
            SensitiveZone.TYPE_OTHER,
        ).joinToString(" · ") { SensitiveZone.typeLabel(it) },
        style = EcoType.caption,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun LifecycleContent() {
    Paragraph("Todo reporte pasa por estos estados:")
    Bullet("Pendiente", "recibido y esperando que la municipalidad lo tome.")
    Bullet("En atención", "alguien ya está trabajando en el punto.")
    Bullet("Resuelto", "la atención terminó.")
    Paragraph(
        "La municipalidad puede iniciar la atención, marcarla resuelta, devolver " +
            "el reporte a pendiente o reabrirlo. Devolver y reabrir piden una " +
            "nota. Si dos personas cambian el estado a la vez, la app avisa y " +
            "recarga el reporte para evitar pisar cambios.",
    )
    Paragraph(
        "Como ciudadano puedes seguir el estado y el historial en Mis reportes.",
        small = true,
    )
}

@Composable
private fun PrivacyContent() {
    Paragraph(
        "EcoSoft guarda tu correo, nombre y los reportes que envías (foto, " +
            "ubicación, categoría y severidad) únicamente para gestionar su " +
            "atención.",
    )
    Paragraph(
        "La ubicación se usa para priorizar y se guarda con seis decimales. Las " +
            "imágenes se tratan bajo el principio de minimización: solo se sube " +
            "la foto que eliges para el reporte.",
    )
    Paragraph(
        "Puedes eliminar tu cuenta desde Perfil. Se borran tu nombre, correo y " +
            "credenciales, y tus reportes se conservan sin vínculo identificable.",
        small = true,
    )
}

@Composable
private fun Paragraph(text: String, small: Boolean = false) {
    Text(
        text = text,
        style = if (small) EcoType.bodySm else EcoType.bodyMd,
        color = if (small) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurface
        },
    )
}

@Composable
private fun Bullet(title: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(5.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
        )
        Spacer(Modifier.width(EcoSpacing.sm))
        Text(
            text = "$title · $text",
            style = EcoType.bodyMd,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
