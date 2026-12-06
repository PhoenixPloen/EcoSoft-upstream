package com.ecosoft.app.data.notifications

import com.ecosoft.app.core.network.NotificationsApi
import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.core.network.dto.DeviceRegistrationRequest
import com.ecosoft.app.core.network.dto.NotificationPageDto
import com.ecosoft.app.data.auth.AuthRepositoryImpl
import com.ecosoft.app.domain.model.AppNotification
import com.ecosoft.app.domain.model.NotificationPage
import com.ecosoft.app.domain.repository.NotificationsRepository
import java.io.IOException
import java.time.Instant
import java.time.format.DateTimeParseException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationsRepositoryImpl @Inject constructor(
    private val api: NotificationsApi,
) : NotificationsRepository {

    override suspend fun list(page: Int, pageSize: Int): NotificationPage = withErrorMapping {
        val body = requireBody(api.list(page = page, pageSize = pageSize))
        body.toDomain()
    }

    override suspend fun markRead(notificationId: String) = withErrorMapping {
        val response = api.markRead(notificationId)
        if (!response.isSuccessful) {
            throw AuthRepositoryImpl.toDomainError(response)
        }
    }

    override suspend fun markAllRead() = withErrorMapping {
        val response = api.markAllRead()
        if (!response.isSuccessful) {
            throw AuthRepositoryImpl.toDomainError(response)
        }
    }

    override suspend fun unreadCount(): Int = withErrorMapping {
        requireBody(api.unreadCount()).count
    }

    override suspend fun registerDevice(fcmToken: String) = withErrorMapping {
        val response = api.registerDevice(DeviceRegistrationRequest(fcmToken = fcmToken))
        if (!response.isSuccessful) {
            throw AuthRepositoryImpl.toDomainError(response)
        }
    }

    override suspend fun deleteDevice(fcmToken: String) = withErrorMapping {
        val response = api.deleteDevice(fcmToken)
        if (!response.isSuccessful && response.code() != 404) {
            throw AuthRepositoryImpl.toDomainError(response)
        }
    }
}

internal fun NotificationPageDto.toDomain(): NotificationPage = NotificationPage(
    items = items.mapNotNull { item ->
        val createdAt = parseInstant(item.createdAt) ?: return@mapNotNull null
        AppNotification(
            id = item.id,
            title = item.title,
            body = item.body,
            reportId = item.reportId,
            readAt = item.readAt?.let(::parseInstant),
            createdAt = createdAt,
        )
    },
    page = page,
    pageSize = pageSize,
    total = total,
    unreadCount = unreadCount,
)

private fun parseInstant(value: String): Instant? = try {
    Instant.parse(value)
} catch (_: DateTimeParseException) {
    null
}

private fun <T : Any> requireBody(response: retrofit2.Response<T>): T {
    if (!response.isSuccessful) throw AuthRepositoryImpl.toDomainError(response)
    return response.body() ?: throw DomainError.Server(response.code(), "Respuesta vacía")
}

private suspend fun <T : Any> withErrorMapping(block: suspend () -> T): T =
    runCatching { block() }.getOrElse { error ->
        throw when (error) {
            is DomainError -> error
            is IOException -> DomainError.Network
            else -> DomainError.Unexpected(error)
        }
    }
