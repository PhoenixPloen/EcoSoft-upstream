package com.ecosoft.app.ui.reports

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.domain.map.ReportGrouping
import com.ecosoft.app.domain.model.ReportDetail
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
) {
    val priorityReason: String
        get() = detail?.let { ReportGrouping.priorityReason(it.priority) }.orEmpty()
}

@HiltViewModel
class ReportDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ReportsQueryRepository,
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
