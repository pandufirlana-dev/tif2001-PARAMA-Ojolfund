package com.ojolfund.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ojolfund.app.OjolFundApplication
import com.ojolfund.app.data.PeriodReport
import com.ojolfund.app.data.ReportPeriod
import com.ojolfund.app.data.repository.ApiResult
import com.ojolfund.app.data.repository.ReportRepository
import com.ojolfund.app.data.wibDateParam
import com.ojolfund.app.data.wibDayMillis
import com.ojolfund.app.data.wibMonthMillis
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Keadaan layar Laporan: [period] dan [offset] (0 = periode berjalan) beserta hasil muatnya. */
data class ReportUiState(
    val period: ReportPeriod = ReportPeriod.WEEKLY,
    val offset: Int = 0,
    val loading: Boolean = true,
    val error: String? = null,
    val report: PeriodReport? = null
) {
    val isCurrent: Boolean get() = offset == 0
}

class ReportViewModel(
    private val repository: ReportRepository,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _state = MutableStateFlow(ReportUiState())
    val state: StateFlow<ReportUiState> = _state.asStateFlow()

    private var job: Job? = null

    init {
        load(ReportPeriod.WEEKLY, 0)
    }

    fun selectPeriod(period: ReportPeriod) {
        if (period != _state.value.period) load(period, 0)
    }

    fun previous() = load(_state.value.period, _state.value.offset + 1)

    fun next() {
        val offset = _state.value.offset
        if (offset > 0) load(_state.value.period, offset - 1)
    }

    fun retry() = load(_state.value.period, _state.value.offset)

    private fun load(period: ReportPeriod, offset: Int) {
        job?.cancel()
        _state.update { it.copy(period = period, offset = offset, loading = true, error = null, report = null) }
        val anchor = when (period) {
            ReportPeriod.WEEKLY -> wibDayMillis(clock(), offset * DAYS_PER_WEEK)
            ReportPeriod.MONTHLY -> wibMonthMillis(clock(), offset)
        }
        job = viewModelScope.launch {
            when (val result = repository.report(period, wibDateParam(anchor))) {
                is ApiResult.Success -> _state.update { it.copy(loading = false, report = result.data) }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, error = result.message) }
            }
        }
    }

    companion object {
        private const val DAYS_PER_WEEK = 7

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as OjolFundApplication
                ReportViewModel(app.container.reportRepository)
            }
        }
    }
}
