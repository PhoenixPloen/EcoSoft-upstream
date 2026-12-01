package com.ecosoft.app.core.network

import com.ecosoft.app.core.session.SessionManager
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.Interceptor
import okhttp3.Response

/** Header that marks a request as auth-internal (never retried, never enriched). */
const val HEADER_SKIP_AUTH = "X-EcoSkip-Auth"

/** Adds `Authorization: Bearer` when an access token is in memory. */
@Singleton
class AuthInterceptor @Inject constructor(
    private val sessionManager: SessionManager,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val token = sessionManager.accessTokenOrNull
        val authorized = if (token != null && request.header(HEADER_SKIP_AUTH) == null) {
            request.newBuilder().header("Authorization", "Bearer $token").build()
        } else {
            request
        }
        return chain.proceed(authorized)
    }
}
