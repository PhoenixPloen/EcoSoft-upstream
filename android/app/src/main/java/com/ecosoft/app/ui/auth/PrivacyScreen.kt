package com.ecosoft.app.ui.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ecosoft.app.core.designsystem.component.EcoTopBar
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoType

/** Placeholder for the privacy policy until the legal URL is approved (D9). */
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        EcoTopBar(
            title = "Política de privacidad",
            navigationIcon = EcoIcons.Back,
            onNavigationClick = onBack,
        )
        Column(modifier = Modifier.padding(EcoSpacing.page)) {
            androidx.compose.material3.Text(
                text = "Datos que trataremos",
                style = EcoType.titleMd,
                color = MaterialTheme.colorScheme.onSurface,
            )
            androidx.compose.material3.Text(
                text = "EcoSoft guarda tu correo, nombre y los reportes que envíes " +
                    "(foto, ubicación, categoría y severidad) únicamente para gestionar " +
                    "su atención. La ubicación se usa para priorizar y se guarda con " +
                    "seis decimales; las imágenes se tratan conforme al principio de " +
                    "minimización (RNF-10).",
                style = EcoType.bodyMd,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = EcoSpacing.sm),
            )
            androidx.compose.material3.Text(
                text = "El documento legal definitivo y su URL pública se publican en D9.",
                style = EcoType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = EcoSpacing.md),
            )
        }
    }
}
