package com.ojolfund.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ojolfund.app.OjolFundApplication
import com.ojolfund.app.data.ReportPeriod
import com.ojolfund.app.data.remote.dto.BillBody
import com.ojolfund.app.data.remote.dto.BillDto
import com.ojolfund.app.data.remote.dto.EnvelopeBody
import com.ojolfund.app.data.remote.dto.EnvelopeDto
import com.ojolfund.app.data.remote.dto.PlanBody
import com.ojolfund.app.data.remote.dto.SavingBody
import com.ojolfund.app.data.remote.dto.SavingEntryDto
import com.ojolfund.app.data.remote.dto.toBody
import com.ojolfund.app.data.repository.ApiResult
import com.ojolfund.app.data.repository.PlanRepository
import com.ojolfund.app.data.repository.ReportRepository
import com.ojolfund.app.data.wibDateParam
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Semua angka berasal dari API. [monthProfit] = laba bulan berjalan dari laporan bulanan (null bila gagal dimuat). */
data class PlanUiState(
    val loaded: Boolean = false,
    val loading: Boolean = true,
    val error: String? = null,
    val monthlyTarget: Long = 0,
    val emergencyTarget: Long = 0,
    val dailyTarget: Long = 0,
    val emergencyPercent: Int = 0,
    val monthProfit: Long? = null,
    val balance: Long = 0,
    val savingEntries: List<SavingEntryDto> = emptyList(),
    val envelopes: List<EnvelopeDto> = emptyList(),
    val bills: List<BillDto> = emptyList(),
    val saving: Boolean = false
) {
    val targetProgress: Float
        get() = if (monthlyTarget <= 0 || monthProfit == null) {
            0f
        } else {
            (monthProfit.toFloat() / monthlyTarget).coerceIn(0f, 1f)
        }

    val fundProgress: Float
        get() = if (emergencyTarget <= 0) 0f else (balance.toFloat() / emergencyTarget).coerceIn(0f, 1f)
}

class PlanViewModel(
    private val plans: PlanRepository,
    private val reports: ReportRepository,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _state = MutableStateFlow(PlanUiState())
    val state: StateFlow<PlanUiState> = _state.asStateFlow()

    private var job: Job? = null

    /** Muat semuanya; layar loading hanya pada muatan pertama, galat sebagian tetap menampilkan data yang berhasil. */
    fun load() {
        job?.cancel()
        _state.update { it.copy(loading = !it.loaded, error = null) }
        job = viewModelScope.launch {
            val plan = plans.plan()
            val envelopes = plans.envelopes()
            val bills = plans.bills()
            val savings = plans.savings()
            val report = reports.report(ReportPeriod.MONTHLY, wibDateParam(clock()))
            val error = listOf(plan, envelopes, bills, savings)
                .firstNotNullOfOrNull { (it as? ApiResult.Failure)?.message }
            _state.update {
                it.copy(
                    loaded = true,
                    loading = false,
                    error = error,
                    monthlyTarget = (plan as? ApiResult.Success)?.data?.monthlyTarget ?: it.monthlyTarget,
                    emergencyTarget = (plan as? ApiResult.Success)?.data?.emergencyTarget ?: it.emergencyTarget,
                    dailyTarget = (plan as? ApiResult.Success)?.data?.dailyTarget ?: it.dailyTarget,
                    emergencyPercent = (plan as? ApiResult.Success)?.data?.emergencyPercent ?: it.emergencyPercent,
                    monthProfit = (report as? ApiResult.Success)?.data?.net,
                    balance = (savings as? ApiResult.Success)?.data?.balance ?: it.balance,
                    savingEntries = (savings as? ApiResult.Success)?.data?.entries ?: it.savingEntries,
                    envelopes = (envelopes as? ApiResult.Success)?.data ?: it.envelopes,
                    bills = (bills as? ApiResult.Success)?.data ?: it.bills
                )
            }
        }
    }

    /** Simpan seluruh rencana (PUT /plan mengganti semua kolom, jadi keempatnya selalu dikirim). */
    fun saveTargets(plan: PlanBody, onResult: (SaveResult) -> Unit = {}) = runSave(onResult) { plans.savePlan(plan) }

    /** Buat amplop baru ([id] null) atau ubah yang ada. */
    fun saveEnvelope(id: String?, body: EnvelopeBody, onResult: (SaveResult) -> Unit = {}) =
        runSave(onResult) { plans.saveEnvelope(id, body) }

    /** Tambah pemakaian [extra] ke amplop; PUT mengganti semua kolom jadi nilai lamanya ikut dikirim. */
    fun addEnvelopeSpent(envelope: EnvelopeDto, extra: Long, onResult: (SaveResult) -> Unit = {}) = runSave(onResult) {
        plans.saveEnvelope(envelope.id, envelope.toBody().copy(spent = envelope.spent + extra))
    }

    fun deleteEnvelope(id: String, onResult: (SaveResult) -> Unit = {}) = runSave(onResult) { plans.deleteEnvelope(id) }

    /** Buat tagihan baru ([id] null) atau ubah yang ada. */
    fun saveBill(id: String?, body: BillBody, onResult: (SaveResult) -> Unit = {}) =
        runSave(onResult) { plans.saveBill(id, body) }

    fun togglePaid(bill: BillDto, onResult: (SaveResult) -> Unit = {}) = runSave(onResult) {
        plans.saveBill(bill.id, bill.toBody(paid = !bill.paid))
    }

    fun deleteBill(id: String, onResult: (SaveResult) -> Unit = {}) = runSave(onResult) { plans.deleteBill(id) }

    /** [amount] positif = setor, negatif = tarik. Server menolak penarikan melebihi saldo. */
    fun moveSavings(amount: Long, note: String? = null, onResult: (SaveResult) -> Unit = {}) =
        runSave(onResult) { plans.addSaving(SavingBody(amount, note?.trim()?.ifBlank { null })) }

    fun clear() {
        job?.cancel()
        _state.value = PlanUiState()
    }

    private fun runSave(onResult: (SaveResult) -> Unit, request: suspend () -> ApiResult<*>) {
        if (_state.value.saving) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val result = request()
            _state.update { it.copy(saving = false) }
            if (result is ApiResult.Success) {
                load()
                onResult(SaveResult.Success())
            } else if (result is ApiResult.Failure) {
                onResult(SaveResult.Failure(result.message))
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as OjolFundApplication
                PlanViewModel(app.container.planRepository, app.container.reportRepository)
            }
        }
    }
}
