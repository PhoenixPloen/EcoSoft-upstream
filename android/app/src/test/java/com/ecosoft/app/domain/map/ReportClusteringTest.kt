package com.ecosoft.app.domain.map

import com.ecosoft.app.domain.model.CategoryRef
import com.ecosoft.app.domain.model.GeoPoint
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportStatus
import com.ecosoft.app.domain.model.ReportSummary
import com.ecosoft.app.domain.model.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportClusteringTest {

    private fun report(
        id: String,
        lat: Double,
        lng: Double,
        priority: Priority = Priority.LOW,
    ) = ReportSummary(
        id = id,
        thumbUrl = null,
        category = CategoryRef(
            id = 1,
            slug = "papel",
            name = "Papel y cartón",
            iconKey = "description",
            stream = StreamInfo("aprovechable", "Aprovechables", "verde", "stream-green"),
        ),
        priority = priority,
        priorityScore = 10.0,
        status = ReportStatus.PENDING,
        location = GeoPoint(lat, lng, 5f, 0),
        capturedAtEpochMs = 1_700_000_000_000,
        activeCount = 1,
        distanceToNearestZoneM = null,
    )

    @Test
    fun `viewport builds the api bbox string`() {
        val viewport = MapViewport(north = 4.72, south = 4.70, east = -74.06, west = -74.08, zoom = 13f)
        assertEquals("-74.08,4.7,-74.06,4.72", viewport.toBbox())
    }

    @Test
    fun `degenerate viewport has no bbox`() {
        assertNull(MapViewport(1.0, 2.0, 3.0, 4.0, 12f).toBbox())
        assertNull(MapViewport(4.7, 4.8, -74.0, -74.1, 12f).toBbox())
        assertFalse(MapViewport(95.0, 90.0, 1.0, 0.0, 12f).isValid)
    }

    @Test
    fun `close pins cluster below the zoom threshold`() {
        val reports = listOf(
            report("a", 4.7110, -74.0720),
            report("b", 4.7111, -74.0721),
            report("c", 4.7500, -74.1000),
        )
        val clusters = ReportClustering.cluster(reports, zoom = 12f)
        assertEquals(2, clusters.size)
        val big = clusters.first { it.count == 2 }
        assertEquals(2, big.count)
        assertTrue(big.isCluster)
        assertEquals(4.71105, big.latitude, 0.0001)
    }

    @Test
    fun `above the threshold every pin is individual`() {
        val reports = listOf(
            report("a", 4.7110, -74.0720),
            report("b", 4.7111, -74.0721),
        )
        val clusters = ReportClustering.cluster(reports, zoom = 15f)
        assertEquals(2, clusters.size)
        assertTrue(clusters.none { it.isCluster })
    }

    @Test
    fun `cluster takes the highest priority of its members`() {
        val reports = listOf(
            report("a", 4.7110, -74.0720, Priority.LOW),
            report("b", 4.7111, -74.0721, Priority.HIGH),
            report("c", 4.7112, -74.0722, Priority.MEDIUM),
        )
        val cluster = ReportClustering.cluster(reports, zoom = 10f).single()
        assertEquals(3, cluster.count)
        assertEquals(Priority.HIGH, cluster.priority)
    }

    @Test
    fun `empty list yields no clusters`() {
        assertTrue(ReportClustering.cluster(emptyList(), 12f).isEmpty())
    }
}
