package com.ecosoft.app.ui.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Point
import android.graphics.Rect
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportSummary
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.Projection
import org.osmdroid.views.overlay.Overlay
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Accumulates overlapping report kernels before applying one warm colour scale. */
internal class ReportHeatOverlay : Overlay() {
    var reports: List<ReportSummary> = emptyList()
    private var bitmap: Bitmap? = null
    private var density = FloatArray(0)
    private var pixels = IntArray(0)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val bounds = Rect()
    private val start = Point()
    private val end = Point()

    override fun draw(canvas: Canvas, projection: Projection) {
        if (reports.isEmpty() || canvas.width <= 0 || canvas.height <= 0) return
        val width = (canvas.width + GRID_STEP - 1) / GRID_STEP
        val height = (canvas.height + GRID_STEP - 1) / GRID_STEP
        val surface = bitmap?.takeIf { it.width == width && it.height == height }
            ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                bitmap = it
                density = FloatArray(width * height)
                pixels = IntArray(width * height)
            }
        density.fill(0f)

        for (report in reports) {
            projection.toPixels(GeoPoint(report.location.latitude, report.location.longitude), start)
            val strength = when (report.priority) {
                Priority.HIGH -> 1.35f
                Priority.MEDIUM -> 1.0f
                Priority.LOW -> 0.7f
            }
            val extent = report.extentEnd
            if (extent == null) {
                addKernel(start.x.toFloat(), start.y.toFloat(), strength, width, height)
                continue
            }
            projection.toPixels(GeoPoint(extent.latitude, extent.longitude), end)
            val length = hypot((end.x - start.x).toDouble(), (end.y - start.y).toDouble())
            val steps = ceil(length / (RADIUS * GRID_STEP)).toInt().coerceIn(1, 100)
            for (step in 0..steps) {
                val t = step.toFloat() / steps
                addKernel(start.x + (end.x - start.x) * t, start.y + (end.y - start.y) * t,
                    strength / 2, width, height)
            }
        }

        for (i in density.indices) {
            val intensity = (density[i] / 3f).coerceIn(0f, 1f)
            pixels[i] = if (intensity == 0f) Color.TRANSPARENT else Color.argb(
                (220 * kotlin.math.sqrt(intensity)).roundToInt(),
                (255 - intensity * 49).roundToInt(),
                (217 - intensity * 178).roundToInt(),
                (73 - intensity * 16).roundToInt(),
            )
        }
        surface.setPixels(pixels, 0, width, 0, 0, width, height)
        bounds.set(0, 0, canvas.width, canvas.height)
        canvas.drawBitmap(surface, null, bounds, paint)
    }

    private fun addKernel(xPx: Float, yPx: Float, strength: Float, width: Int, height: Int) {
        val x = (xPx / GRID_STEP).roundToInt()
        val y = (yPx / GRID_STEP).roundToInt()
        for (row in maxOf(0, y - RADIUS)..minOf(height - 1, y + RADIUS)) {
            for (column in maxOf(0, x - RADIUS)..minOf(width - 1, x + RADIUS)) {
                val distance = (row - y) * (row - y) + (column - x) * (column - x)
                val falloff = (1f - distance.toFloat() / (RADIUS * RADIUS)).coerceAtLeast(0f)
                density[row * width + column] += strength * falloff * falloff
            }
        }
    }

    private companion object {
        const val GRID_STEP = 8
        const val RADIUS = 8
    }
}
