package com.ecosoft.app.core.network

import com.ecosoft.app.core.session.SessionManager
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.Interceptor
import okhttp3.Response

/** Header that marks a request as auth-internal (never retried, never enriched). */
const val HEADER_SKIP_AUTH = "X-EcoSkip-Auth"
internal data class AuthRequestOwner(val id: String)
data class ExpectedReportOwner(val id: String)
internal class ReportAccountChanged : java.io.IOException("Report account is unavailable")

/** Adds `Authorization: Bearer` when an access token is in memory. */
@Singleton
class AuthInterceptor @Inject constructor(
    private val sessionManager: SessionManager,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.header(HEADER_SKIP_AUTH) != null) return chain.proceed(request)
        val (owner, token) = sessionManager.requestCredentials()
        val expectedOwner = request.tag(ExpectedReportOwner::class.java)
        if (expectedOwner != null && expectedOwner.id != owner) throw ReportAccountChanged()
        val authorized = request.newBuilder()
        owner?.let { authorized.tag(AuthRequestOwner::class.java, AuthRequestOwner(it)) }
        token?.let { authorized.header("Authorization", "Bearer $it") }
        return chain.proceed(authorized.build())
    }
}
