package com.ecosoft.app.domain.sync

import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.domain.model.CreatedReport
import com.ecosoft.app.domain.model.DetectedLabel
import com.ecosoft.app.domain.model.DraftStatus
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportDraft
import com.ecosoft.app.domain.model.ReportStatus
import com.ecosoft.app.domain.model.Severity
import com.ecosoft.app.domain.repository.DraftRepository
import com.ecosoft.app.domain.repository.ReportRepository
import com.ecosoft.app.domain.repository.SubmitOutcome
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SyncReportUseCaseTest {

    private class FakeDrafts : DraftRepository {
        data class Update(
            val status: DraftStatus,
            val errorCode: String?,
            val attempts: Int,
            val nextAttemptAt: Long?,
            val serverId: String?,
        )

        val updates = mutableListOf<Update>()

        override suspend fun save(draft: ReportDraft) = Unit
        override suspend fun find(clientUuid: String): ReportDraft? = null
        override suspend fun latestDraft(): ReportDraft? = null
        override suspend fun updateStatus(
            clientUuid: String,
            status: DraftStatus,
            serverReportId: String?,
            error: String?,
            errorCode: String?,
            attempts: Int,
            nextAttemptAtEpochMs: Long?,
        ) {
            updates += Update(status, errorCode, attempts, nextAttemptAtEpochMs, serverReportId)
        }
        override fun observeQueue(): Flow<List<ReportDraft>> = flowOf(emptyList())
        override fun observePendingCount(): Flow<Int> = flowOf(0)
        override suspend fun dueForSync(now: Long, limit: Int, maxAttempts: Int) = emptyList<ReportDraft>()
        override suspend fun syncedOlderThan(before: Long) = emptyList<ReportDraft>()
        override suspend fun resetForRetry(clientUuid: String) = Unit
        override suspend fun delete(clientUuid: String) = Unit
        override suspend fun all() = emptyList<ReportDraft>()
        override suspend fun pendingCount(): Int = 0
    }

    private class FakeReports(var outcome: SubmitOutcome) : ReportRepository {
        var submissions = 0
        override suspend fun submit(draft: ReportDraft): SubmitOutcome {
            submissions += 1
            return outcome
        }
    }

    private lateinit var image: File
    private lateinit var thumb: File
    private lateinit var drafts: FakeDrafts

    private val created = SubmitOutcome.Created(
        CreatedReport(
            id = "server-1",
            status = ReportStatus.PENDING,
            priorityLevel = Priority.HIGH,
            priorityScore = 81.0,
            categoryName = "Residuos peligrosos",
            categorySlug = "peligrosos",
            streamCode = "peligroso",
            imageUrl = null,
        ),
    )

    private fun draft(attempts: Int = 0) = ReportDraft(
        clientUuid = "c1",
        imagePath = image.absolutePath,
        thumbPath = thumb.absolutePath,
        imageWidth = 1600,
        imageHeight = 1067,
        imageBytes = image.length(),
        latitude = 4.711,
        longitude = -74.0721,
        accuracyM = 8f,
        capturedAtEpochMs = 1_760_000_000_000,
        categoryId = 1,
        categorySlug = "peligrosos",
        severity = Severity.HIGH,
        notes = "",
        aiLabels = emptyList<DetectedLabel>(),
        aiSuggested = false,
        status = DraftStatus.QUEUED,
        attempts = attempts,
        userId = "u1",
    )

    @Before
    fun setUp() {
        image = File.createTempFile("sync", ".jpg").apply { writeText("jpeg") }
        thumb = File.createTempFile("sync", "_thumb.jpg").apply { writeText("thumb") }
        drafts = FakeDrafts()
    }

    @After
    fun tearDown() {
        image.delete()
        thumb.delete()
    }

    @Test
    fun `success marks synced, stores server id and deletes local files`() = runTest {
        val useCase = SyncReportUseCase(drafts, FakeReports(created))
        val outcome = useCase.sync(draft())
        assertEquals(DraftStatus.SYNCED, outcome.status)
        assertEquals("server-1", drafts.updates.last().serverId)
        assertFalse(image.exists())
        assertFalse(thumb.exists())
    }

    @Test
    fun `network failure becomes retryable with backoff`() = runTest {
        val useCase = SyncReportUseCase(drafts, FakeReports(SubmitOutcome.Queued("sin red")))
        useCase.nowProvider = { 1_000L }
        val outcome = useCase.sync(draft(attempts = 0))
        assertEquals(DraftStatus.RETRYABLE, outcome.status)
        val update = drafts.updates.last()
        assertEquals(1, update.attempts)
        assertEquals(1_000L + 30_000L, update.nextAttemptAt)
        assertFalse(outcome.exhausted)
    }

    @Test
    fun `fifth failure exhausts automatic retries but keeps files`() = runTest {
        val useCase = SyncReportUseCase(drafts, FakeReports(SubmitOutcome.Queued("5xx")))
        val outcome = useCase.sync(draft(attempts = 4))
        assertEquals(DraftStatus.RETRYABLE, outcome.status)
        assertTrue(outcome.exhausted)
        assertNull(drafts.updates.last().nextAttemptAt)
        assertTrue(image.exists())
    }

    @Test
    fun `validation error goes to needs review and keeps the photo`() = runTest {
        val useCase = SyncReportUseCase(drafts, FakeReports(SubmitOutcome.NeedsReview("categoría inválida")))
        val outcome = useCase.sync(draft())
        assertEquals(DraftStatus.NEEDS_REVIEW, outcome.status)
        assertEquals("VALIDATION", outcome.errorCode)
        assertTrue(image.exists())
    }

    @Test
    fun `auth required pauses the queue`() = runTest {
        val useCase = SyncReportUseCase(drafts, FakeReports(SubmitOutcome.AuthRequired("sesión expirada")))
        val outcome = useCase.sync(draft())
        assertEquals(DraftStatus.RETRYABLE, outcome.status)
        assertEquals("AUTH_REQUIRED", outcome.errorCode)
        assertNull(drafts.updates.last().nextAttemptAt)
        assertTrue(image.exists())
    }

    @Test
    fun `missing file goes to review without calling the api`() = runTest {
        val reports = FakeReports(created)
        val useCase = SyncReportUseCase(drafts, reports)
        image.delete()
        val outcome = useCase.sync(draft())
        assertEquals(DraftStatus.NEEDS_REVIEW, outcome.status)
        assertEquals("FILE_MISSING", outcome.errorCode)
        assertEquals(0, reports.submissions)
    }

    @Test
    fun `backoff grows exponentially and caps at 30 minutes`() {
        assertEquals(30_000L, SyncReportUseCase.backoffMs(1))
        assertEquals(60_000L, SyncReportUseCase.backoffMs(2))
        assertEquals(120_000L, SyncReportUseCase.backoffMs(3))
        assertEquals(30 * 60_000L, SyncReportUseCase.backoffMs(10))
    }
}
