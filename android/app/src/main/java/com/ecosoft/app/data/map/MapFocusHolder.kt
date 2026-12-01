package com.ecosoft.app.data.map

import javax.inject.Inject
import javax.inject.Singleton

/** Carries a one-shot "center the map here" request between screens. */
@Singleton
class MapFocusHolder @Inject constructor() {
    @Volatile
    var latitude: Double? = null

    @Volatile
    var longitude: Double? = null

    fun set(latitude: Double, longitude: Double) {
        this.latitude = latitude
        this.longitude = longitude
    }

    fun consume(): Pair<Double, Double>? {
        val lat = latitude ?: return null
        val lng = longitude ?: return null
        latitude = null
        longitude = null
        return lat to lng
    }
}
