package com.ecosoft.app.core.common

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Locale-stable formatters shared by report cards, detail and gallery. */
object EcoFormatters {
    private val SpanishLocale = Locale.forLanguageTag("es-ES")

    fun formatDate(
        instant: Instant,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String = DateTimeFormatter
        .ofPattern("d MMM'. 'yyyy', 'HH:mm", SpanishLocale)
        .withZone(zone)
        .format(instant)

    /** WGS84 with exactly six decimals, as required by the API contract. */
    fun formatCoordinates(latitude: Double, longitude: Double): String =
        String.format(Locale.US, "%.6f, %.6f", latitude, longitude)
}
