package com.ecosoft.app.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DestinationsUiTest {
    @Test
    fun `bottom bars expose exactly three unique destinations`() {
        listOf(CitizenDestinations, MunicipalDestinations).forEach { destinations ->
            assertEquals(3, destinations.size)
            assertEquals(3, destinations.map { it.route }.toSet().size)
            assertTrue(destinations.all { it.label.isNotBlank() })
        }
    }
}
