package com.ecosoft.app.domain.model

/** Location fix used by the capture flow (WGS84). */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracyM: Float?,
    val capturedAtEpochMs: Long,
) {
    val isApproximate: Boolean get() = (accuracyM ?: 0f) > 50f
    val isUsable: Boolean get() = latitude.isFinite() && longitude.isFinite()
}
