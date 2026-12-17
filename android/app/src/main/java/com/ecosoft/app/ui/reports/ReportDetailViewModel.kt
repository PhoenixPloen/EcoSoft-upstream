package com.ecosoft.app.ui.reports

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.domain.map.ReportGrouping
import com.ecosoft.app.domain.model.ReportDetail
import com.ecosoft.app.domain.model.ReportCategory
import com.ecosoft.app.domain.repository.CatalogRepository
import com.ecosoft.app.domain.repository.ReportsQueryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReportDetailUiState(
    val loading: Boolean = true,
    val detail: ReportDetail? = null,
    val error: String? = null,
    val notFound: Boolean = false,
    val correctionChoices: List<ReportCategory> = emptyList(),
    val loadingChoices: Boolean = false,
    val choicesError: String? = null,
    val savingCategory: Boolean = false,
    val correctionMessage: String? = null,
) {
    val priorityReason: String
        get() = detail?.let { ReportGrouping.priorityReason(it.priority) }.orEmpty()
}

@HiltViewModel
class ReportDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ReportsQueryRepository,
    private val catalog: CatalogRepository,
) : ViewModel() {

    private val reportId: String = savedStateHandle["reportId"] ?: ""
    private val _state = MutableStateFlow(ReportDetailUiState())
    val state: StateFlow<ReportDetailUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun retry() {
        _state.update { it.copy(loading = true, error = null, notFound = false) }
        load()
    }

    fun loadCorrectionChoices() {
        if (_state.value.loadingChoices) return
        _state.update { it.copy(loadingChoices = true, choicesError = null) }
        viewModelScope.launch {
            try {
                val categories = catalog.load().categories
                _state.update { it.copy(loadingChoices = false, correctionChoices = categories) }
            } catch (_: DomainError) {
                _state.update {
                    it.copy(loadingChoices = false, choicesError = "No pudimos cargar los tipos de residuo.")
                }
            }
        }
    }

    fun correctCategory(categoryId: Int, expectedCategoryId: Int) {
        val state = _state.value
        if (state.detail?.canEditCategory != true || state.savingCategory || categoryId == expectedCategoryId) return
        _state.update { it.copy(savingCategory = true, correctionMessage = null) }
        viewModelScope.launch {
            try {
                val updated = repository.correctCategory(reportId, categoryId, expectedCategoryId)
                _state.update {
                    it.copy(
                        detail = updated,
                        savingCategory = false,
                        correctionMessage = "Tipo de residuo corregido. La prioridad se actualizó.",
                    )
                }
            } catch (error: DomainError) {
                val conflict = (error as? DomainError.Api)?.code in setOf("STATUS_CONFLICT", "CATEGORY_CONFLICT")
                if (conflict) load()
                _state.update {
                    it.copy(
                        savingCategory = false,
                        correctionMessage = when {
                            conflict -> "Este reporte cambió. Revisa el estado o la categoría actual."
                            error == DomainError.Network -> "Sin conexión. Vuelve a intentarlo para guardar la corrección."
                            else -> "No pudimos corregir la categoría. Inténtalo de nuevo."
                        },
                    )
                }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            try {
                val detail = repository.detail(reportId)
                _state.update { it.copy(loading = false, detail = detail, error = null) }
            } catch (error: DomainError) {
                val notFound = error is DomainError.Api && error.code == "REPORT_NOT_FOUND"
                _state.update {
                    it.copy(
                        loading = false,
                        notFound = notFound,
                        error = if (notFound) {
                            "Este reporte ya no está disponible"
                        } else {
                            "No pudimos cargar el reporte. Inténtalo de nuevo."
                        },
                    )
                }
            }
        }
    }
}
