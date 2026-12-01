package com.ecosoft.app.core.network

import com.ecosoft.app.core.session.FakeSessionStore
import com.ecosoft.app.core.session.SessionManager
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * End-to-end refresh behaviour over a real OkHttp stack: one stale 401 must
 * trigger exactly one refresh call and a successful retry with the new token.
 */
class TokenAuthenticatorTest {

    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient
    private lateinit var sessionManager: SessionManager

    private val staleAccess = "stale-access"
    private val refreshRaw = "raw-refresh"

    @Before
    fun setUp() = runTest {
        server = MockWebServer()
        sessionManager = SessionManager(FakeSessionStore())
        sessionManager.onSessionPayload(
            accessToken = staleAccess,
            refreshToken = refreshRaw,
            user = com.ecosoft.app.domain.model.User(
                "u1", "ana@example.com", "Ana",
                com.ecosoft.app.domain.model.UserRole.CITIZEN,
            ),
            profileJson = """{"id":"u1","email":"ana@example.com","displayName":"Ana","role":"citizen"}""",
        )
        val baseUrlProvider = object : BaseUrlProvider {
            override fun refreshUrl(): String = server.url("/v1/auth/refresh").toString()
            override fun host(): String = server.hostName
        }
        client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(sessionManager))
            .authenticator(TokenAuthenticator(sessionManager, sessionStoreOf(), baseUrlProvider))
            .build()
    }

    private fun sessionStoreOf() = object : com.ecosoft.app.core.session.SessionStore {
        override suspend fun readRefreshToken(): String? = refreshRaw
        override suspend fun writeRefreshToken(rawToken: String) = Unit
        override suspend fun readCachedProfile(): String? = null
        override suspend fun writeCachedProfile(json: String) = Unit
        override suspend fun clear() = Unit
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `a 401 refreshes once and retries with the new token`() = runTest {
        val refreshedAccess = "fresh-access"
        server.dispatcher = object : Dispatcher() {
            private var refreshCalls = 0
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                val auth = request.getHeader("Authorization").orEmpty()
                return when {
                    path.contains("/auth/refresh") -> {
                        refreshCalls++
                        val body = request.body.readUtf8()
                        if (!body.contains(refreshRaw)) {
                            MockResponse().setResponseCode(401)
                        } else {
                            MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(
                                """
                                {"accessToken":"$refreshedAccess","refreshToken":"rotated",
                                 "expiresIn":900,
                                 "user":{"id":"u1","email":"ana@example.com","displayName":"Ana","role":"citizen"}}
                                """.trimIndent(),
                            )
                        }
                    }
                    else -> {
                        // The first business call arrives with the stale token.
                        if (refreshCalls == 0 && auth == "Bearer $staleAccess") {
                            MockResponse().setResponseCode(401)
                        } else if (auth == "Bearer $refreshedAccess") {
                            MockResponse().setResponseCode(200).setBody("""{"ok":true}""")
                        } else {
                            MockResponse().setResponseCode(401)
                        }
                    }
                }
            }
        }

        val response = client.newCall(
            Request.Builder().url(server.url("/v1/me")).build(),
        ).execute()

        assertEquals(200, response.code)
        assertEquals("fresh-access", sessionManager.accessTokenOrNull)
        assertNotEquals(staleAccess, sessionManager.accessTokenOrNull)
    }

    @Test
    fun `a failing refresh clears the session and lets the 401 through`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return if (path.contains("/auth/refresh")) {
                    MockResponse().setResponseCode(401)
                } else {
                    MockResponse().setResponseCode(401)
                }
            }
        }

        val response = client.newCall(
            Request.Builder().url(server.url("/v1/me")).build(),
        ).execute()

        assertEquals(401, response.code)
        assertNull(sessionManager.accessTokenOrNull)
        assertEquals(
            com.ecosoft.app.domain.model.SessionState.Unauthenticated,
            sessionManager.state.value,
        )
    }
}
