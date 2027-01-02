package com.ojolfund.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ojolfund.app.OjolFundApplication
import com.ojolfund.app.data.ListQuery
import com.ojolfund.app.data.Transaction
import com.ojolfund.app.data.remote.dto.ShiftBody
import com.ojolfund.app.data.remote.dto.ShiftDto
import com.ojolfund.app.data.repository.ApiResult
import com.ojolfund.app.data.repository.FleetRepository
import com.ojolfund.app.data.repository.ShiftAction
import com.ojolfund.app.data.repository.TransactionRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [syncedAt] = waktu HP saat [active] diterima; durasi berjalan = [ShiftDto.durationSeconds] + selisih waktu. */
data class ShiftUiState(
    val loaded: Boolean = false,
    val loading: Boolean = true,
    val error: String? = null,
    val active: ShiftDto? = null,
    /** `/shifts/active` tidak membawa total, jadi diambil dari item daftar dengan id yang sama. */
    val activeTotals: ShiftDto? = null,
    val history: List<ShiftDto> = emptyList(),
    /** Transaksi milik shift yang dibuka di layar detail. */
    val detailTransactions: List<Transaction> = emptyList(),
    val detailLoading: Boolean = false,
    val busy: Boolean = false,
    val syncedAt: Long = 0L
) {
    val isPaused: Boolean get() = active?.pausedAt != null

    fun elapsedSeconds(now: Long): Long {
        val shift = active ?: return 0
        val running = if (shift.pausedAt == null) (now - syncedAt) / MILLIS else 0L
        return shift.durationSeconds + running.coerceAtLeast(0)
    }

    private companion object {
        const val MILLIS = 1000L
    }
}

class ShiftViewModel(
    private val repository: FleetRepository,
    private val transactions: TransactionRepository,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _state = MutableStateFlow(ShiftUiState())
    val state: StateFlow<ShiftUiState> = _state.asStateFlow()

    private var job: Job? = null

    fun load() {
        job?.cancel()
        _state.update { it.copy(loading = !it.loaded, error = null) }
        job = viewModelScope.launch {
            val active = repository.activeShift()
            val history = repository.shifts(HISTORY_LIMIT)
            val failure = (active as? ApiResult.Failure) ?: (history as? ApiResult.Failure)
            if (failure != null) {
                _state.update { it.copy(loading = false, error = failure.message) }
            } else {
                val current = active.dataOrNull()
                val listed = history.dataOrNull().orEmpty()
                val past = listed.filter { !it.isActive }
                _state.update {
                    it.copy(
                        loaded = true,
                        loading = false,
                        active = current,
                        activeTotals = listed.firstOrNull { it.id == current?.id },
                        history = past,
                        syncedAt = clock()
                    )
                }
            }
        }
    }

    fun start(body: ShiftBody, onResult: (SaveResult) -> Unit = {}) = perform(onResult) { repository.startShift(body) }

    /** Muat transaksi yang tercatat selama shift [shiftId] (filter `shift_id` di server). */
    fun loadDetail(shiftId: String) {
        _state.update { it.copy(detailLoading = true, detailTransactions = emptyList()) }
        viewModelScope.launch {
            val result = transactions.list(ListQuery(limit = DETAIL_LIMIT, shiftId = shiftId))
            _state.update {
                it.copy(
                    detailLoading = false,
                    detailTransactions = (result as? ApiResult.Success)?.data?.items.orEmpty()
                )
            }
        }
    }

    fun act(action: ShiftAction, onResult: (SaveResult) -> Unit = {}, endOdometerKm: Long? = null) {
        val id = _state.value.active?.id ?: return
        perform(onResult) { repository.shiftAction(id, action, endOdometerKm) }
    }

    fun clear() {
        job?.cancel()
        _state.value = ShiftUiState()
    }

    private fun perform(onResult: (SaveResult) -> Unit, request: suspend () -> ApiResult<ShiftDto>) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val result = request()
            _state.update { it.copy(busy = false) }
            when (result) {
                is ApiResult.Success -> {
                    load()
                    onResult(SaveResult.Success())
                }
                is ApiResult.Failure -> onResult(SaveResult.Failure(result.message))
            }
        }
    }

    private fun <T> ApiResult<T>.dataOrNull(): T? = (this as? ApiResult.Success<T>)?.data

    companion object {
        private const val HISTORY_LIMIT = 100
        private const val DETAIL_LIMIT = 50

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as OjolFundApplication
                ShiftViewModel(app.container.fleetRepository, app.container.transactionRepository)
            }
        }
    }
}
