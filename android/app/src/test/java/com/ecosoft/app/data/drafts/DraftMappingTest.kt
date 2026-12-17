package com.ecosoft.app.data.drafts

import com.ecosoft.app.domain.model.DetectedLabel
import com.ecosoft.app.domain.model.DraftStatus
import com.ecosoft.app.domain.model.ReportDraft
import com.ecosoft.app.domain.model.ReportArea
import com.ecosoft.app.domain.model.Severity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DraftMappingTest {

    @Test
    fun `labels roundtrip through the json column`() {
        val labels = listOf(
            DetectedLabel("Debris", 0.87f),
            DetectedLabel("Botella \"plástica\"", 0.61f),
        )
        val encoded = DraftMapping.encodeLabels(labels)
        val decoded = DraftMapping.decodeLabels(encoded)
        assertEquals(labels.size, decoded.size)
        assertEquals(labels[0], decoded[0])
        assertEquals("Botella \"plástica\"", decoded[1].text)
        assertEquals(0.61f, decoded[1].confidence, 0.0001f)
    }

    @Test
    fun `empty and corrupt json decode to empty list`() {
        assertTrue(DraftMapping.decodeLabels("[]").isEmpty())
        assertTrue(DraftMapping.decodeLabels("").isEmpty())
        assertTrue(DraftMapping.decodeLabels("{oops").isEmpty())
    }

    @Test
    fun `entity roundtrip preserves the draft`() {
        val draft = ReportDraft(
            clientUuid = "c1",
            imagePath = "/a.jpg",
            thumbPath = "/a_thumb.jpg",
            imageWidth = 1600,
            imageHeight = 1067,
            imageBytes = 1234,
            latitude = 4.711,
            longitude = -74.0721,
            accuracyM = 8f,
            capturedAtEpochMs = 42,
            categoryId = 3,
            categorySlug = "escombros",
            severity = Severity.HIGH,
            notes = "Frente al parque",
            aiLabels = listOf(DetectedLabel("Debris", 0.9f)),
            aiSuggested = true,
            status = DraftStatus.DRAFT,
        )
        val entity = DraftMapping.toEntity(draft, now = 99)
        val back = DraftMapping.toDomain(entity)
        assertEquals(draft, back)
        assertEquals(99L, entity.updatedAtEpochMs)
        assertEquals("escombros", entity.categorySlug)
        val incomplete = draft.copy(area = ReportArea.SEGMENT_NEEDS_START)
        assertEquals(incomplete, DraftMapping.toDomain(DraftMapping.toEntity(incomplete)))
        val legacy = entity.copy(endLatitude = 4.712, endLongitude = -74.0721)
        assertEquals(ReportArea.SEGMENT, DraftMapping.toDomain(legacy).area)
    }
}
