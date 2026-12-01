package com.ecosoft.app.domain.map

import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportCategory
import com.ecosoft.app.domain.model.Severity
import com.ecosoft.app.domain.model.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ReportGroupingTest {

    private fun category(slug: String, streamCode: String) = ReportCategory(
        id = slug.hashCode(),
        slug = slug,
        name = slug,
        description = "",
        examples = emptyList(),
        stream = StreamInfo(streamCode, streamCode, "color", "stream-green"),
        iconKey = "info",
        defaultSeverity = Severity.MEDIUM,
        typeWeight = 50,
        referencePriority = Priority.MEDIUM,
        handlingNote = null,
    )

    private fun report(id: String, epochMs: Long) = com.ecosoft.app.domain.model.ReportSummary(
        id = id,
        thumbUrl = null,
        category = com.ecosoft.app.domain.model.CategoryRef(
            1, "papel", "Papel", "description",
            StreamInfo("aprovechable", "Aprovechables", "verde", "stream-green"),
        ),
        priority = Priority.LOW,
        priorityScore = 5.0,
        status = com.ecosoft.app.domain.model.ReportStatus.PENDING,
        location = com.ecosoft.app.domain.model.GeoPoint(1.0, 2.0, null, 0),
        capturedAtEpochMs = epochMs,
        activeCount = 1,
        distanceToNearestZoneM = null,
    )

    @Test
    fun `months are newest first and labelled in spanish`() {
        val november = Instant.parse("2026-11-12T15:00:00Z").toEpochMilli()
        val october = Instant.parse("2026-10-02T15:00:00Z").toEpochMilli()
        val groups = ReportGrouping.byMonth(listOf(report("a", october), report("b", november)))
        assertEquals(2, groups.size)
        assertTrue(groups[0].label.contains("noviembre"))
        assertTrue(groups[1].label.contains("octubre"))
        assertEquals("b", groups[0].reports.first().id)
    }

    @Test
    fun `streams follow the ntp colour order`() {
        val sections = ReportGrouping.streamSections(
            listOf(
                category("electronicos", "especial"),
                category("plasticos", "aprovechable"),
                category("organicos", "organico"),
                category("sanitarios", "no_aprovechable"),
                category("peligrosos", "peligroso"),
            ),
        )
        assertEquals(
            listOf("aprovechable", "no_aprovechable", "organico", "peligroso", "especial"),
            sections.map { it.stream.code },
        )
    }

    @Test
    fun `priority reason never exposes the formula`() {
        val text = ReportGrouping.priorityReason(Priority.HIGH)
        assertTrue(text.contains("Prioridad alta"))
        assertTrue(!text.contains("0.35"))
    }
}
