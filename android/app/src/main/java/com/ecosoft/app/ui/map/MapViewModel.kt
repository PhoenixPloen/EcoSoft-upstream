package com.ecosoft.app.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecosoft.app.BuildConfig
import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.domain.map.MapCluster
import com.ecosoft.app.domain.map.MapViewport
import com.ecosoft.app.domain.map.ReportClustering
import com.ecosoft.app.domain.model.Priority
import com.ecosoft.app.domain.model.ReportSummary
import com.ecosoft.app.domain.repository.ReportsQueryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MapUiState(
    val viewport: MapViewport = MapUiState.defaultViewport(),
    val filters: Set<Priority> = emptySet(),
    val clusters: List<MapCluster> = emptyList(),
    val reports: List<ReportSummary> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val tooMany: Boolean = false,
    val selected: ReportSummary? = null,
    val total: Int = 0,
) {
    companion object {
        fun defaultViewport(): MapViewport {
            val lat = BuildConfig.DEFAULT_MAP_LAT
            val lng = BuildConfig.DEFAULT_MAP_LNG
            val span = 0.02
            return MapViewport(
                north = lat + span,
                south = lat - span,
                east = lng + span,
                west = lng - span,
                zoom = BuildConfig.DEFAULT_MAP_ZOOM,
            )
        }
    }
}

/**
 * Map data (D5-T2): debounced viewport queries, priority filters, in-memory
 * cache per bbox+filter, and grid clustering computed off the render path.
 */
@OptIn(FlowPreview::class)
@HiltViewModel
class MapViewModel @Inject constructor(
    private val repository: ReportsQueryRepository,
    focusHolder: com.ecosoft.app.data.map.MapFocusHolder,
) : ViewModel() {

    private val _state = MutableStateFlow(MapUiState())

    val state: StateFlow<MapUiState> = _state.asStateFlow()

    private val viewportFlow = MutableStateFlow(_state.value.viewport)
    private val filtersFlow = MutableStateFlow<Set<Priority>>(emptySet())
    private val cache = mutableMapOf<String, CachedResult>()

    private data class CachedResult(
        val reports: List<ReportSummary>,
        val total: Int,
        val tooMany: Boolean,
    )

    init {
        focusHolder.consume()?.let { (lat, lng) ->
            val span = 0.004
            val focused = MapViewport(
                north = lat + span,
                south = lat - span,
                east = lng + span,
                west = lng - span,
                zoom = 15.5f,
            )
            _state.value = _state.value.copy(viewport = focused)
            viewportFlow.value = focused
        }
        viewModelScope.launch {
            combine(viewportFlow, filtersFlow) { viewport, filters -> viewport to filters }
                .debounce(DEBOUNCE_MS)
                .distinctUntilChanged()
                .flatMapLatest { (viewport, filters) ->
                    flow { emit(load(viewport, filters)) }
                }
                .collect { result ->
                    when (result) {
                        is LoadResult.Success -> _state.update {
                            it.copy(
                                reports = result.reports,
                                clusters = ReportClustering.cluster(result.reports, it.viewport.zoom),
                                total = result.total,
                                tooMany = result.tooMany,
                                loading = false,
                                error = null,
                            )
                        }
                        is LoadResult.Failure -> _state.update {
                            it.copy(loading = false, error = result.message)
                        }
                        LoadResult.Skipped -> _state.update { it.copy(loading = false) }
                    }
                }
        }
    }

    fun onViewportChanged(viewport: MapViewport) {
        if (!viewport.isValid) return
        val previous = viewportFlow.value
        if (previous.toBbox() == viewport.toBbox() && previous.zoom == viewport.zoom) return
        _state.update { it.copy(viewport = viewport) }
        viewportFlow.value = viewport
    }

    fun togglePriority(priority: Priority) {
        _state.update { current ->
            val next = if (priority in current.filters) {
                current.filters - priority
            } else {
                current.filters + priority
            }
            current.copy(filters = next, selected = null, loading = true)
        }
        filtersFlow.value = _state.value.filters
    }

    fun setPriorityFilter(priority: Priority) {
        val current = _state.value.filters
        val next = if (current == setOf(priority)) emptySet() else setOf(priority)
        _state.update { it.copy(filters = next, selected = null, loading = true) }
        filtersFlow.value = next
    }

    fun clearFilters() {
        _state.update { it.copy(filters = emptySet(), selected = null, loading = true) }
        filtersFlow.value = emptySet()
    }

    fun select(report: ReportSummary?) {
        _state.update { it.copy(selected = report) }
    }

    fun retry() {
        viewportFlow.value = viewportFlow.value
        _state.update { it.copy(loading = true, error = null) }
        reloadNow()
    }

    private fun reloadNow() {
        val viewport = _state.value.viewport
        val filters = _state.value.filters
        cache.remove(cacheKey(viewport, filters))
        viewModelScope.launch {
            when (val result = load(viewport, filters, useCache = false)) {
                is LoadResult.Success -> _state.update {
                    it.copy(
                        reports = result.reports,
                        clusters = ReportClustering.cluster(result.reports, it.viewport.zoom),
                        total = result.total,
                        tooMany = result.tooMany,
                        loading = false,
                        error = null,
                    )
                }
                is LoadResult.Failure -> _state.update { it.copy(loading = false, error = result.message) }
                LoadResult.Skipped -> _state.update { it.copy(loading = false) }
            }
        }
    }

    private sealed interface LoadResult {
        data class Success(
            val reports: List<ReportSummary>,
            val total: Int,
            val tooMany: Boolean,
        ) : LoadResult
        data class Failure(val message: String) : LoadResult
        data object Skipped : LoadResult
    }

    private suspend fun load(
        viewport: MapViewport,
        filters: Set<Priority>,
        useCache: Boolean = true,
    ): LoadResult {
        val bbox = viewport.toBbox() ?: return LoadResult.Skipped
        val key = cacheKey(viewport, filters)
        if (useCache) {
            cache[key]?.let { cached ->
                return LoadResult.Success(cached.reports, cached.total, cached.tooMany)
            }
        }
        _state.update { it.copy(loading = true, error = null) }
        return try {
            val result = repository.mapReports(bbox, filters, MAP_PAGE_SIZE)
            cache[key] = CachedResult(result.reports, result.total, result.tooMany)
            // Keep the cache bounded for long sessions.
            if (cache.size > MAX_CACHE_ENTRIES) cache.remove(cache.keys.first())
            LoadResult.Success(result.reports, result.total, result.tooMany)
        } catch (error: DomainError) {
            val message = when (error) {
                is DomainError.Network, is DomainError.Timeout ->
                    "Sin conexión. No pudimos cargar el mapa."
                is DomainError.Api -> error.detail ?: "No pudimos cargar el mapa"
                else -> "No pudimos cargar el mapa"
            }
            LoadResult.Failure(message)
        }
    }

    private fun cacheKey(viewport: MapViewport, filters: Set<Priority>): String =
        "${viewport.toBbox()}|${filters.map { it.name }.sorted().joinToString(",")}"

    private companion object {
        const val DEBOUNCE_MS = 400L
        const val MAP_PAGE_SIZE = 500
        const val MAX_CACHE_ENTRIES = 24
    }
}
