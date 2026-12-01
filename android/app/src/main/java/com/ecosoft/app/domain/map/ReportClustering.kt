package com.ecosoft.app.domain.map

import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportSummary

/** Visible map area; `zoom` is the camera zoom used to decide clustering. */
data class MapViewport(
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double,
    val zoom: Float,
) {
    val isValid: Boolean
        get() = north > south && east > west && north <= 90 && south >= -90

    /** `minLng,minLat,maxLng,maxLat` as the API expects; null if degenerate. */
    fun toBbox(): String? {
        if (!isValid) return null
        val clampedLatSouth = south.coerceIn(-85.0, 85.0)
        val clampedLatNorth = north.coerceIn(-85.0, 85.0)
        val west = west.coerceIn(-180.0, 180.0)
        val east = east.coerceIn(-180.0, 180.0)
        if (east <= west) return null
        return "$west,$clampedLatSouth,$east,$clampedLatNorth"
    }
}

/** A pin or a cluster of pins at the same grid cell. */
data class MapCluster(
    val reports: List<ReportSummary>,
    val latitude: Double,
    val longitude: Double,
) {
    val isCluster: Boolean get() = reports.size > 1
    val count: Int get() = reports.size

    /** Highest priority in the group drives the cluster colour. */
    val priority: Priority
        get() = reports.map { it.priority }.minByOrNull { it.ordinal } ?: Priority.LOW
}

/**
 * Grid clustering for the map (no external dependency, unit tested).
 *
 * Above [INDIVIDUAL_ZOOM] every pin is individual. Below it, pins snap to a
 * cell of `84.375 / 2^zoom` degrees (~60 dp at that zoom) and each non-empty
 * cell becomes a cluster whose position is the mean of its members.
 */
object ReportClustering {
    const val INDIVIDUAL_ZOOM = 14f

    fun cluster(reports: List<ReportSummary>, zoom: Float): List<MapCluster> {
        if (reports.isEmpty()) return emptyList()
        if (zoom >= INDIVIDUAL_ZOOM) {
            return reports.map { report ->
                MapCluster(
                    reports = listOf(report),
                    latitude = report.location.latitude,
                    longitude = report.location.longitude,
                )
            }
        }
        val safeZoom = zoom.coerceIn(1f, 20f)
        val cellDegrees = 84.375 / Math.pow(2.0, safeZoom.toDouble())
        return reports
            .groupBy { report ->
                val latCell = Math.floor(report.location.latitude / cellDegrees).toInt()
                val lngCell = Math.floor(report.location.longitude / cellDegrees).toInt()
                latCell to lngCell
            }
            .values
            .map { group ->
                MapCluster(
                    reports = group,
                    latitude = group.map { it.location.latitude }.average(),
                    longitude = group.map { it.location.longitude }.average(),
                )
            }
    }
}
