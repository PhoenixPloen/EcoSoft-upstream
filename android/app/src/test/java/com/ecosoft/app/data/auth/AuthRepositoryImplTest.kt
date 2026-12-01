package com.ecosoft.app.data.auth

import com.ecosoft.app.core.network.AuthApi
import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.core.session.FakeSessionStore
import com.ecosoft.app.core.session.SessionManager
import com.ecosoft.app.domain.model.SessionState
import com.ecosoft.app.domain.model.UserRole
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

class AuthRepositoryImplTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: AuthRepositoryImpl
    private lateinit var sessionManager: SessionManager
    private lateinit var store: FakeSessionStore

    private val sessionJson = """
        {
          "accessToken": "access-1",
          "refreshToken": "refresh-1",
          "expiresIn": 900,
          "user": {
            "id": "u1",
            "email": "ana@example.com",
            "displayName": "Ana",
            "role": "citizen",
            "createdAt": "2026-11-29T12:00:00Z"
          }
        }
    """.trimIndent()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        store = FakeSessionStore()
        sessionManager = SessionManager(store)
        val json = Json { ignoreUnknownKeys = true }
        val api = Retrofit.Builder()
            .baseUrl(server.url("/v1/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AuthApi::class.java)
        repository = AuthRepositoryImpl(api, sessionManager)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `login success stores the session and returns the user`() = runTest {
        server.enqueue(MockResponse().setBody(sessionJson))
        val user = repository.login("ANA@example.com", "unaClaveLarga1")
        assertEquals(UserRole.CITIZEN, user.role)
        assertEquals("refresh-1", store.refresh)
        assertTrue(sessionManager.state.value is SessionState.Authenticated)
        assertEquals("access-1", sessionManager.accessTokenOrNull)

        val recorded = server.takeRequest()
        assertEquals("/v1/auth/login", recorded.path)
        val sentBody = recorded.body.readUtf8()
        assertTrue(sentBody.contains("\"email\":\"ANA@example.com\""))
        assertTrue(sentBody.contains("\"password\":\"unaClaveLarga1\""))
    }

    @Test
    fun `invalid credentials map to the stable problem code`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setHeader("Content-Type", "application/problem+json")
                .setBody(
                    """
                    {"type":"https://ecosoft.app/problems/invalid-credentials",
                     "title":"Credenciales inválidas","status":401,
                     "code":"INVALID_CREDENTIALS","detail":"El correo o la contraseña no son correctos.",
                     "traceId":"t1"}
                    """.trimIndent(),
                ),
        )
        val error = runCatching { repository.login("ana@example.com", "wrongpass1") }
            .exceptionOrNull()
        assertTrue(error is DomainError.Api)
        assertEquals("INVALID_CREDENTIALS", (error as DomainError.Api).code)
        // A failed login never creates a session.
        assertEquals(SessionState.Unknown, sessionManager.state.value)
        assertNull(store.refresh)
    }

    @Test
    fun `email taken surfaces as EMAIL_TAKEN`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(409)
                .setHeader("Content-Type", "application/problem+json")
                .setBody(
                    """{"code":"EMAIL_TAKEN","status":409,"detail":"Ya existe una cuenta con este correo."}""",
                ),
        )
        val error = runCatching {
            repository.register("ana@example.com", "unaClaveLarga1", "Ana")
        }.exceptionOrNull()
        assertEquals("EMAIL_TAKEN", (error as DomainError.Api).code)
    }

    @Test
    fun `network failure maps to DomainError Network`() = runTest {
        server.shutdown()
        val error = runCatching { repository.login("ana@example.com", "unaClaveLarga1") }
            .exceptionOrNull()
        assertEquals(DomainError.Network, error)
    }

    @Test
    fun `delete account calls DELETE me and clears the local session`() = runTest {
        server.enqueue(MockResponse().setBody(sessionJson))
        server.enqueue(MockResponse().setResponseCode(204))

        repository.login("ana@example.com", "unaClaveLarga1")
        repository.deleteAccount()

        assertTrue(sessionManager.state.value is SessionState.Unauthenticated)
        assertNull(store.refresh)

        server.takeRequest() // login
        val delete = server.takeRequest()
        assertEquals("DELETE", delete.method)
        assertEquals("/v1/me", delete.path)
    }
}
