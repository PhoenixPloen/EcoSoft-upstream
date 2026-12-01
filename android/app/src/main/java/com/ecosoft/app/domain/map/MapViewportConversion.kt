package com.ecosoft.app.domain.map

/** Bounds reported by the map engine, independent from osmdroid types. */
data class GeoBounds(
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double,
)

/**
 * Converts engine bounds + zoom into the app viewport. Returns null for
 * degenerate/invalid bounds (e.g. before the first layout) and clamps the zoom
 * to the range the clustering and API expect.
 */
fun mapViewportOf(bounds: GeoBounds, zoom: Float): MapViewport? {
    if (!bounds.north.isFinite() || !bounds.south.isFinite() ||
        !bounds.east.isFinite() || !bounds.west.isFinite()
    ) {
        return null
    }
    val north = bounds.north.coerceIn(-85.0, 85.0)
    val south = bounds.south.coerceIn(-85.0, 85.0)
    val west = bounds.west.coerceIn(-180.0, 180.0)
    val east = bounds.east.coerceIn(-180.0, 180.0)
    if (north <= south || east <= west) return null
    return MapViewport(
        north = north,
        south = south,
        east = east,
        west = west,
        zoom = zoom.coerceIn(MIN_MAP_ZOOM, MAX_MAP_ZOOM),
    )
}

const val MIN_MAP_ZOOM = 1f
const val MAX_MAP_ZOOM = 20f
