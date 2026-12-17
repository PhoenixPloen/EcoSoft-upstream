package com.ecosoft.app.ui.reports

import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.domain.model.CategoryRef
import com.ecosoft.app.domain.model.GeoPoint
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportDetail
import com.ecosoft.app.domain.model.ReportPage
import com.ecosoft.app.domain.model.ReportQueryResult
import com.ecosoft.app.domain.model.ReportStatus
import com.ecosoft.app.domain.model.ReportSummary
import com.ecosoft.app.domain.model.Severity
import com.ecosoft.app.domain.model.StreamInfo
import com.ecosoft.app.domain.repository.ReportsQueryRepository
import com.ecosoft.app.domain.repository.Catalog
import com.ecosoft.app.domain.repository.CatalogRepository
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReportsViewModelsTest {

    private val dispatcher = StandardTestDispatcher()

    private fun summary(id: String, epoch: Long = 1_760_000_000_000) = ReportSummary(
        id = id,
        thumbUrl = null,
        category = CategoryRef(1, "papel", "Papel", "description", StreamInfo("aprovechable", "Aprovechables", "verde", "stream-green")),
        priority = Priority.LOW,
        priorityScore = 5.0,
        status = ReportStatus.PENDING,
        location = GeoPoint(1.0, 2.0, null, 0),
        capturedAtEpochMs = epoch,
        activeCount = 1,
        distanceToNearestZoneM = null,
    )

    private class FakeRepo(
        var pages: MutableList<ReportPage> = mutableListOf(),
        var detailResult: ReportDetail? = null,
        var failure: DomainError? = null,
    ) : ReportsQueryRepository {
        var myReportsCalls = 0
        override suspend fun mapReports(bbox: String, priorities: Set<Priority>, pageSize: Int) =
            ReportQueryResult(emptyList(), 0, false)
        override suspend fun myReports(page: Int, pageSize: Int): ReportPage {
            myReportsCalls++
            failure?.let { throw it }
            return pages.getOrElse(page - 1) { ReportPage(emptyList(), page, pageSize, 0) }
        }
        override suspend fun detail(reportId: String): ReportDetail {
            failure?.let { throw it }
            return detailResult ?: throw DomainError.Api("REPORT_NOT_FOUND", "no existe")
        }
        override fun mediaUrl(path: String?): String? = path
        override suspend fun correctCategory(reportId: String, categoryId: Int, expectedCategoryId: Int): ReportDetail =
            error("Unexpected correction")
    }

    private object EmptyDrafts : com.ecosoft.app.domain.repository.DraftRepository {
        override suspend fun save(draft: com.ecosoft.app.domain.model.ReportDraft) = Unit
        override suspend fun find(clientUuid: String): com.ecosoft.app.domain.model.ReportDraft? = null
        override suspend fun latestDraft(): com.ecosoft.app.domain.model.ReportDraft? = null
        override suspend fun updateStatus(
            clientUuid: String,
            status: com.ecosoft.app.domain.model.DraftStatus,
            serverReportId: String?,
            error: String?,
            errorCode: String?,
            attempts: Int,
            nextAttemptAtEpochMs: Long?,
        ) = Unit
        override fun observeQueue() = kotlinx.coroutines.flow.flowOf(emptyList<com.ecosoft.app.domain.model.ReportDraft>())
        override fun observePendingCount() = kotlinx.coroutines.flow.flowOf(0)
        override suspend fun dueForSync(now: Long, limit: Int, maxAttempts: Int) =
            emptyList<com.ecosoft.app.domain.model.ReportDraft>()
        override suspend fun syncedOlderThan(before: Long) =
            emptyList<com.ecosoft.app.domain.model.ReportDraft>()
        override suspend fun resetForRetry(clientUuid: String) = Unit
        override suspend fun delete(clientUuid: String) = Unit
        override suspend fun all() = emptyList<com.ecosoft.app.domain.model.ReportDraft>()
        override suspend fun pendingCount(): Int = 0
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `my reports paginates without duplicates and groups by month`() {
        val repo = FakeRepo(
            pages = mutableListOf(
                ReportPage(listOf(summary("a"), summary("b")), 1, 20, 3),
                ReportPage(listOf(summary("b"), summary("c")), 2, 20, 3),
            ),
        )
        val vm = MyReportsViewModel(repo, EmptyDrafts)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, vm.state.value.reports.size)
        assertEquals(1, vm.state.value.groups.size)
        vm.loadMore()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(3, vm.state.value.reports.size)
        assertTrue(vm.state.value.endReached)
    }

    @Test
    fun `refresh reloads the first page without clearing the list`() {
        val repo = FakeRepo(
            pages = mutableListOf(ReportPage(listOf(summary("a")), 1, 20, 1)),
        )
        val vm = MyReportsViewModel(repo, EmptyDrafts)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(ReportStatus.PENDING, vm.state.value.reports.single().status)

        repo.pages = mutableListOf(
            ReportPage(listOf(summary("a").copy(status = ReportStatus.RESOLVED)), 1, 20, 1),
        )
        vm.refresh()
        assertTrue(vm.state.value.refreshing)
        assertEquals(1, vm.state.value.reports.size)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(ReportStatus.RESOLVED, vm.state.value.reports.single().status)
        assertTrue(!vm.state.value.refreshing)
    }

    @Test
    fun `on resumed skips the first resume and refreshes afterwards`() {
        val repo = FakeRepo(pages = mutableListOf(ReportPage(listOf(summary("a")), 1, 20, 1)))
        val vm = MyReportsViewModel(repo, EmptyDrafts)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, repo.myReportsCalls)

        vm.onResumed()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, repo.myReportsCalls)

        repo.pages = mutableListOf(
            ReportPage(listOf(summary("a").copy(status = ReportStatus.IN_ATTENTION)), 1, 20, 1),
        )
        vm.onResumed()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, repo.myReportsCalls)
        assertEquals(ReportStatus.IN_ATTENTION, vm.state.value.reports.single().status)
    }

    @Test
    fun `my reports error is retryable`() {
        val repo = FakeRepo(failure = DomainError.Network)
        val vm = MyReportsViewModel(repo, EmptyDrafts)
        dispatcher.scheduler.advanceUntilIdle()
        assertTrue(vm.state.value.error!!.contains("Sin conexión"))
        repo.failure = null
        repo.pages = mutableListOf(ReportPage(listOf(summary("a")), 1, 20, 1))
        vm.retry()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, vm.state.value.reports.size)
    }

    @Test
    fun `detail 404 shows the unavailable message`() {
        val repo = FakeRepo(failure = DomainError.Api("REPORT_NOT_FOUND", "no existe"))
        val vm = ReportDetailViewModel(SavedStateHandle(mapOf("reportId" to "r1")), repo, EmptyCatalog)
        dispatcher.scheduler.advanceUntilIdle()
        assertTrue(vm.state.value.notFound)
        assertEquals("Este reporte ya no está disponible", vm.state.value.error)
    }

    @Test
    fun `detail success exposes the server priority reason`() {
        val repo = FakeRepo(
            detailResult = ReportDetail(
                id = "r1",
                category = CategoryRef(1, "peligrosos", "Residuos peligrosos", "warning", StreamInfo("peligroso", "Peligrosos", "rojo", "stream-red")),
                imageUrl = null,
                thumbUrl = null,
                location = GeoPoint(4.7, -74.0, 5f, 0),
                capturedAtEpochMs = 1_760_000_000_000,
                createdAtEpochMs = 1_760_000_000_000,
                severity = Severity.HIGH,
                status = ReportStatus.PENDING,
                priority = Priority.HIGH,
                priorityScore = 81.0,
                activeCount = 3,
                clusterRadiusM = 75,
                aiLabels = emptyList(),
                aiSuggested = false,
                notes = "Frente al parque",
                timeline = emptyList(),
            ),
        )
        val vm = ReportDetailViewModel(SavedStateHandle(mapOf("reportId" to "r1")), repo, EmptyCatalog)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("r1", vm.state.value.detail?.id)
        assertTrue(vm.state.value.priorityReason.contains("Prioridad alta"))
    }
}

private object EmptyCatalog : CatalogRepository {
    override suspend fun load() = Catalog(emptyList(), emptyList(), false)
}
