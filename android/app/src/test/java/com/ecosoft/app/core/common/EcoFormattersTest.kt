package com.ecosoft.app.core.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class EcoFormattersTest {
    @Test
    fun `formats Spanish short date with dot after month`() {
        val instant = Instant.parse("2026-10-29T21:10:00Z")
        assertEquals(
            "29 oct. 2026, 21:10",
            EcoFormatters.formatDate(instant, ZoneId.of("UTC")),
        )
    }

    @Test
    fun `formats coordinates with exactly six decimals`() {
        assertEquals(
            "4.609710, -74.081750",
            EcoFormatters.formatCoordinates(4.60971, -74.08175),
        )
    }
}
