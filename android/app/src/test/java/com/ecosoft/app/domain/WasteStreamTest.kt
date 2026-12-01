package com.ecosoft.app.domain

import com.ecosoft.app.domain.model.WasteStream
import org.junit.Assert.assertEquals
import org.junit.Test

class WasteStreamTest {
    @Test
    fun `every stream exposes a legal color token and non-empty copy`() {
        val allowed = setOf(
            "stream-green",
            "stream-black",
            "stream-brown",
            "stream-red",
            "stream-special",
        )
        WasteStream.entries.forEach { stream ->
            assertEquals(true, stream.colorToken in allowed)
            assertEquals(true, stream.label.isNotBlank())
            assertEquals(true, stream.examples.isNotEmpty())
            assertEquals(true, stream.contentDescription.isNotBlank())
        }
    }
}
