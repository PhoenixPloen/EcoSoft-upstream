package com.ecosoft.app.ui.debug

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.ecosoft.app.core.navigation.Destinations

fun NavGraphBuilder.galleryGraph(navController: NavHostController) {
    composable(Destinations.GALLERY) {
        GalleryScreen(onBack = { navController.popBackStack() })
    }
}
