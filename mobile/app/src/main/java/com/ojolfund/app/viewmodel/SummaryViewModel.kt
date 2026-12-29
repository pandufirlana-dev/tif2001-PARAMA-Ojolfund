package com.ojolfund.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ojolfund.app.OjolFundApplication
import com.ojolfund.app.data.DaySummary
import com.ojolfund.app.data.fullDateLabel
import com.ojolfund.app.data.repository.ApiResult
import com.ojolfund.app.data.repository.TransactionRepository
import com.ojolfund.app.data.wibDateParam
import com.ojolfund.app.data.wibDayMillis
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Keadaan layar Ringkasan Harian: hari yang dipilih ([dayOffset] 0 = hari ini) beserta hasil muatnya. */
data class SummaryUiState(
    val dayOffset: Int = 0,
    val dateLabel: String = "",
    val loading: Boolean = true,
    val error: String? = null,
    val summary: DaySummary? = null
) {
    val isToday: Boolean get() = dayOffset == 0
}

class SummaryViewModel(
    private val repository: TransactionRepository,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _state = MutableStateFlow(SummaryUiState(dateLabel = fullDateLabel(clock())))
    val state: StateFlow<SummaryUiState> = _state.asStateFlow()

    private var job: Job? = null

    init {
        load(0)
    }

    fun previousDay() = load(_state.value.dayOffset + 1)

    fun nextDay() {
        val offset = _state.value.dayOffset
        if (offset > 0) load(offset - 1)
    }

    fun retry() = load(_state.value.dayOffset)

    /** Muat ulang tanpa mengosongkan angka yang tampil (kembali dari layar catat). Diabaikan saat sedang memuat. */
    fun refresh() {
        if (!_state.value.loading) load(_state.value.dayOffset, silent = true)
    }

    private fun load(offset: Int, silent: Boolean = false) {
        job?.cancel()
        val day = wibDayMillis(clock(), offset)
        _state.update {
            if (silent) {
                it.copy(error = null)
            } else {
                it.copy(
                    dayOffset = offset,
                    dateLabel = fullDateLabel(day),
                    loading = true,
                    error = null,
                    summary = null
                )
            }
        }
        job = viewModelScope.launch {
            when (val result = repository.summary(wibDateParam(day))) {
                is ApiResult.Success -> _state.update { it.copy(loading = false, summary = result.data) }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, error = result.message) }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as OjolFundApplication
                SummaryViewModel(app.container.transactionRepository)
            }
        }
    }
}
