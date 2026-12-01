package com.ecosoft.app.ui.map

import com.ecosoft.app.domain.map.MapCluster

/** A drawn marker position in screen pixels (used for tap hit-testing). */
data class MapHitTarget(
    val cluster: MapCluster,
    val x: Float,
    val y: Float,
    val radiusPx: Float,
)

/**
 * Returns the nearest marker whose screen circle contains the tap, so taps
 * between overlapping markers pick the visually closest one.
 */
fun hitTestMarkers(tapX: Float, tapY: Float, targets: List<MapHitTarget>): MapCluster? {
    var best: MapCluster? = null
    var bestDistance = Float.MAX_VALUE
    for (target in targets) {
        val dx = tapX - target.x
        val dy = tapY - target.y
        val distance = dx * dx + dy * dy
        if (distance <= target.radiusPx * target.radiusPx && distance < bestDistance) {
            best = target.cluster
            bestDistance = distance
        }
    }
    return best
}
