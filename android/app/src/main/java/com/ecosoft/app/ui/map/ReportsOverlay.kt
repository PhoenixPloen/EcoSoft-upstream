package com.ecosoft.app.ui.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Point
import android.view.MotionEvent
import com.ecosoft.app.domain.map.MapCluster
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import kotlin.math.hypot
import org.osmdroid.views.overlay.Overlay

/**
 * Draws every pin/cluster in a single pass and hit-tests taps against the last
 * drawn positions. One overlay instead of hundreds of Marker objects keeps
 * panning/zooming smooth with the 500-report viewport cap.
 */
class ReportsOverlay : Overlay() {

    var clusters: List<MapCluster> = emptyList()

    /** Bitmap for a cluster; supplied by the screen so colours follow the theme. */
    var bitmapFor: (MapCluster) -> Bitmap = { cluster -> error("bitmapFor not set for ${cluster.count}") }

    var onClusterClick: (MapCluster, MapView) -> Unit = { _, _ -> }

    private var targets: List<MapHitTarget> = emptyList()
    private var downX = 0f
    private var downY = 0f
    private var dragging = false

    override fun draw(canvas: Canvas, projection: org.osmdroid.views.Projection) {
        val drawn = ArrayList<MapHitTarget>(clusters.size)
        val point = Point()
        clusters.forEach { cluster ->
            projection.toPixels(GeoPoint(cluster.latitude, cluster.longitude), point)
            val bitmap = bitmapFor(cluster)
            canvas.drawBitmap(
                bitmap,
                point.x - bitmap.width / 2f,
                point.y - bitmap.height / 2f,
                null,
            )
            drawn += MapHitTarget(
                cluster = cluster,
                x = point.x.toFloat(),
                y = point.y.toFloat(),
                radiusPx = bitmap.width / 2f,
            )
        }
        targets = drawn
    }

    override fun onDown(event: MotionEvent, mapView: MapView): Boolean {
        downX = event.x
        downY = event.y
        dragging = false
        return false
    }

    override fun onTouchEvent(event: MotionEvent, mapView: MapView): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val slop = 12f * mapView.resources.displayMetrics.density
                if (hypot(event.x - downX, event.y - downY) > slop) dragging = true
            }
            MotionEvent.ACTION_UP -> {
                if (!dragging) {
                    val hit = hitTestMarkers(event.x, event.y, targets)
                    if (hit != null) onClusterClick(hit, mapView)
                }
                dragging = false
            }
            MotionEvent.ACTION_CANCEL -> dragging = false
        }
        // Never consume: MapView keeps panning/zooming normally.
        return false
    }
}
