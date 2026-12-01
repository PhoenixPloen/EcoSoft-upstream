package com.ecosoft.app.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.ecosoft.app.R

/**
 * Local OFL fonts, no runtime download. Roboto is used for brand display text,
 * Roboto Flex for all UI text (DESIGN.md §Typography).
 */
val RobotoDisplay = FontFamily(
    Font(R.font.roboto_regular, FontWeight.Normal),
    Font(R.font.roboto_medium, FontWeight.Medium),
    Font(R.font.roboto_semibold, FontWeight.SemiBold),
    Font(R.font.roboto_bold, FontWeight.Bold),
)

val RobotoFlexUi = FontFamily(
    Font(R.font.roboto_flex_regular, FontWeight.Normal),
    Font(R.font.roboto_flex_medium, FontWeight.Medium),
    Font(R.font.roboto_flex_semibold, FontWeight.SemiBold),
    Font(R.font.roboto_flex_bold, FontWeight.Bold),
)

/** The exact 13 styles declared in DESIGN.md, plus Material aliases. */
object EcoType {
    val displayLg = TextStyle(
        fontFamily = RobotoDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp,
    )
    val displayLgMobile = TextStyle(
        fontFamily = RobotoDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.25).sp,
    )
    val headlineLg = TextStyle(
        fontFamily = RobotoFlexUi,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.2).sp,
    )
    val headlineMd = TextStyle(
        fontFamily = RobotoFlexUi,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    )
    val titleMd = TextStyle(
        fontFamily = RobotoFlexUi,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    )
    val bodyLg = TextStyle(
        fontFamily = RobotoFlexUi,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    )
    val bodyMd = TextStyle(
        fontFamily = RobotoFlexUi,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    )
    val bodySm = TextStyle(
        fontFamily = RobotoFlexUi,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    )
    val labelLg = TextStyle(
        fontFamily = RobotoFlexUi,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    )
    val labelMd = TextStyle(
        fontFamily = RobotoFlexUi,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
        fontFeatureSettings = "liga 0",
    )
    val labelSm = TextStyle(
        fontFamily = RobotoFlexUi,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "liga 0",
    )
    val caption = TextStyle(
        fontFamily = RobotoFlexUi,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "liga 0",
    )

    internal fun asTypography(): Typography = Typography(
        displayLarge = displayLg,
        displayMedium = displayLgMobile,
        displaySmall = headlineLg,
        headlineLarge = headlineLg,
        headlineMedium = headlineMd,
        headlineSmall = headlineMd,
        titleLarge = headlineMd,
        titleMedium = titleMd,
        titleSmall = labelLg,
        bodyLarge = bodyLg,
        bodyMedium = bodyMd,
        bodySmall = bodySm,
        labelLarge = labelLg,
        labelMedium = labelMd,
        labelSmall = labelSm,
    )
}

/** Trims the extra leading that otherwise breaks compact 16 dp chips. */
internal val EcoLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)
