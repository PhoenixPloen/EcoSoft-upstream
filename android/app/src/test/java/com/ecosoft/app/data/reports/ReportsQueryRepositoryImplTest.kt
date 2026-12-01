package com.ecosoft.app.data.reports

import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.core.network.ReportApi
import com.ecosoft.app.domain.model.Priority
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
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

class ReportsQueryRepositoryImplTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: ReportsQueryRepositoryImpl

    private val summaryJson = """
        {"items":[{
          "id":"r-1","thumbUrl":"/v1/media/reports/u1/foto_thumb.jpg",
          "category":{"id":1,"slug":"peligrosos","name":"Residuos peligrosos","iconKey":"warning",
            "stream":{"code":"peligroso","name":"Peligrosos","color":"rojo","colorToken":"stream-red"}},
          "priority":{"score":81.0,"level":"alta","breakdown":{}},
          "status":"pendiente",
          "location":{"latitude":4.711,"longitude":-74.0721,"accuracyM":8.5},
          "capturedAt":"2026-11-29T20:58:00Z",
          "recurrence":{"clusterId":"c1","activeCount":3,"windowDays":30},
          "distanceToNearestZoneM":200
        }],"page":1,"pageSize":20,"total":1}
    """.trimIndent()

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
        repository = ReportsQueryRepositoryImpl(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `mine parses summaries and absolute media urls`() = runTest {
        server.enqueue(MockResponse().setBody(summaryJson).setHeader("Content-Type", "application/json"))
        val page = repository.myReports(page = 1)
        assertEquals(1, page.total)
        val report = page.items.single()
        assertEquals(Priority.HIGH, report.priority)
        assertEquals(3, report.activeCount)
        assertEquals(200.0, report.distanceToNearestZoneM!!, 0.001)
        assertTrue(report.thumbUrl!!.endsWith("/v1/media/reports/u1/foto_thumb.jpg"))
        assertTrue(report.thumbUrl!!.startsWith("http"))
        assertEquals("/v1/reports/mine?page=1&pageSize=20", server.takeRequest().path)
    }

    @Test
    fun `map query sends bbox, priority filter and walks pages within the api cap`() = runTest {
        server.enqueue(MockResponse().setBody(summaryJson).setHeader("Content-Type", "application/json"))
        val result = repository.mapReports("-74.08,4.70,-74.06,4.72", setOf(Priority.HIGH))
        assertEquals(1, result.reports.size)
        assertTrue(!result.tooMany)
        val request = server.takeRequest()
        val decoded = java.net.URLDecoder.decode(request.path.orEmpty(), "UTF-8")
        assertTrue(decoded.contains("bbox=-74.08,4.70,-74.06,4.72"))
        assertTrue(decoded.contains("priority=alta"))
        assertTrue(decoded.contains("pageSize=100"))
        assertTrue(decoded.contains("page=1"))
    }

    @Test
    fun `too many results sets the flag and stops after five pages`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = MockResponse()
                .setBody(summaryJson.replace("\"total\":1", "\"total\":900"))
                .setHeader("Content-Type", "application/json")
        }
        val result = repository.mapReports("0,0,1,1", emptySet())
        assertTrue(result.tooMany)
        var calls = 0
        while (server.requestCount > calls) {
            calls += 1
            server.takeRequest()
        }
        assertEquals(5, calls)
    }

    @Test
    fun `detail parses timeline, notes and ai labels`() = runTest {
        server.enqueue(
            MockResponse()
                .setBody(
                    """
                    {"id":"r-1",
                     "category":{"id":1,"slug":"peligrosos","name":"Residuos peligrosos","iconKey":"warning",
                       "stream":{"code":"peligroso","name":"Peligrosos","color":"rojo","colorToken":"stream-red"}},
                     "imageUrl":"/v1/media/reports/u1/foto.jpg",
                     "location":{"latitude":4.711,"longitude":-74.0721,"accuracyM":8.5},
                     "capturedAt":"2026-11-29T20:58:00Z","severity":3,"status":"en_atencion",
                     "priority":{"score":81,"level":"alta","appliedFloor":false},
                     "recurrence":{"clusterId":"c1","activeCount":3},
                     "aiLabels":[{"text":"Debris","confidence":0.87}],
                     "notes":"Frente al parque",
                     "statusHistory":[
                       {"toStatus":"pendiente","createdAt":"2026-11-29T21:00:00Z"},
                       {"toStatus":"en_atencion","note":"Brigada asignada","createdAt":"2026-11-29T22:00:00Z"}
                     ]}
                    """.trimIndent(),
                )
                .setHeader("Content-Type", "application/json"),
        )
        val detail = repository.detail("r-1")
        assertEquals("Frente al parque", detail.notes)
        assertEquals(2, detail.timeline.size)
        assertEquals(com.ecosoft.app.domain.model.ReportStatus.IN_ATTENTION, detail.timeline.last().toStatus)
        assertEquals("Brigada asignada", detail.timeline.last().note)
        assertEquals(3, detail.activeCount)
        assertEquals(com.ecosoft.app.domain.model.Severity.HIGH, detail.severity)
    }

    @Test
    fun `detail 404 becomes the not found problem`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(404)
                .setHeader("Content-Type", "application/problem+json")
                .setBody("""{"code":"REPORT_NOT_FOUND","status":404,"detail":"no existe"}"""),
        )
        val error = runCatching { repository.detail("missing") }.exceptionOrNull()
        assertEquals("REPORT_NOT_FOUND", (error as DomainError.Api).code)
    }
}
