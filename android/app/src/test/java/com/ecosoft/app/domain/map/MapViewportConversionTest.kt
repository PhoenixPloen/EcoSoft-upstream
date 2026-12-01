package com.ecosoft.app.domain.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapViewportConversionTest {

    @Test
    fun `visible bounds become the api viewport`() {
        val viewport = mapViewportOf(
            bounds = GeoBounds(north = 4.72, south = 4.70, east = -74.06, west = -74.08),
            zoom = 13.5f,
        )
        assertEquals(4.72, viewport!!.north, 0.0001)
        assertEquals(4.70, viewport.south, 0.0001)
        assertEquals(-74.06, viewport.east, 0.0001)
        assertEquals(-74.08, viewport.west, 0.0001)
        assertEquals(13.5f, viewport.zoom)
    }

    @Test
    fun `degenerate bounds are rejected before the first layout`() {
        assertNull(
            mapViewportOf(GeoBounds(north = 0.0, south = 0.0, east = 0.0, west = 0.0), 12f),
        )
        assertNull(
            mapViewportOf(GeoBounds(north = 4.70, south = 4.72, east = -74.06, west = -74.08), 12f),
        )
    }

    @Test
    fun `non finite values are rejected`() {
        assertNull(
            mapViewportOf(
                GeoBounds(north = Double.NaN, south = 0.0, east = 1.0, west = 0.0),
                12f,
            ),
        )
    }

    @Test
    fun `zoom is clamped to the supported range`() {
        val min = mapViewportOf(GeoBounds(1.0, 0.0, 1.0, 0.0), -5f)!!
        val max = mapViewportOf(GeoBounds(1.0, 0.0, 1.0, 0.0), 30f)!!
        assertEquals(MIN_MAP_ZOOM, min.zoom)
        assertEquals(MAX_MAP_ZOOM, max.zoom)
        assertTrue(min.zoom >= MIN_MAP_ZOOM)
    }
}
