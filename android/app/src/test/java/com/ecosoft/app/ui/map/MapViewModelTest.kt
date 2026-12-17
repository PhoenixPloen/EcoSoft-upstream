package com.ecosoft.app.ui.map

import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.data.location.LocationProvider
import com.ecosoft.app.data.map.MapFocusHolder
import com.ecosoft.app.domain.model.CategoryRef
import com.ecosoft.app.domain.model.GeoPoint
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportPage
import com.ecosoft.app.domain.model.ReportQueryResult
import com.ecosoft.app.domain.model.ReportStatus
import com.ecosoft.app.domain.model.ReportSummary
import com.ecosoft.app.domain.model.StreamInfo
import com.ecosoft.app.domain.repository.ReportsQueryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private class FakeReports(
        var result: ReportQueryResult = ReportQueryResult(emptyList(), 0, false),
        var failure: DomainError? = null,
    ) : ReportsQueryRepository {
        var calls = 0
        var lastPriorities: Set<Priority> = emptySet()
        override suspend fun mapReports(bbox: String, priorities: Set<Priority>, pageSize: Int): ReportQueryResult {
            calls += 1
            lastPriorities = priorities
            failure?.let { throw it }
            return result
        }
        override suspend fun myReports(page: Int, pageSize: Int): ReportPage = ReportPage(emptyList(), 1, pageSize, 0)
        override suspend fun detail(reportId: String): com.ecosoft.app.domain.model.ReportDetail =
            throw UnsupportedOperationException()
        override fun mediaUrl(path: String?): String? = path
        override suspend fun correctCategory(reportId: String, categoryId: Int, expectedCategoryId: Int): com.ecosoft.app.domain.model.ReportDetail =
            error("Correction is not used in map tests")
    }

    private class FakeLocation(
        var point: GeoPoint? = GeoPoint(4.65, -74.05, 5f, 0),
    ) : LocationProvider {
        var calls = 0

        override suspend fun current(): GeoPoint? {
            calls += 1
            return point
        }
    }

    private fun summary(id: String, lat: Double, lng: Double, priority: Priority = Priority.HIGH) = ReportSummary(
        id = id,
        thumbUrl = null,
        category = CategoryRef(1, "papel", "Papel", "description", StreamInfo("aprovechable", "Aprovechables", "verde", "stream-green")),
        priority = priority,
        priorityScore = 50.0,
        status = ReportStatus.PENDING,
        location = GeoPoint(lat, lng, 5f, 0),
        capturedAtEpochMs = 1_700_000_000_000,
        activeCount = 1,
        distanceToNearestZoneM = null,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loads clusters after the debounce`() {
        val fake = FakeReports(ReportQueryResult(listOf(summary("a", 4.711, -74.072), summary("b", 4.7111, -74.0721)), 2, false))
        val vm = MapViewModel(fake, MapFocusHolder(), FakeLocation())
        dispatcher.scheduler.advanceTimeBy(600)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, vm.state.value.reports.size)
        assertEquals(1, vm.state.value.clusters.size)
        assertEquals(2, vm.state.value.clusters.first().count)
        assertEquals(2, vm.state.value.total)
    }

    @Test
    fun `too many results flag is exposed`() {
        val fake = FakeReports(ReportQueryResult(listOf(summary("a", 4.711, -74.072)), 900, true))
        val vm = MapViewModel(fake, MapFocusHolder(), FakeLocation())
        dispatcher.scheduler.advanceTimeBy(600)
        dispatcher.scheduler.advanceUntilIdle()
        assertTrue(vm.state.value.tooMany)
    }

    @Test
    fun `priority filter reaches the repository`() {
        val fake = FakeReports()
        val vm = MapViewModel(fake, MapFocusHolder(), FakeLocation())
        dispatcher.scheduler.advanceTimeBy(600)
        dispatcher.scheduler.advanceUntilIdle()
        vm.setPriorityFilter(Priority.MEDIUM)
        dispatcher.scheduler.advanceTimeBy(600)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(setOf(Priority.MEDIUM), fake.lastPriorities)
        assertEquals(setOf(Priority.MEDIUM), vm.state.value.filters)
        vm.clearFilters()
        dispatcher.scheduler.advanceTimeBy(600)
        dispatcher.scheduler.advanceUntilIdle()
        assertTrue(vm.state.value.filters.isEmpty())
    }

    @Test
    fun `network error keeps the map usable and offers retry`() {
        val fake = FakeReports(failure = DomainError.Network)
        val vm = MapViewModel(fake, MapFocusHolder(), FakeLocation())
        dispatcher.scheduler.advanceTimeBy(600)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("Sin conexión. No pudimos cargar el mapa.", vm.state.value.error)
        assertTrue(vm.state.value.clusters.isEmpty())
        fake.failure = null
        fake.result = ReportQueryResult(listOf(summary("a", 4.7, -74.0)), 1, false)
        vm.retry()
        dispatcher.scheduler.advanceUntilIdle()
        assertNull(vm.state.value.error)
        assertEquals(1, vm.state.value.reports.size)
    }

    @Test
    fun `focus holder centers the first viewport`() {
        val holder = MapFocusHolder().apply { set(4.65, -74.05) }
        val vm = MapViewModel(FakeReports(), holder, FakeLocation())
        assertEquals(4.65, (vm.state.value.viewport.north + vm.state.value.viewport.south) / 2, 0.0001)
        assertEquals(15.5f, vm.state.value.viewport.zoom)
    }

    @Test
    fun `center on user moves the viewport and emits a focus request`() {
        val vm = MapViewModel(
            FakeReports(),
            MapFocusHolder(),
            FakeLocation(GeoPoint(10.0, 20.0, 5f, 0)),
        )
        vm.centerOnUser(fromUser = false)
        dispatcher.scheduler.advanceUntilIdle()

        val viewport = vm.state.value.viewport
        assertEquals(10.0, (viewport.north + viewport.south) / 2, 0.0001)
        assertEquals(20.0, (viewport.east + viewport.west) / 2, 0.0001)
        assertEquals(15.5f, viewport.zoom)
        assertEquals(10.0, vm.state.value.focus?.latitude ?: 0.0, 0.0001)
        assertNull(vm.state.value.locationError)

        vm.consumeFocus()
        assertNull(vm.state.value.focus)
    }

    @Test
    fun `automatic centering does not override an explicit report focus`() {
        val holder = MapFocusHolder().apply { set(4.65, -74.05) }
        val vm = MapViewModel(
            FakeReports(),
            holder,
            FakeLocation(GeoPoint(10.0, 20.0, 5f, 0)),
        )
        vm.centerOnUser(fromUser = false)
        dispatcher.scheduler.advanceUntilIdle()

        val viewport = vm.state.value.viewport
        assertEquals(4.65, (viewport.north + viewport.south) / 2, 0.0001)
        assertNull(vm.state.value.focus)
    }

    @Test
    fun `user tap overrides an explicit report focus`() {
        val holder = MapFocusHolder().apply { set(4.65, -74.05) }
        val vm = MapViewModel(
            FakeReports(),
            holder,
            FakeLocation(GeoPoint(10.0, 20.0, 5f, 0)),
        )
        vm.centerOnUser(fromUser = true)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(10.0, vm.state.value.focus?.latitude ?: 0.0, 0.0001)
    }

    @Test
    fun `missing location fix keeps the viewport and reports an error`() {
        val vm = MapViewModel(FakeReports(), MapFocusHolder(), FakeLocation(point = null))
        val before = vm.state.value.viewport
        vm.centerOnUser(fromUser = true)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals("No pudimos obtener tu ubicación. Inténtalo de nuevo.", vm.state.value.locationError)
        assertEquals(before, vm.state.value.viewport)
        assertNull(vm.state.value.focus)
    }
}
