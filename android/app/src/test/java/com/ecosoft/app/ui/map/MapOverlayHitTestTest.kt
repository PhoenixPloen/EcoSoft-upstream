package com.ecosoft.app.ui.map

import com.ecosoft.app.domain.map.MapCluster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MapOverlayHitTestTest {

    private fun cluster(lat: Double, lng: Double) = MapCluster(
        reports = emptyList(),
        latitude = lat,
        longitude = lng,
    )

    @Test
    fun `tap inside a marker returns it`() {
        val pin = cluster(4.711, -74.072)
        val targets = listOf(MapHitTarget(pin, x = 100f, y = 200f, radiusPx = 40f))
        assertEquals(pin, hitTestMarkers(110f, 210f, targets))
    }

    @Test
    fun `tap outside every marker returns null`() {
        val targets = listOf(MapHitTarget(cluster(4.7, -74.0), 100f, 200f, 40f))
        assertNull(hitTestMarkers(300f, 300f, targets))
    }

    @Test
    fun `overlapping markers pick the nearest one`() {
        val far = cluster(1.0, 1.0)
        val near = cluster(2.0, 2.0)
        val targets = listOf(
            MapHitTarget(far, x = 100f, y = 100f, radiusPx = 50f),
            MapHitTarget(near, x = 120f, y = 105f, radiusPx = 50f),
        )
        assertEquals(near, hitTestMarkers(118f, 106f, targets))
    }

    @Test
    fun `empty map is safe`() {
        assertNull(hitTestMarkers(10f, 10f, emptyList()))
    }
}
