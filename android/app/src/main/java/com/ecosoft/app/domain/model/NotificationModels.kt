package com.ecosoft.app.domain.model

import java.time.Instant

/** In-app notification for the citizen inbox (D8). */
data class AppNotification(
    val id: String,
    val title: String,
    val body: String,
    val reportId: String?,
    val readAt: Instant?,
    val createdAt: Instant,
) {
    val isUnread: Boolean get() = readAt == null
}

data class NotificationPage(
    val items: List<AppNotification>,
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val unreadCount: Int,
) {
    val endReached: Boolean get() = items.size >= total
}
