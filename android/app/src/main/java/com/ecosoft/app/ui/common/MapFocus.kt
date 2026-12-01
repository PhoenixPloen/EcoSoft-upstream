package com.ecosoft.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.ecosoft.app.data.map.MapFocusHolder
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface MapFocusEntryPoint {
    fun mapFocusHolder(): MapFocusHolder
}

@Composable
fun rememberMapFocusHolder(): MapFocusHolder {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        EntryPointAccessors.fromApplication(context, MapFocusEntryPoint::class.java).mapFocusHolder()
    }
}
