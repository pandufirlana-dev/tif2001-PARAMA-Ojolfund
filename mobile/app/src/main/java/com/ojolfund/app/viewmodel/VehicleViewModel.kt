package com.ojolfund.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ojolfund.app.OjolFundApplication
import com.ojolfund.app.data.remote.dto.FuelLogBody
import com.ojolfund.app.data.remote.dto.FuelLogDto
import com.ojolfund.app.data.remote.dto.ReminderBody
import com.ojolfund.app.data.remote.dto.ReminderDto
import com.ojolfund.app.data.remote.dto.VehicleBody
import com.ojolfund.app.data.remote.dto.VehicleDto
import com.ojolfund.app.data.repository.ApiResult
import com.ojolfund.app.data.repository.FleetRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [vehicle] adalah kendaraan pertama milik pengguna; null berarti belum ada yang didaftarkan. */
data class VehicleUiState(
    val loaded: Boolean = false,
    val loading: Boolean = true,
    val error: String? = null,
    val vehicle: VehicleDto? = null,
    val reminders: List<ReminderDto> = emptyList(),
    val fuelLogs: List<FuelLogDto> = emptyList(),
    val saving: Boolean = false
)

class VehicleViewModel(private val repository: FleetRepository) : ViewModel() {

    private val _state = MutableStateFlow(VehicleUiState())
    val state: StateFlow<VehicleUiState> = _state.asStateFlow()

    private var job: Job? = null

    /** Muat kendaraan beserta pengingat servis dan BBM terakhir. Layar loading hanya pada muatan pertama. */
    fun load() {
        job?.cancel()
        _state.update { it.copy(loading = !it.loaded, error = null) }
        job = viewModelScope.launch {
            when (val result = repository.vehicles()) {
                is ApiResult.Failure -> _state.update { it.copy(loading = false, error = result.message) }
                is ApiResult.Success -> {
                    val vehicle = result.data.firstOrNull()
                    if (vehicle == null) {
                        _state.value = VehicleUiState(loaded = true, loading = false)
                    } else {
                        val reminders = repository.reminders(vehicle.id)
                        val fuel = repository.fuelLogs(vehicle.id, FUEL_LIMIT)
                        _state.update {
                            it.copy(
                                loaded = true,
                                loading = false,
                                error = reminders.errorOrNull() ?: fuel.errorOrNull(),
                                vehicle = vehicle,
                                reminders = reminders.dataOrEmpty(),
                                fuelLogs = fuel.dataOrEmpty()
                            )
                        }
                    }
                }
            }
        }
    }

    /** Tambah kendaraan pertama, atau ubah yang ada (PUT mengganti semua kolom, jadi semuanya dikirim). */
    fun saveVehicle(
        name: String,
        plate: String,
        odometer: Long,
        kmPerLiter: Double?,
        onResult: (SaveResult) -> Unit = {}
    ) {
        val body = VehicleBody(name.trim(), plate.trim().ifBlank { null }, odometer, kmPerLiter)
        runSave(onResult) { repository.saveVehicle(_state.value.vehicle?.id, body) }
    }

    fun addReminder(
        name: String,
        intervalKm: Long?,
        lastServiceKm: Long?,
        dueDate: String?,
        onResult: (SaveResult) -> Unit = {}
    ) {
        val vehicle = _state.value.vehicle ?: return onResult(SaveResult.Failure(NO_VEHICLE))
        val body = ReminderBody(vehicle.id, name.trim(), intervalKm, lastServiceKm, dueDate?.ifBlank { null })
        runSave(onResult) { repository.addReminder(body) }
    }

    fun deleteReminder(id: String, onResult: (SaveResult) -> Unit = {}) {
        runSave(onResult) { repository.deleteReminder(id) }
    }

    /** Catat pengisian BBM; odometer kendaraan ikut dinaikkan bila angkanya lebih besar. */
    fun addFuelLog(
        fuelType: String,
        pricePerLiter: Long,
        amount: Long,
        odometer: Long,
        station: String,
        paymentMethod: String,
        onResult: (SaveResult) -> Unit = {}
    ) {
        val vehicle = _state.value.vehicle ?: return onResult(SaveResult.Failure(NO_VEHICLE))
        val body = FuelLogBody(
            vehicle.id,
            fuelType,
            pricePerLiter,
            amount,
            odometer,
            station.trim().ifBlank { null },
            paymentMethod
        )
        runSave(onResult) {
            val saved = repository.addFuelLog(body)
            // shortcut: gagal menaikkan odometer diabaikan (catatan BBM sudah tersimpan), ulangi saat catat lagi.
            if (saved is ApiResult.Success && odometer > vehicle.odometerKm) {
                repository.saveVehicle(
                    vehicle.id,
                    VehicleBody(vehicle.name, vehicle.plate, odometer, vehicle.standardKmPerL)
                )
            }
            saved
        }
    }

    /** Kosongkan data saat keluar akun agar tidak terlihat oleh pengguna berikutnya. */
    fun clear() {
        job?.cancel()
        _state.value = VehicleUiState()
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

    private fun <T> ApiResult<List<T>>.dataOrEmpty(): List<T> = when (this) {
        is ApiResult.Success -> data
        is ApiResult.Failure -> emptyList()
    }

    private fun ApiResult<*>.errorOrNull(): String? = (this as? ApiResult.Failure)?.message

    companion object {
        private const val FUEL_LIMIT = 5
        private const val NO_VEHICLE = "Tambahkan kendaraan dulu di tab Kendaraan"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as OjolFundApplication
                VehicleViewModel(app.container.fleetRepository)
            }
        }
    }
}
