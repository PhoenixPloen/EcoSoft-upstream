package com.ecosoft.app.ui.categories

import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportCategory
import com.ecosoft.app.domain.model.Severity
import com.ecosoft.app.domain.model.StreamInfo
import com.ecosoft.app.domain.repository.Catalog
import com.ecosoft.app.domain.repository.CatalogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CategoriesViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private fun category(slug: String, stream: String) = ReportCategory(
        id = slug.hashCode(),
        slug = slug,
        name = slug,
        description = "desc",
        examples = listOf("ejemplo"),
        stream = StreamInfo(stream, stream, "color", "stream-green"),
        iconKey = "info",
        defaultSeverity = Severity.LOW,
        typeWeight = 20,
        referencePriority = Priority.LOW,
        handlingNote = null,
    )

    private class FakeCatalog(
        private val catalog: Catalog?,
        private val error: DomainError? = null,
    ) : CatalogRepository {
        override suspend fun load(): Catalog {
            error?.let { throw it }
            return catalog ?: Catalog(emptyList(), emptyList(), false)
        }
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
    fun `sections are grouped in stream order`() {
        val catalog = Catalog(
            categories = listOf(
                category("peligrosos", "peligroso"),
                category("papel", "aprovechable"),
                category("organicos", "organico"),
            ),
            streams = listOf(StreamInfo("aprovechable", "Aprovechables", "verde", "stream-green")),
            fromCache = true,
        )
        val vm = CategoriesViewModel(FakeCatalog(catalog))
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(3, vm.state.value.sections.size)
        assertEquals("aprovechable", vm.state.value.sections.first().stream.code)
        assertTrue(vm.state.value.fromCache)
    }

    @Test
    fun `empty catalog is a data error, not an empty state`() {
        val vm = CategoriesViewModel(FakeCatalog(Catalog(emptyList(), emptyList(), false)))
        dispatcher.scheduler.advanceUntilIdle()
        assertNotNull(vm.state.value.error)
    }

    @Test
    fun `network error offers retry`() {
        val vm = CategoriesViewModel(FakeCatalog(null, DomainError.Network))
        dispatcher.scheduler.advanceUntilIdle()
        assertTrue(vm.state.value.error!!.contains("No pudimos cargar el catálogo"))
    }
}
