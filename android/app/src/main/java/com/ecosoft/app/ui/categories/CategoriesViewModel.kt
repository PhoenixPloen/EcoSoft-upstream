package com.ecosoft.app.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.domain.map.ReportGrouping
import com.ecosoft.app.domain.map.StreamSection
import com.ecosoft.app.domain.model.StreamInfo
import com.ecosoft.app.domain.repository.CatalogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CategoriesUiState(
    val loading: Boolean = true,
    val sections: List<StreamSection> = emptyList(),
    val streams: List<StreamInfo> = emptyList(),
    val error: String? = null,
    val fromCache: Boolean = false,
)

/** Catalog screen state; reuses the Room-backed catalog cache from D4. */
@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CategoriesUiState())
    val state: StateFlow<CategoriesUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun retry() {
        _state.update { it.copy(loading = true, error = null) }
        load()
    }

    private fun load() {
        viewModelScope.launch {
            try {
                val catalog = catalogRepository.load()
                val byCode = catalog.streams.associateBy { it.code }
                val sections = ReportGrouping.streamSections(catalog.categories).map { section ->
                    // Categories only carry the short stream ref; use GET /streams
                    // for the description and normative examples.
                    section.copy(stream = byCode[section.stream.code] ?: section.stream)
                }
                if (sections.isEmpty() || catalog.streams.isEmpty()) {
                    _state.update {
                        it.copy(loading = false, error = "El catálogo llegó vacío. Reintenta más tarde.")
                    }
                    return@launch
                }
                _state.update {
                    it.copy(
                        loading = false,
                        sections = sections,
                        streams = catalog.streams,
                        fromCache = catalog.fromCache,
                        error = null,
                    )
                }
            } catch (error: DomainError) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = "No pudimos cargar el catálogo. Revisa tu conexión e inténtalo de nuevo.",
                    )
                }
            }
        }
    }
}
