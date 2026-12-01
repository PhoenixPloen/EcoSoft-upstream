package com.ecosoft.app.data.municipal

import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.core.network.MunicipalApi
import com.ecosoft.app.domain.model.MunicipalFilters
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportStatus
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

class MunicipalRepositoryImplTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: MunicipalRepositoryImpl

    private val inboxJson = """
        {"items":[{
          "id":"r-1","thumbUrl":"/v1/media/x_thumb.jpg",
          "category":{"id":1,"slug":"peligrosos","name":"Residuos peligrosos","iconKey":"warning",
            "stream":{"code":"peligroso","name":"Peligrosos","color":"rojo","colorToken":"stream-red"}},
          "priority":{"score":94.0,"level":"alta","appliedFloor":false,
            "breakdown":{"configVersion":2,
              "type":{"categorySlug":"peligrosos","stream":"peligroso","value":100,"weight":0.25},
              "severity":{"value":3,"score":100,"weight":0.35},
              "proximity":{"score":75,"weight":0.25,"zoneId":"z1","zoneName":"Colegio","zoneType":"colegio","distanceM":127},
              "frequency":{"activeReports":6,"score":100,"weight":0.15},
              "total":94,"scoreBeforeFloor":94,"level":"alta","appliedFloor":false}},
          "status":"pendiente",
          "location":{"latitude":4.711,"longitude":-74.0721,"accuracyM":8.5},
          "capturedAt":"2026-11-29T20:58:00Z",
          "recurrence":{"clusterId":"c1","activeCount":6,"windowDays":30},
          "distanceToNearestZoneM":127,
          "nearestZone":{"id":"z1","name":"Colegio","type":"colegio","distanceToEdgeM":127}
        }],
        "counts":{"byPriority":{"alta":5,"media":10,"baja":6},
                  "byStatus":{"pendiente":17,"en_atencion":4,"resuelto":3}},
        "page":1,"pageSize":20,"total":21}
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
            .create(MunicipalApi::class.java)
        repository = MunicipalRepositoryImpl(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `prioritized maps counts, breakdown and nearest zone`() = runTest {
        server.enqueue(MockResponse().setBody(inboxJson).setHeader("Content-Type", "application/json"))
        val page = repository.prioritized(
            MunicipalFilters(
                priorities = setOf(Priority.HIGH),
                statuses = setOf(ReportStatus.PENDING),
                streams = setOf("peligroso"),
                zoneId = "z1",
                fromEpochMs = 1_760_000_000_000,
            ),
            page = 1,
            pageSize = 20,
        )
        val item = page.items.single()
        assertEquals(5, page.counts.high)
        assertEquals(17, page.counts.pending)
        assertEquals("Colegio", item.nearestZone?.name)
        assertEquals(127.0, item.breakdown!!.proximityDistanceM!!, 0.01)
        assertEquals(2, item.breakdown!!.configVersion)

        val request = server.takeRequest()
        val decoded = java.net.URLDecoder.decode(request.path.orEmpty(), "UTF-8")
        assertTrue(decoded.contains("priority=alta"))
        assertTrue(decoded.contains("status=pendiente"))
        assertTrue(decoded.contains("stream=peligroso"))
        assertTrue(decoded.contains("zoneId=z1"))
        assertTrue(decoded.contains("from=2025-10-09T"))
    }

    @Test
    fun `status change sends expectedStatus and returns the timeline`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {"id":"r-1","category":{"id":1,"slug":"peligrosos","name":"Residuos peligrosos","iconKey":"warning",
                   "stream":{"code":"peligroso","name":"Peligrosos","color":"rojo","colorToken":"stream-red"}},
                 "location":{"latitude":4.7,"longitude":-74.0,"accuracyM":5},
                 "capturedAt":"2026-11-29T20:58:00Z","severity":3,"status":"en_atencion",
                 "priority":{"score":94,"level":"alta","appliedFloor":false},
                 "statusHistory":[{"toStatus":"en_atencion","changedBy":"u1","createdAt":"2026-11-29T21:10:00Z"}],
                 "nearestZone":null}
                """.trimIndent(),
            ).setHeader("Content-Type", "application/json"),
        )
        val detail = repository.changeStatus(
            reportId = "r-1",
            status = ReportStatus.IN_ATTENTION,
            expectedStatus = ReportStatus.PENDING,
            note = "Brigada asignada",
        )
        assertEquals(ReportStatus.IN_ATTENTION, detail.status)
        assertEquals("u1", detail.timeline.single().changedBy)

        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("\"expectedStatus\":\"pendiente\""))
        assertTrue(body.contains("\"note\":\"Brigada asignada\""))
    }

    @Test
    fun `stale status surfaces STATUS_CONFLICT`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(409)
                .setHeader("Content-Type", "application/problem+json")
                .setBody("""{"code":"STATUS_CONFLICT","status":409,"detail":"stale"}"""),
        )
        val error = runCatching {
            repository.changeStatus("r-1", ReportStatus.RESOLVED, ReportStatus.PENDING, null)
        }.exceptionOrNull()
        assertEquals("STATUS_CONFLICT", (error as DomainError.Api).code)
    }

    @Test
    fun `zone creation exposes the recompute estimate`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setBody(
                    """
                    {"id":"z2","name":"Humedal","type":"cuerpo_agua",
                     "center":{"latitude":4.71,"longitude":-74.07},
                     "radiusM":150,"weight":1.0,"isActive":true,
                     "recompute":{"queued":true,"estimatedReports":10}}
                    """.trimIndent(),
                )
                .setHeader("Content-Type", "application/json"),
        )
        val mutation = repository.createZone("Humedal", "cuerpo_agua", 4.71, -74.07, 150)
        assertEquals(10, mutation.estimatedReports)
        assertEquals(150, mutation.zone.radiusM)
        assertEquals(1.0, mutation.zone.weight, 0.001)
    }
}
