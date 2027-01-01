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
import com.ojolfund.app.data.remote.dto.toBody
import com.ojolfund.app.data.repository.ApiResult
import com.ojolfund.app.data.repository.FleetRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * [vehicles] semua motor milik pengguna. [vehicle] adalah motor utama (bertanda [VehicleDto.isPrimary]),
 * atau motor pertama bila belum ada yang ditandai; null berarti belum ada yang didaftarkan.
 */
data class VehicleUiState(
    val loaded: Boolean = false,
    val loading: Boolean = true,
    val error: String? = null,
    val vehicles: List<VehicleDto> = emptyList(),
    val remindersByVehicle: Map<String, List<ReminderDto>> = emptyMap(),
    val fuelLogs: List<FuelLogDto> = emptyList(),
    val saving: Boolean = false
) {
    val vehicle: VehicleDto? get() = vehicles.firstOrNull { it.isPrimary } ?: vehicles.firstOrNull()

    val reminders: List<ReminderDto> get() = vehicle?.let { remindersByVehicle[it.id] }.orEmpty()
}

/** Isian form kendaraan. [kmPerLiter] null berarti biarkan nilai yang sudah ada (form tidak menyediakannya). */
data class VehicleForm(
    val name: String,
    val plate: String,
    val year: Int?,
    val odometer: Long,
    val mainFuel: String?,
    val tankCapacityL: Double?,
    val isPrimary: Boolean
)

/** Isian form pengingat servis. */
data class ReminderForm(
    val name: String,
    val component: String?,
    val intervalKm: Long?,
    val lastServiceKm: Long?,
    val dueDate: String?,
    val estimatedCost: Long?
)

class VehicleViewModel(private val repository: FleetRepository) : ViewModel() {

    private val _state = MutableStateFlow(VehicleUiState())
    val state: StateFlow<VehicleUiState> = _state.asStateFlow()

    private var job: Job? = null

    /** Muat semua kendaraan, pengingat servis tiap kendaraan, dan BBM terakhir motor utama. */
    fun load() {
        job?.cancel()
        _state.update { it.copy(loading = !it.loaded, error = null) }
        job = viewModelScope.launch {
            when (val result = repository.vehicles()) {
                is ApiResult.Failure -> _state.update { it.copy(loading = false, error = result.message) }
                is ApiResult.Success -> {
                    val vehicles = result.data
                    val reminders = vehicles.associate { it.id to repository.reminders(it.id) }
                    val main = vehicles.firstOrNull { it.isPrimary } ?: vehicles.firstOrNull()
                    val fuel = main?.let { repository.fuelLogs(it.id, FUEL_LIMIT) }
                    val failures = reminders.values.map { it.errorOrNull() } + fuel?.errorOrNull()
                    _state.update {
                        it.copy(
                            loaded = true,
                            loading = false,
                            error = failures.firstNotNullOfOrNull { e -> e },
                            vehicles = vehicles,
                            remindersByVehicle = reminders.mapValues { (_, r) -> r.dataOrEmpty() },
                            fuelLogs = fuel?.dataOrEmpty().orEmpty()
                        )
                    }
                }
            }
        }
    }

    /** Tambah kendaraan ([id] null) atau ubah yang ada. PUT mengganti semua kolom, jadi semuanya dikirim. */
    fun saveVehicle(id: String?, form: VehicleForm, onResult: (SaveResult) -> Unit = {}) {
        val existing = _state.value.vehicles.firstOrNull { it.id == id }
        val body = VehicleBody(
            name = form.name.trim(),
            plate = form.plate.trim().ifBlank { null },
            odometerKm = form.odometer,
            standardKmPerL = existing?.standardKmPerL,
            manufactureYear = form.year,
            mainFuel = form.mainFuel,
            tankCapacityL = form.tankCapacityL,
            // Motor pertama otomatis jadi utama agar BBM dan shift punya kendaraan bawaan.
            isPrimary = form.isPrimary || _state.value.vehicles.isEmpty()
        )
        runSave(onResult) { repository.saveVehicle(id, body) }
    }

    /** Jadikan [vehicle] motor utama; server mematikan tanda itu pada motor lain. */
    fun makePrimary(vehicle: VehicleDto, onResult: (SaveResult) -> Unit = {}) {
        runSave(onResult) { repository.saveVehicle(vehicle.id, vehicle.toBody().copy(isPrimary = true)) }
    }

    /** Perbarui odometer saja; kolom lain dikirim ulang apa adanya karena PUT mengganti semuanya. */
    fun updateOdometer(vehicle: VehicleDto, odometer: Long, onResult: (SaveResult) -> Unit = {}) {
        runSave(onResult) { repository.saveVehicle(vehicle.id, vehicle.toBody().copy(odometerKm = odometer)) }
    }

    fun addReminder(vehicleId: String, form: ReminderForm, onResult: (SaveResult) -> Unit = {}) {
        val body = ReminderBody(
            vehicleId = vehicleId,
            name = form.name.trim(),
            intervalKm = form.intervalKm,
            lastServiceKm = form.lastServiceKm,
            dueDate = form.dueDate?.ifBlank { null },
            component = form.component,
            estimatedCost = form.estimatedCost
        )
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
        transactionId: String? = null,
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
            paymentMethod,
            transactionId
        )
        runSave(onResult) {
            val saved = repository.addFuelLog(body)
            // shortcut: gagal menaikkan odometer diabaikan (catatan BBM sudah tersimpan), ulangi saat catat lagi.
            if (saved is ApiResult.Success && odometer > vehicle.odometerKm) {
                repository.saveVehicle(vehicle.id, vehicle.toBody().copy(odometerKm = odometer))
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
        private const val FUEL_LIMIT = 50
        private const val NO_VEHICLE = "Tambahkan kendaraan dulu di tab Kendaraan"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as OjolFundApplication
                VehicleViewModel(app.container.fleetRepository)
            }
        }
    }
}
