package com.ecosoft.app.core.network

import com.ecosoft.app.core.network.dto.DeviceRegistrationRequest
import com.ecosoft.app.core.network.dto.NotificationPageDto
import com.ecosoft.app.core.network.dto.UnreadCountDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** D8 notifications: device tokens, in-app inbox and unread count. */
interface NotificationsApi {
    @POST("devices")
    suspend fun registerDevice(@Body body: DeviceRegistrationRequest): Response<Unit>

    @DELETE("devices/{token}")
    suspend fun deleteDevice(@Path("token") token: String): Response<Unit>

    @GET("notifications")
    suspend fun list(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
    ): Response<NotificationPageDto>

    @PATCH("notifications/{id}/read")
    suspend fun markRead(@Path("id") notificationId: String): Response<Unit>

    @POST("notifications/read-all")
    suspend fun markAllRead(): Response<Unit>

    @GET("notifications/unread-count")
    suspend fun unreadCount(): Response<UnreadCountDto>
}
