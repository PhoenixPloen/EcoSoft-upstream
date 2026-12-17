package com.ecosoft.app.ui.map

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.doOnLayout
import com.ecosoft.app.core.designsystem.theme.EcoShape
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.domain.model.GeoPoint
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.cos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.osmdroid.util.BoundingBox
import org.osmdroid.api.IGeoPoint
import org.osmdroid.views.Projection
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.util.GeoPoint as OsmPoint

internal data class ReportPlace(val address: String?, val municipality: String? = null, val loading: Boolean = false)

@Composable
internal fun ReportAddressLines(start: GeoPoint, end: GeoPoint?, fallback: String? = null) {
    val startPlace = rememberReportPlace(start)
    val endPlace = rememberReportPlace(end)
    Column {
        val address = fallback ?: startPlace.address ?: if (startPlace.loading) "Buscando la dirección…"
            else "Punto marcado en el mapa"
        Text(if (end == null) address else "A · $address", style = EcoType.bodyMd)
        startPlace.municipality?.let {
            Text(it, style = EcoType.bodySm, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (end != null) {
            Text("B · ${endPlace.address ?: if (endPlace.loading) "Buscando la dirección…" else "Fin marcado en el mapa"}",
                style = EcoType.bodyMd)
            Text("Tramo aproximado entre los puntos señalados.", style = EcoType.bodySm)
        }
    }
}

@Composable
internal fun rememberReportPlace(point: GeoPoint?, settleMs: Long = 0): ReportPlace {
    val context = LocalContext.current.applicationContext
    val latitude = point?.latitude
    val longitude = point?.longitude
    var place by remember(latitude, longitude) { mutableStateOf(ReportPlace(null, loading = point != null)) }
    LaunchedEffect(latitude, longitude) {
        if (point == null) return@LaunchedEffect
        delay(settleMs)
        val nearby = withContext(Dispatchers.IO) { PilotPlaces.nearby(context, point) }
        if (nearby.address != null) place = nearby
        val address = withTimeoutOrNull(4_500) { reverseAddress(context, point) }
        place = ReportPlace(
            address = address?.streetLabel() ?: nearby.address,
            municipality = nearby.municipality ?: address?.municipalityLabel(),
        )
    }
    return place
}

private suspend fun reverseAddress(context: Context, point: GeoPoint): Address? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context, Locale.forLanguageTag("es-PE"))
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { continuation ->
                geocoder.getFromLocation(point.latitude, point.longitude, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (continuation.isActive) continuation.resume(addresses.firstOrNull())
                    }
                    override fun onError(errorMessage: String?) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                })
            }
        } else {
            withContext(Dispatchers.IO) {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(point.latitude, point.longitude, 1)?.firstOrNull()
            }
        }
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}

private fun Address.streetLabel(): String? {
    val street = thoroughfare?.takeIf { it.isNotBlank() } ?: return null
    val number = subThoroughfare.orEmpty().trim()
    val district = subLocality?.takeUnless { it.equals(street, ignoreCase = true) }
    val streetAndNumber = listOf(street, number).filter(String::isNotBlank).joinToString(" ")
    return listOfNotNull(streetAndNumber, district).joinToString(", ")
}

private fun Address.municipalityLabel(): String? {
    if (countryCode != "PE" || !adminArea.orEmpty().contains("Lima", ignoreCase = true)) return null
    val district = listOfNotNull(subLocality, locality, subAdminArea)
        .firstOrNull { it.equals("Cercado de Lima", ignoreCase = true) }
    return district?.let { "Municipalidad Metropolitana de Lima" }
}

@Serializable
private data class PilotStreets(val campus: List<List<Double>>, val streets: List<PilotStreet>)

@Serializable
private data class PilotStreet(val name: String, val points: List<List<Double>>)

private object PilotPlaces {
    @Volatile private var cached: PilotStreets? = null

