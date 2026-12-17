package com.ecosoft.app.ui.capture

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.ecosoft.app.core.designsystem.theme.EcoSpacing
import com.ecosoft.app.core.designsystem.theme.EcoType
import com.ecosoft.app.core.network.dto.LocationDto
import com.ecosoft.app.domain.model.GeoPoint
import com.ecosoft.app.domain.model.ReportCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Query

@Serializable
internal data class RecyclingPoint(
    val name: String,
    val location: LocationDto,
    val address: String? = null,
    val schedule: String? = null,
    val acceptedStreams: List<String> = emptyList(),
    val acceptedCategoryIds: List<Int> = emptyList(),
)

internal interface RecyclingPointsApi {
    @GET("recycling-points")
    suspend fun points(@Query("bbox") bbox: String): List<RecyclingPoint>
}

@HiltViewModel
internal class RecyclingPointsViewModel @Inject constructor(retrofit: Retrofit) : ViewModel() {
    private val api = retrofit.create(RecyclingPointsApi::class.java)

    suspend fun nearby(origin: GeoPoint, category: ReportCategory): List<Pair<RecyclingPoint, Int>> {
        val latitudeSpan = 0.019
        val longitudeSpan = latitudeSpan / kotlin.math.cos(Math.toRadians(origin.latitude)).coerceAtLeast(0.1)
        val bbox = listOf((origin.longitude - longitudeSpan).coerceAtLeast(-180.0),
            (origin.latitude - latitudeSpan).coerceAtLeast(-90.0),
            (origin.longitude + longitudeSpan).coerceAtMost(180.0),
            (origin.latitude + latitudeSpan).coerceAtMost(90.0)).joinToString(",")
        val start = org.osmdroid.util.GeoPoint(origin.latitude, origin.longitude)
        return api.points(bbox)
            .filterNot { it.name.endsWith("(demo)", ignoreCase = true) }
            .filter { point ->
                if (point.acceptedCategoryIds.isEmpty()) category.stream.code in point.acceptedStreams
                else category.id in point.acceptedCategoryIds
            }
            .map { point -> point to start.distanceToAsDouble(
                org.osmdroid.util.GeoPoint(point.location.latitude, point.location.longitude),
            ).toInt() }
            .filter { (_, distance) -> distance <= 2_000 }
            .sortedBy { (_, distance) -> distance }
            .take(5)
    }
}

@Composable
internal fun RecyclingPointsDialog(
    origin: GeoPoint,
    category: ReportCategory,
    onDismiss: () -> Unit,
    viewModel: RecyclingPointsViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel(),
) {
    val context = LocalContext.current
    var points by remember { mutableStateOf<List<Pair<RecyclingPoint, Int>>?>(null) }
    var error by remember { mutableStateOf(false) }
    var locationAppUnavailable by remember { mutableStateOf(false) }
    LaunchedEffect(origin, category.id) {
        try {
            points = viewModel.nearby(origin, category)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = true
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dónde reciclar") },
        text = {
            Column(
                Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(EcoSpacing.sm),
            ) {
                Text("Puntos registrados para ${category.name.lowercase()} a hasta 2 km del reporte.",
                    style = EcoType.bodySm)
                when {
                    error -> Text("No pudimos consultar los puntos. Puedes volver a intentarlo.",
                        color = MaterialTheme.colorScheme.error)
                    points == null -> Text("Buscando puntos cercanos…")
                    points.orEmpty().isEmpty() -> Text("No hay puntos compatibles registrados cerca. Puedes enviar el reporte.")
                    else -> points.orEmpty().forEach { (point, distance) ->
                        HorizontalDivider()
                        Text(point.name, style = EcoType.titleMd)
                        Text("${distance} m en línea recta", style = EcoType.caption)
                        point.address?.let { Text(it, style = EcoType.bodySm) }
                        point.schedule?.let { Text(it, style = EcoType.bodySm) }
                        TextButton(onClick = {
                            val coords = "${point.location.latitude},${point.location.longitude}"
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$coords?q=$coords")))
                            } catch (_: ActivityNotFoundException) {
                                locationAppUnavailable = true
                            }
                        }) { Text("Abrir ubicación") }
                    }
                }
                if (locationAppUnavailable) Text("Este dispositivo no tiene una app de mapas disponible.")
                TextButton(onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://perulimpio.minam.gob.pe/yo-reciclo/")))
                    } catch (_: ActivityNotFoundException) {
                        locationAppUnavailable = true
                    }
                }) { Text("Consultar guía oficial del MINAM") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}
