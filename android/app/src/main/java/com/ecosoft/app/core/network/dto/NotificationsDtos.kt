package com.ecosoft.app.core.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class DeviceRegistrationRequest(
    val fcmToken: String,
    val platform: String = "android",
)

@Serializable
data class NotificationItemDto(
    val id: String,
    val type: String,
    val title: String,
    val body: String,
    val reportId: String? = null,
    val readAt: String? = null,
    val createdAt: String,
)

@Serializable
data class NotificationPageDto(
    val items: List<NotificationItemDto> = emptyList(),
    val page: Int = 1,
    val pageSize: Int = 20,
    val total: Int = 0,
    val unreadCount: Int = 0,
)

@Serializable
data class UnreadCountDto(val count: Int = 0)
