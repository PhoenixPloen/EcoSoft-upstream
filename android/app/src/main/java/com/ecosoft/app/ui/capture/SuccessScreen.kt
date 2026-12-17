package com.ecosoft.app.ui.capture

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import com.ecosoft.app.core.designsystem.component.EcoPrimaryButton
import com.ecosoft.app.core.designsystem.component.EcoSecondaryButton
import com.ecosoft.app.core.designsystem.component.priorityPalette
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoShape
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoTheme
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.domain.model.Priority
import java.text.NumberFormat

/**
 * Capture result (D4-T7): priority calculated by the server, or the queued
 * state when there is no connectivity (D6 will sync it).
 */
@Composable
fun SuccessScreen(
    priority: Priority,
    score: Double,
    categoryName: String,
    queued: Boolean,
    onBackHome: () -> Unit,
    onViewPending: () -> Unit,
    onViewReport: () -> Unit,
) {
    // D8: first successful report is the right moment to ask for the Android
    // 13+ notification permission. Denied permission only disables push; the
    // in-app inbox keeps working.
    val context = LocalContext.current
    var askedPermission by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(queued) {
        if (!queued && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !askedPermission) {
            askedPermission = true
            val granted = ActivityCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    val entrance = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = entrance,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { height -> height / 32 },
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(EcoSpacing.page),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(EcoSpacing.lg, Alignment.CenterVertically),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(EcoTheme.colors.successContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (queued) EcoIcons.Schedule else EcoIcons.CheckCircle,
                    contentDescription = null,
                    tint = EcoTheme.colors.onSuccessContainer,
                    modifier = Modifier.size(32.dp),
                )
            }
            Text(
                text = if (queued) "Pendiente de envío" else "¡Reporte recibido!",
                style = EcoType.headlineLg,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )

            if (queued) {
                Text(
                    text = "Tu reporte está guardado en el teléfono. Reintentaremos el envío cuando vuelva la conexión.",
                    style = EcoType.bodyMd,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else {
                AssignedPriority(priority, score, categoryName)
                Text(
                    text = "Puedes seguir el estado de tu reporte en Historial.",
                    style = EcoType.bodyMd,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm)) {
                EcoPrimaryButton(
                    text = if (queued) "Ver pendientes" else "Ver mi reporte",
                    onClick = if (queued) onViewPending else onViewReport,
                    fullWidth = true,
                )
                EcoSecondaryButton(text = "Volver al inicio", onClick = onBackHome, fullWidth = true)
            }
        }
    }
}

@Composable
private fun AssignedPriority(priority: Priority, score: Double, categoryName: String) {
    val palette = priorityPalette(priority)
    val formattedScore = remember(score) {
        NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }.format(score)
    }
    Surface(
        shape = EcoShape.lg,
        color = palette.container,
        contentColor = palette.onContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(EcoSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(EcoSpacing.xs),
        ) {
            Icon(palette.icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Text(
                text = priority.contentDescription,
                style = EcoType.displayLgMobile,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text("$formattedScore de 100 puntos", style = EcoType.titleMd, textAlign = TextAlign.Center)
            Text(
                text = "La prioridad orienta el orden de atención municipal.",
                style = EcoType.bodyMd,
                textAlign = TextAlign.Center,
            )
            if (categoryName.isNotBlank()) {
                Text(
                    text = "Residuo reportado · $categoryName",
                    style = EcoType.bodySm,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = EcoSpacing.xs),
                )
            }
        }
    }
}
