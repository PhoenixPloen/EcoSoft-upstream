package com.ecosoft.app.ui.zones

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Point
import android.view.MotionEvent
import com.ecosoft.app.domain.model.SensitiveZone
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.BoundingBox
import org.osmdroid.views.MapView
import org.osmdroid.views.Projection
import org.osmdroid.views.overlay.Overlay
import kotlin.math.hypot

/** Draws sensitive-zone circles and routes taps to zone selection or new centers. */
class ZonesOverlay(
    private val density: Float,
) : Overlay() {

    var zones: List<SensitiveZone> = emptyList()
        set(value) {
            field = value
            visibleBounds = value.map { zone ->
                val points = zone.footprint.flatMap { it.flatten() }.filter { it.size >= 2 }
                if (points.isEmpty()) {
                    val slack = zone.radiusM / 90_000.0
                    BoundingBox(zone.latitude + slack, zone.longitude + slack, zone.latitude - slack, zone.longitude - slack)
                } else {
                    BoundingBox(points.maxOf { it[1] }, points.maxOf { it[0] }, points.minOf { it[1] }, points.minOf { it[0] })
                }
            }
        }
    private var visibleBounds: List<BoundingBox> = emptyList()

    /** Unsaved zone shown while the create/edit card is open. */
    var draftZone: ZoneForm? = null
    var colorForType: (String) -> Int = { Color.GRAY }
    var onZoneTap: (SensitiveZone) -> Unit = {}
    var onMapTap: (Double, Double) -> Unit = { _, _ -> }

    private data class Hit(
        val zone: SensitiveZone, val x: Float, val y: Float, val radius: Float, val area: Region? = null,
    ) {
        fun includes(x: Float, y: Float): Boolean =
            area?.contains(x.toInt(), y.toInt()) ?: (hypot(x - this.x, y - this.y) <= radius)
    }

    private var hits: List<Hit> = emptyList()
    private var downX = 0f
    private var downY = 0f
    private var dragging = false

    override fun draw(canvas: Canvas, projection: Projection) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
        }
        val point = Point()
        val drawn = ArrayList<Hit>(zones.size)
        val screen = projection.boundingBox
        zones.forEachIndexed { index, zone ->
            val bounds = visibleBounds[index]
            if (bounds.latNorth < screen.latSouth || bounds.latSouth > screen.latNorth ||
                bounds.lonEast < screen.lonWest || bounds.lonWest > screen.lonEast) return@forEachIndexed
            projection.toPixels(GeoPoint(zone.latitude, zone.longitude), point)
            val radius = projection.metersToPixels(zone.radiusM.toFloat())
            val color = colorForType(zone.type)
            fill.color = Color.argb(48, Color.red(color), Color.green(color), Color.blue(color))
            stroke.color = color
            if (zone.footprint.isEmpty()) {
                canvas.drawCircle(point.x.toFloat(), point.y.toFloat(), radius, fill)
                canvas.drawCircle(point.x.toFloat(), point.y.toFloat(), radius, stroke)
                canvas.drawCircle(point.x.toFloat(), point.y.toFloat(), 4f * density, stroke)
                drawn += Hit(zone, point.x.toFloat(), point.y.toFloat(), radius)
            } else {
                val path = Path().apply { fillType = Path.FillType.EVEN_ODD }
                zone.footprint.forEach { polygon ->
                    polygon.forEach { ring ->
                        ring.filter { it.size >= 2 }.forEachIndexed { pointIndex, coordinate ->
                            projection.toPixels(GeoPoint(coordinate[1], coordinate[0]), point)
                            if (pointIndex == 0) path.moveTo(point.x.toFloat(), point.y.toFloat())
                            else path.lineTo(point.x.toFloat(), point.y.toFloat())
                        }
                        path.close()
                    }
                }
                canvas.drawPath(path, fill)
                canvas.drawPath(path, stroke)
                val bounds = RectF()
                path.computeBounds(bounds, true)
                val region = Region().apply {
                    setPath(path, Region(bounds.left.toInt(), bounds.top.toInt(),
                        bounds.right.toInt() + 1, bounds.bottom.toInt() + 1))
                }
                drawn += Hit(zone, 0f, 0f, 0f, region)
            }
        }

        draftZone?.takeUnless { it.imported }?.let { draft ->
            projection.toPixels(GeoPoint(draft.latitude, draft.longitude), point)
            val radius = projection.metersToPixels(draft.radiusM.toFloat())
            val color = colorForType(draft.type)
            fill.color = Color.argb(80, Color.red(color), Color.green(color), Color.blue(color))
            stroke.color = color
            stroke.strokeWidth = 3f * density
            stroke.pathEffect = DashPathEffect(floatArrayOf(12f * density, 8f * density), 0f)
            canvas.drawCircle(point.x.toFloat(), point.y.toFloat(), radius, fill)
            canvas.drawCircle(point.x.toFloat(), point.y.toFloat(), radius, stroke)
            canvas.drawCircle(point.x.toFloat(), point.y.toFloat(), 6f * density, stroke)
            stroke.pathEffect = null
            stroke.strokeWidth = 2f * density
        }

        hits = drawn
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
                if (hypot(event.x - downX, event.y - downY) > 12f * density) dragging = true
            }
            MotionEvent.ACTION_UP -> {
                if (!dragging) {
                    val hit = hits.firstOrNull { candidate ->
                        candidate.includes(event.x, event.y)
                    }
                    if (hit != null) {
                        onZoneTap(hit.zone)
                    } else {
                        val geo = mapView.projection.fromPixels(event.x.toInt(), event.y.toInt())
                        onMapTap(geo.latitude, geo.longitude)
                    }
                }
                dragging = false
            }
            MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return false
    }
}
