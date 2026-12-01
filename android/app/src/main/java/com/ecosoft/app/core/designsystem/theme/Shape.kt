package com.ecosoft.app.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** DESIGN.md §Shapes: 4 / 8 / 12 / 16 / 24 / full. */
object EcoShape {
    val sm = RoundedCornerShape(4.dp)
    val default = RoundedCornerShape(8.dp)
    val md = RoundedCornerShape(12.dp)
    val lg = RoundedCornerShape(16.dp)
    val xl = RoundedCornerShape(24.dp)
    val full = RoundedCornerShape(9999.dp)
}

val EcoShapes = Shapes(
    extraSmall = EcoShape.sm,
    small = EcoShape.default,
    medium = EcoShape.md,
    large = EcoShape.lg,
    extraLarge = EcoShape.xl,
)
