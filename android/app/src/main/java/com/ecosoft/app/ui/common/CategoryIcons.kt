package com.ecosoft.app.ui.common

import androidx.compose.ui.graphics.vector.ImageVector
import com.ecosoft.app.core.designsystem.icon.EcoIcons

/** Maps the server `iconKey` to a Material symbol, with a safe fallback. */
fun categoryIcon(iconKey: String): ImageVector = when (iconKey) {
    "warning" -> EcoIcons.Warning
    "devices" -> EcoIcons.Info
    "construction" -> EcoIcons.Warning
    "chair" -> EcoIcons.Home
    "sanitizer" -> EcoIcons.Warning
    "compost" -> EcoIcons.CheckCircle
    "delete_sweep" -> EcoIcons.Delete
    "recycling" -> EcoIcons.CheckCircle
    "glass" -> EcoIcons.Info
    "hardware" -> EcoIcons.Filter
    "dry_cleaning" -> EcoIcons.Filter
    "description" -> EcoIcons.Info
    else -> EcoIcons.Info
}
