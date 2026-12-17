package com.ecosoft.app.ui.map

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportDetail
import com.ecosoft.app.domain.model.ReportSummary
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.Projection
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline

internal fun MapView.drawReportExtent(detail: ReportDetail, color: Int) {
    val end = detail.extentEnd ?: return
    overlays.add(Polyline(this).apply {
        setPoints(listOf(
            GeoPoint(detail.location.latitude, detail.location.longitude),
            GeoPoint(end.latitude, end.longitude),
        ))
        outlinePaint.color = color
        outlinePaint.strokeWidth = 5 * resources.displayMetrics.density
        infoWindow = null
    })
}

internal class ReportExtentOverlay : Overlay() {
    var reports = emptyList<ReportSummary>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 6f
    }
    private val start = Point()
    private val end = Point()

    override fun draw(canvas: Canvas, projection: Projection) {
        for (report in reports) {
            val extent = report.extentEnd ?: continue
            paint.color = priorityColor(report.priority).toArgb()
            projection.toPixels(GeoPoint(report.location.latitude, report.location.longitude), start)
            projection.toPixels(GeoPoint(extent.latitude, extent.longitude), end)
            canvas.drawLine(start.x.toFloat(), start.y.toFloat(), end.x.toFloat(), end.y.toFloat(), paint)
        }
    }
}

internal fun priorityColor(priority: Priority): Color = when (priority) {
    Priority.HIGH -> Color(0xFFCD2939)
    Priority.MEDIUM -> Color(0xFFE56D14)
    Priority.LOW -> Color(0xFFD3A626)
}
