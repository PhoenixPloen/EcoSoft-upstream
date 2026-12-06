package com.ecosoft.app.domain.repository

import com.ecosoft.app.domain.model.NotificationPage

/**
 * Citizen notification inbox and FCM device registration (D8). Push delivery
 * is best-effort; the inbox is authoritative.
 */
interface NotificationsRepository {
    suspend fun list(page: Int, pageSize: Int = 20): NotificationPage

    suspend fun markRead(notificationId: String)

    suspend fun markAllRead()

    suspend fun unreadCount(): Int

    /** Idempotent upsert; called after login and on FCM token rotation. */
    suspend fun registerDevice(fcmToken: String)

    /** Best-effort deactivation on logout. */
    suspend fun deleteDevice(fcmToken: String)
}
