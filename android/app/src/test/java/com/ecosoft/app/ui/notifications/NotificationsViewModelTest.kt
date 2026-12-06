package com.ecosoft.app.ui.notifications

import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.domain.model.AppNotification
import com.ecosoft.app.domain.model.NotificationPage
import com.ecosoft.app.domain.repository.NotificationsRepository
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private fun notification(id: String, unread: Boolean) = AppNotification(
    id = id,
    title = "Tu reporte está en atención",
    body = "Tu reporte de Escombros pasó a En atención.",
    reportId = id,
    readAt = if (unread) null else Instant.parse("2026-12-01T10:00:00Z"),
    createdAt = Instant.parse("2026-12-01T09:00:00Z"),
)

private class FakeNotificationsRepository : NotificationsRepository {
    val readIds = mutableListOf<String>()
    var allRead = false
    var pageForCall = 1
    var unread = 3
    var failMarkRead = false

    override suspend fun list(page: Int, pageSize: Int): NotificationPage {
        pageForCall = page
        val items = if (page == 1) {
            listOf(notification("n1", unread = true), notification("n2", unread = false))
        } else {
            listOf(notification("n3", unread = true))
        }
        return NotificationPage(
            items = items,
            page = page,
            pageSize = pageSize,
            total = 3,
            unreadCount = unread,
        )
    }

    override suspend fun markRead(notificationId: String) {
        if (failMarkRead) throw DomainError.Api("SERVER", "fallo")
        readIds += notificationId
        unread -= 1
    }

    override suspend fun markAllRead() {
        allRead = true
        unread = 0
    }

    override suspend fun unreadCount(): Int = unread

    override suspend fun registerDevice(fcmToken: String) = Unit

    override suspend fun deleteDevice(fcmToken: String) = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun advance() = dispatcher.scheduler.advanceUntilIdle()

    @Test
    fun `refresh loads first page with unread count`() {
        val viewModel = NotificationsViewModel(FakeNotificationsRepository())
        advance()

        val state = viewModel.state.value
        assertEquals(2, state.items.size)
        assertEquals(3, state.unreadCount)
        assertFalse(state.endReached)
    }

    @Test
    fun `loadMore appends and reaches the end`() {
        val repository = FakeNotificationsRepository()
        val viewModel = NotificationsViewModel(repository)
        advance()

        viewModel.loadMore()
        advance()

        val state = viewModel.state.value
        assertEquals(3, state.items.size)
        assertTrue(state.endReached)
        assertEquals(2, repository.pageForCall)
    }

    @Test
    fun `markRead is optimistic and calls the API`() {
        val repository = FakeNotificationsRepository()
        val viewModel = NotificationsViewModel(repository)
        advance()
        val before = viewModel.state.value.unreadCount

        viewModel.markRead("n1")
        advance()

        assertEquals(listOf("n1"), repository.readIds)
        assertEquals(before - 1, viewModel.state.value.unreadCount)
        assertFalse(viewModel.state.value.items.first { it.id == "n1" }.isUnread)
    }

    @Test
    fun `markRead rolls back and surfaces the error when the API fails`() {
        val repository = FakeNotificationsRepository().apply { failMarkRead = true }
        val viewModel = NotificationsViewModel(repository)
        advance()
        val before = viewModel.state.value.unreadCount

        viewModel.markRead("n1")
        advance()

        assertEquals(before, viewModel.state.value.unreadCount)
        assertTrue(viewModel.state.value.items.first { it.id == "n1" }.isUnread)
        assertEquals("fallo", viewModel.state.value.error)
    }

    @Test
    fun `markAllRead clears every unread and the badge`() {
        val repository = FakeNotificationsRepository()
        val viewModel = NotificationsViewModel(repository)
        advance()

        viewModel.markAllRead()
        advance()

        assertTrue(repository.allRead)
        assertEquals(0, viewModel.state.value.unreadCount)
        assertTrue(viewModel.state.value.items.none(AppNotification::isUnread))
    }

    @Test
    fun `a network failure surfaces a friendly message`() {
        val repository = FakeNotificationsRepository()
        val failing = object : NotificationsRepository by repository {
            override suspend fun markAllRead() {
                throw DomainError.Network
            }
        }
        val viewModel = NotificationsViewModel(failing)
        advance()

        viewModel.markAllRead()
        advance()

        assertEquals(
            "Sin conexión. Revisa tu red e inténtalo de nuevo.",
            viewModel.state.value.error,
        )
    }
}