    fun nearby(context: Context, point: GeoPoint): ReportPlace {
        if (point.latitude !in -12.066..-12.041 || point.longitude !in -77.100..-77.069) return ReportPlace(null)
        val data = cached ?: synchronized(this) {
            cached ?: context.assets.open("san-marcos-streets.json").bufferedReader().use {
                Json.decodeFromString<PilotStreets>(it.readText()).also { result -> cached = result }
            }
        }
        val onCampus = insideCampus(point, data.campus)
        val scaleX = 111_320.0 * cos(Math.toRadians(point.latitude))
        var minDistanceSquared = 70.0 * 70.0
        var street: String? = null
        for (candidate in data.streets) {
            for (i in 1 until candidate.points.size) {
                val from = candidate.points[i - 1]
                val to = candidate.points[i]
                val ax = (from[0] - point.longitude) * scaleX
                val ay = (from[1] - point.latitude) * 111_320.0
                val bx = (to[0] - point.longitude) * scaleX - ax
                val by = (to[1] - point.latitude) * 111_320.0 - ay
                val squaredLength = bx * bx + by * by
                if (squaredLength == 0.0) continue
                val t = (-(ax * bx + ay * by) / squaredLength).coerceIn(0.0, 1.0)
                val x = ax + t * bx
                val y = ay + t * by
                val distance = x * x + y * y
                if (distance < minDistanceSquared) {
                    minDistanceSquared = distance
                    street = candidate.name
                }
            }
        }
        val fallback = when {
            street != null -> "Cerca de $street"
            onCampus -> "Ciudad Universitaria de San Marcos"
            else -> null
        }
        return ReportPlace(fallback, if (onCampus) "Municipalidad Metropolitana de Lima" else null)
    }

    private fun insideCampus(point: GeoPoint, ring: List<List<Double>>): Boolean {
        var inside = false
        for (i in 1 until ring.size) {
            val (x1, y1) = ring[i - 1]
            val (x2, y2) = ring[i]
            if ((y1 > point.latitude) != (y2 > point.latitude) &&
                point.longitude < (x2 - x1) * (point.latitude - y1) / (y2 - y1) + x1) {
                inside = !inside
            }
        }
        return inside
    }
}

@Composable
internal fun ReportPlacePreview(start: GeoPoint, end: GeoPoint?, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.primary.toArgb()
    val color = MaterialTheme.colorScheme.surface
    key(start.latitude, start.longitude, end?.latitude, end?.longitude, ink) {
        Box(modifier.clip(EcoShape.md)) {
            EcoMapView(
                initialViewport = MapUiState.viewportAround(start.latitude, start.longitude, 17f),
                modifier = Modifier.fillMaxSize().semantics {
                    contentDescription = if (end == null) "Punto marcado en el mapa" else "Mapa con el inicio y el fin del tramo"
                },
                interactive = false,
                onMapReady = { map ->
                    map.overlays.add(ReportPlaceOverlay(start, end, ink, map.resources.displayMetrics.density))
                    if (end != null) map.doOnLayout {
                        map.zoomToBoundingBox(
                            BoundingBox.fromGeoPoints(listOf(start.osm(), end.osm())),
                            false, (30 * map.resources.displayMetrics.density).toInt(), 17.0, 0L,
                        )
                    }
                },
            )
            Text(
                "© OpenStreetMap contributors",
                style = EcoType.caption,
                modifier = Modifier.align(Alignment.BottomStart).background(color).padding(horizontal = 4.dp),
            )
        }
    }
}

/** The shaded corridor is a visual estimate between the points selected by the citizen. */
internal class ReportPlaceOverlay(
    start: GeoPoint,
    end: GeoPoint?,
    private val ink: Int,
    private val density: Float,
    private val selectedEnd: (() -> IGeoPoint)? = null,
) : Overlay() {
    private val startPoint = start.osm()
    private val endPoint = end?.osm()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val a = Point()
    private val b = Point()

    override fun draw(canvas: Canvas, projection: Projection) {
        projection.toPixels(startPoint, a)
        val destination = endPoint ?: selectedEnd?.invoke()
        if (destination != null) {
            projection.toPixels(destination, b)
            paint.color = ink
            paint.alpha = 62
            paint.strokeWidth = 23 * density
            canvas.drawLine(a.x.toFloat(), a.y.toFloat(), b.x.toFloat(), b.y.toFloat(), paint)
            paint.alpha = 220
            paint.strokeWidth = 3 * density
            canvas.drawLine(a.x.toFloat(), a.y.toFloat(), b.x.toFloat(), b.y.toFloat(), paint)
            if (selectedEnd == null) mark(canvas, b, "B")
        }
        mark(canvas, a, if (destination != null) "A" else null)
    }

    private fun mark(canvas: Canvas, point: Point, label: String?) {
        val radius = if (label == null) 8 * density else 11 * density
        paint.color = android.graphics.Color.WHITE
        canvas.drawCircle(point.x.toFloat(), point.y.toFloat(), radius + 2 * density, paint)
        paint.color = ink
        canvas.drawCircle(point.x.toFloat(), point.y.toFloat(), radius, paint)
        if (label != null) {
            paint.color = android.graphics.Color.WHITE
            paint.textSize = 11 * density
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(label, point.x.toFloat(), point.y - (paint.ascent() + paint.descent()) / 2, paint)
        }
    }
}

private fun GeoPoint.osm(): OsmPoint = OsmPoint(latitude, longitude)
