package com.ecosoft.app.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.ecosoft.app.domain.model.GeoPoint
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume

/** Location contract; null means "no usable fix" without throwing. */
interface LocationProvider {
    suspend fun current(): GeoPoint?
}

/**
 * FusedLocationProvider: high-accuracy fix with a 10 s timeout and a
 * last-known fallback (≤5 min, ≤100 m). No background collection, no history
 * (RNF-10).
 */
@Singleton
class FusedLocationProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : LocationProvider {

    @SuppressLint("MissingPermission")
    override suspend fun current(): GeoPoint? = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext null
        val client = LocationServices.getFusedLocationProviderClient(context)

        val fresh = runCatching {
            withTimeout(TIMEOUT_MS) {
                suspendCancellableCoroutine<Location?> { continuation ->
                    val tokenSource = com.google.android.gms.tasks.CancellationTokenSource()
                    continuation.invokeOnCancellation { tokenSource.cancel() }
                    client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
                        .addOnSuccessListener { location ->
                            if (continuation.isActive) continuation.resume(location)
                        }
                        .addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
                }
            }
        }.getOrNull()

        (fresh ?: lastKnown(client))?.toGeoPoint()
    }

    @SuppressLint("MissingPermission")
    private suspend fun lastKnown(client: com.google.android.gms.location.FusedLocationProviderClient): Location? =
        suspendCancellableCoroutine<Location?> { continuation ->
            client.lastLocation
                .addOnSuccessListener { location -> if (continuation.isActive) continuation.resume(location) }
                .addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
        }

    private fun Location.isFreshEnough(now: Long = System.currentTimeMillis()): Boolean =
        now - time <= LAST_KNOWN_MAX_AGE_MS && accuracy <= LAST_KNOWN_MAX_ACCURACY_M

    private fun Location?.toGeoPoint(): GeoPoint? {
        if (this == null) return null
        if (!isFreshEnough()) return null
        return GeoPoint(
            latitude = latitude,
            longitude = longitude,
            accuracyM = accuracy,
            capturedAtEpochMs = time,
        )
    }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val LAST_KNOWN_MAX_AGE_MS = 5 * 60 * 1000L
        const val LAST_KNOWN_MAX_ACCURACY_M = 100f
    }
}
