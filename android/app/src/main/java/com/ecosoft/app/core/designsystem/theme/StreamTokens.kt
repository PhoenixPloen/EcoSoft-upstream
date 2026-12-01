package com.ecosoft.app.core.designsystem.theme

import android.util.Log
import com.ecosoft.app.BuildConfig

/**
 * Maps the API's `colorToken` 1:1 to a stream extension. Unknown tokens must
 * never crash a screen: they fall back to the neutral "special" palette and are
 * logged in debug builds only.
 */
fun EcoExtendedColors.streamFor(colorToken: String?): StreamColors = when (colorToken) {
    "stream-green" -> streamGreen
    "stream-black" -> streamBlack
    "stream-brown" -> streamBrown
    "stream-red" -> streamRed
    "stream-special" -> streamSpecial
    else -> {
        if (BuildConfig.DEBUG) {
            Log.w("EcoTheme", "Unknown stream colorToken='$colorToken'; using stream-special")
        }
        streamSpecial
    }
}
