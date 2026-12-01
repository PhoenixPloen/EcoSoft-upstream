package com.ecosoft.app.core.designsystem.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ecosoft.app.core.designsystem.icon.EcoIcons
import com.ecosoft.app.core.designsystem.theme.EcoMotion
import com.ecosoft.app.core.designsystem.theme.EcoShape
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoTheme
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.domain.model.Priority

/** Floating legend on surface-container-highest at 92%, 16 dp radius. */
@Composable
fun MapLegend(
    modifier: Modifier = Modifier,
    priorities: List<Priority> = listOf(Priority.HIGH, Priority.MEDIUM, Priority.LOW),
) {
    Surface(
        modifier = modifier
            .width(196.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Leyenda de prioridad" },
        shape = EcoShape.lg,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
        shadowElevation = 12.dp,
    ) {
        Column(
            modifier = Modifier.padding(EcoSpacing.md),
            verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
        ) {
            Text(
                text = "Prioridad",
                style = EcoType.titleMd,
                color = MaterialTheme.colorScheme.onSurface,
            )
            priorities.forEach { priority ->
                val dotColor: Color = when (priority) {
                    Priority.HIGH -> EcoTheme.colors.priorityHigh
                    Priority.MEDIUM -> EcoTheme.colors.priorityMedium
                    Priority.LOW -> EcoTheme.colors.priorityLow
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .background(dotColor, EcoShape.full),
                    )
                    Spacer(Modifier.width(EcoSpacing.sm))
                    Text(
                        text = priority.label,
                        style = EcoType.labelMd,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/** tertiary-container strip with icon, message and a "Ver" action. */
@Composable
fun OfflineBanner(
    onView: () -> Unit,
    modifier: Modifier = Modifier,
    text: String = "Sin conexión. Los reportes se enviarán al reconectar.",
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = EcoSpacing.minTouchTarget)
                .padding(start = EcoSpacing.md, end = EcoSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = EcoIcons.Offline,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(EcoSpacing.sm))
            Text(
                text = text,
                style = EcoType.bodySm,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onView,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ),
                modifier = Modifier.heightIn(min = EcoSpacing.minTouchTarget),
            ) {
                Text(text = "Ver", style = EcoType.labelLg)
            }
        }
    }
}

@Composable
fun EcoEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    ctaLabel: String? = null,
    onCta: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(EcoSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(EcoSpacing.md),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = title,
            style = EcoType.titleMd,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            style = EcoType.bodyMd,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (ctaLabel != null && onCta != null) {
            EcoSecondaryButton(text = ctaLabel, onClick = onCta)
        }
    }
}

@Composable
fun EcoErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(EcoSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(EcoSpacing.md),
    ) {
        Icon(
            imageVector = EcoIcons.Error,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.error,
        )
        Text(
            text = message,
            style = EcoType.bodyMd,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        EcoSecondaryButton(text = "Reintentar", onClick = onRetry)
    }
}

/** Skeletons with a 1200 ms pulse, or a spinner when motion is reduced. */
@Composable
fun EcoLoading(
    modifier: Modifier = Modifier,
    rows: Int = 3,
) {
    if (EcoTheme.motion.reducedMotion) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(96.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(32.dp)
                    .semantics { contentDescription = "Cargando" },
                color = MaterialTheme.colorScheme.primary,
            )
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = EcoMotion.PulseMs,
                easing = EcoMotion.PulseEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonAlpha",
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(rows) { index ->
            val fraction = when (index % 3) {
                0 -> 1f
                1 -> 0.85f
                else -> 0.6f
            }
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(20.dp)
                    .alpha(alpha)
                    .background(MaterialTheme.colorScheme.surfaceContainer, EcoShape.sm),
            )
        }
    }
}

@Composable
fun EcoDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String? = null,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = EcoShape.xl,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = title,
                style = EcoType.headlineMd,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = text,
                style = EcoType.bodyMd,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (destructive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                ),
            ) {
                Text(text = confirmLabel, style = EcoType.labelLg)
            }
        },
        dismissButton = dismissLabel?.let {
            {
                TextButton(onClick = onDismissRequest) {
                    Text(text = it, style = EcoType.labelLg)
                }
            }
        },
    )
}

@Composable
fun EcoSnackbar(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = EcoShape.default,
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = EcoSpacing.md, end = EcoSpacing.sm, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = EcoType.bodyMd,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && onAction != null) {
                TextButton(
                    onClick = onAction,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.inversePrimary,
                    ),
                    modifier = Modifier.heightIn(min = EcoSpacing.minTouchTarget),
                ) {
                    Text(text = actionLabel, style = EcoType.labelLg)
                }
            }
        }
    }
}
