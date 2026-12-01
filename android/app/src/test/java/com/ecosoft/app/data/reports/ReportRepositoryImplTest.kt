package com.ecosoft.app.data.reports

import com.ecosoft.app.core.network.ReportApi
import com.ecosoft.app.domain.model.DraftStatus
import com.ecosoft.app.domain.model.ReportDraft
import com.ecosoft.app.domain.model.Severity
import com.ecosoft.app.domain.repository.SubmitOutcome
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

class ReportRepositoryImplTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: ReportRepositoryImpl
    private lateinit var imageFile: File

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val json = Json { ignoreUnknownKeys = true }
        val api = Retrofit.Builder()
            .baseUrl(server.url("/v1/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ReportApi::class.java)
        repository = ReportRepositoryImpl(api, OkHttpClient())
        imageFile = File.createTempFile("capture", ".jpg").apply {
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x00))
        }
    }

    @After
    fun tearDown() {
        server.shutdown()
        imageFile.delete()
    }

    private fun draft(clientUuid: String = "8f14e45f-ea2b-4b7e-9c1a-2f3d4e5f6a7b") = ReportDraft(
        clientUuid = clientUuid,
        imagePath = imageFile.absolutePath,
        thumbPath = "/tmp/thumb.jpg",
        imageWidth = 1600,
        imageHeight = 1067,
        imageBytes = imageFile.length(),
        latitude = 4.711,
        longitude = -74.0721,
        accuracyM = 8.5f,
        capturedAtEpochMs = 1_795_976_000_000,
        categoryId = 1,
        categorySlug = "peligrosos",
        severity = Severity.HIGH,
        notes = "Frente al parque",
        aiLabels = listOf(com.ecosoft.app.domain.model.DetectedLabel("Debris", 0.87f)),
        aiSuggested = true,
        status = DraftStatus.DRAFT,
    )

    @Test
    fun `presign, put and create report happy path`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.endsWith("/uploads") -> MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Type", "application/json")
                        .setBody(
                            """
                            {"key":"reports/u1/foto.jpg",
                             "uploadUrl":"${server.url("/storage/reports/u1/foto.jpg")}",
                             "method":"PUT",
                             "headers":{"Content-Type":"image/jpeg"},
                             "expiresAt":"2026-11-29T21:15:00Z"}
                            """.trimIndent(),
                        )
                    path.startsWith("/storage/") -> MockResponse().setResponseCode(200)
                    path.endsWith("/reports") -> MockResponse()
                        .setResponseCode(201)
                        .setHeader("Content-Type", "application/json")
                        .setBody(
                            """
                            {"id":"r-1","status":"pendiente",
                             "category":{"id":1,"slug":"peligrosos","name":"Residuos peligrosos","iconKey":"warning",
                               "stream":{"code":"peligroso","name":"Peligrosos","color":"rojo","colorToken":"stream-red"}},
                             "priority":{"score":81.0,"level":"alta","appliedFloor":false},
                             "imageUrl":"/v1/media/reports/u1/foto.jpg"}
                            """.trimIndent(),
                        )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val outcome = repository.submit(draft())

        assertTrue(outcome is SubmitOutcome.Created)
        val created = (outcome as SubmitOutcome.Created).report
        assertEquals("r-1", created.id)
        assertEquals(com.ecosoft.app.domain.model.Priority.HIGH, created.priorityLevel)
        assertEquals(81.0, created.priorityScore, 0.001)

        val presign = server.takeRequest()
        assertEquals("/v1/uploads", presign.path)
        assertTrue(presign.body.readUtf8().contains("\"contentType\":\"image/jpeg\""))

        val put = server.takeRequest()
        assertEquals("/storage/reports/u1/foto.jpg", put.path)
        assertEquals("PUT", put.method)
        assertEquals("image/jpeg", put.getHeader("Content-Type"))

        val create = server.takeRequest()
        val body = create.body.readUtf8()
        assertTrue(body.contains("\"clientUuid\":\"8f14e45f-ea2b-4b7e-9c1a-2f3d4e5f6a7b\""))
        assertTrue(body.contains("\"categoryId\":1"))
        assertTrue(body.contains("\"severity\":3"))
        assertTrue(body.contains("\"capturedAt\":"))
    }

    @Test
    fun `same clientUuid is reused on retry`() = runTest {
        var reportCalls = 0
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.endsWith("/uploads") -> MockResponse().setResponseCode(200)
                        .setHeader("Content-Type", "application/json")
                        .setBody(
                            """{"key":"reports/u1/foto.jpg","uploadUrl":"${server.url("/storage/x.jpg")}","headers":{}}""",
                        )
                    path.startsWith("/storage/") -> MockResponse().setResponseCode(200)
                    else -> {
                        reportCalls += 1
                        if (reportCalls == 1) {
                            MockResponse().setResponseCode(503)
                        } else {
                            MockResponse().setResponseCode(200)
                                .setHeader("Content-Type", "application/json")
                                .setBody(
                                    """{"id":"r-2","status":"pendiente","category":{"id":1,"slug":"peligrosos","name":"P","iconKey":"x","stream":{"code":"peligroso","name":"P","colorToken":"stream-red"}},"priority":{"score":40,"level":"media"}}""",
                                )
                        }
                    }
                }
            }
        }

        val first = repository.submit(draft("uuid-retry"))
        assertTrue(first is SubmitOutcome.Queued)

        val second = repository.submit(draft("uuid-retry"))
        assertTrue(second is SubmitOutcome.Created)

        server.takeRequest() // presign 1
        server.takeRequest() // put 1
        server.takeRequest() // report 1
        server.takeRequest() // presign 2
        server.takeRequest() // put 2
        val retriedReport = server.takeRequest()
        assertTrue(retriedReport.body.readUtf8().contains("\"clientUuid\":\"uuid-retry\""))
    }

    @Test
    fun `validation errors need review instead of queueing`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.endsWith("/uploads") -> MockResponse().setResponseCode(200)
                        .setHeader("Content-Type", "application/json")
                        .setBody(
                            """{"key":"reports/u1/foto.jpg","uploadUrl":"${server.url("/storage/x.jpg")}","headers":{}}""",
                        )
                    path.startsWith("/storage/") -> MockResponse().setResponseCode(200)
                    else -> MockResponse().setResponseCode(422)
                        .setHeader("Content-Type", "application/problem+json")
                        .setBody(
                            """{"code":"INVALID_IMAGE","status":422,"detail":"La imagen no es válida"}""",
                        )
                }
            }
        }
        val outcome = repository.submit(draft())
        assertTrue(outcome is SubmitOutcome.NeedsReview)
        assertEquals("La imagen no es válida", (outcome as SubmitOutcome.NeedsReview).message)
    }

    @Test
    fun `network failure queues the draft`() = runTest {
        server.shutdown()
        val outcome = repository.submit(draft())
        assertTrue(outcome is SubmitOutcome.Queued)
    }

    @Test
    fun `missing category is rejected before any network call`() = runTest {
        val outcome = repository.submit(draft().copy(categoryId = null))
        assertTrue(outcome is SubmitOutcome.NeedsReview)
        assertEquals(0, server.requestCount)
    }
}
