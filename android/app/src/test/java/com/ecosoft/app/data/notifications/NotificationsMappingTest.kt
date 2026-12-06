package com.ecosoft.app.data.notifications

import com.ecosoft.app.core.network.dto.NotificationItemDto
import com.ecosoft.app.core.network.dto.NotificationPageDto
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationsMappingTest {

    @Test
    fun `dto maps to domain with instants and unread state`() {
        val page = NotificationPageDto(
            items = listOf(
                NotificationItemDto(
                    id = "n1",
                    type = "report_status",
                    title = "Tu reporte fue resuelto",
                    body = "Gracias por reportar.",
                    reportId = "r1",
                    readAt = null,
                    createdAt = "2026-12-01T09:00:00Z",
                ),
                NotificationItemDto(
                    id = "n2",
                    type = "report_status",
                    title = "Atendido",
                    body = "En atención",
                    reportId = null,
                    readAt = "2026-12-02T10:00:00Z",
                    createdAt = "2026-12-02T09:00:00Z",
                ),
                // Invalid createdAt is dropped instead of crashing the list.
                NotificationItemDto(
                    id = "n3",
                    type = "report_status",
                    title = "Roto",
                    body = "Roto",
                    reportId = null,
                    readAt = null,
                    createdAt = "not-a-date",
                ),
            ),
            page = 1,
            pageSize = 20,
            total = 3,
            unreadCount = 1,
        )

        val domain = page.toDomain()
        assertEquals(2, domain.items.size)
        assertEquals(1, domain.unreadCount)
        assertTrue(domain.items[0].isUnread)
        assertEquals(Instant.parse("2026-12-01T09:00:00Z"), domain.items[0].createdAt)
        assertEquals("r1", domain.items[0].reportId)
        assertTrue(!domain.items[1].isUnread)
        assertNull(domain.items[1].reportId)
    }
}
