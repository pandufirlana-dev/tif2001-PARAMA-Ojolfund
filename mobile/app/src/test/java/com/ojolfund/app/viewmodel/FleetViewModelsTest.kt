package com.ojolfund.app.viewmodel

import com.ojolfund.app.data.DaySummary
import com.ojolfund.app.data.ListQuery
import com.ojolfund.app.data.Transaction
import com.ojolfund.app.data.TransactionInput
import com.ojolfund.app.data.TransactionPage
import com.ojolfund.app.data.remote.dto.FuelLogBody
import com.ojolfund.app.data.remote.dto.FuelLogDto
import com.ojolfund.app.data.remote.dto.ReminderBody
import com.ojolfund.app.data.remote.dto.ReminderDto
import com.ojolfund.app.data.remote.dto.ShiftBody
import com.ojolfund.app.data.remote.dto.ShiftDto
import com.ojolfund.app.data.remote.dto.VehicleBody
import com.ojolfund.app.data.remote.dto.VehicleDto
import com.ojolfund.app.data.repository.ApiResult
import com.ojolfund.app.data.repository.FleetRepository
import com.ojolfund.app.data.repository.ReceiptFile
import com.ojolfund.app.data.repository.ShiftAction
import com.ojolfund.app.data.repository.TransactionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class NoTransactions : TransactionRepository {
    override suspend fun list(query: ListQuery): ApiResult<TransactionPage> = error("tidak dipakai")

    override suspend fun create(input: TransactionInput): ApiResult<Transaction> = error("tidak dipakai")

    override suspend fun update(id: String, input: TransactionInput): ApiResult<Transaction> = error("tidak dipakai")

    override suspend fun delete(id: String): ApiResult<Unit> = error("tidak dipakai")

    override suspend fun uploadReceipt(id: String, file: ReceiptFile): ApiResult<Transaction> = error("tidak dipakai")

    override suspend fun summary(date: String): ApiResult<DaySummary> = error("tidak dipakai")
}

private class FakeFleet : FleetRepository {
    var vehicles = mutableListOf<VehicleDto>()
    var shiftActive: ShiftDto? = null
    var failure: String? = null
    val savedVehicles = mutableListOf<VehicleBody>()
    val fuelBodies = mutableListOf<FuelLogBody>()
    val actions = mutableListOf<ShiftAction>()
    val startBodies = mutableListOf<ShiftBody>()
    var finishOdometer: Long? = null

    private fun <T> result(value: T): ApiResult<T> = failure?.let { ApiResult.Failure(it) } ?: ApiResult.Success(value)

    override suspend fun vehicles() = result(vehicles.toList())

    override suspend fun saveVehicle(id: String?, body: VehicleBody): ApiResult<VehicleDto> {
        savedVehicles += body
        val saved = VehicleDto(id ?: "v1", body.name, body.plate, body.odometerKm, body.standardKmPerL)
        vehicles = mutableListOf(saved)
        return result(saved)
    }

    override suspend fun reminders(vehicleId: String) = result(emptyList<ReminderDto>())

    override suspend fun addReminder(body: ReminderBody) =
        result(ReminderDto("r1", body.name, body.intervalKm, body.lastServiceKm, body.dueDate))

    override suspend fun deleteReminder(id: String) = result(Unit)

    override suspend fun fuelLogs(vehicleId: String, limit: Int) = result(emptyList<FuelLogDto>())

    override suspend fun addFuelLog(body: FuelLogBody): ApiResult<FuelLogDto> {
        fuelBodies += body
        return result(FuelLogDto("f1", body.fuelType, body.pricePerLiter, body.amount, 3.0, body.odometerKm, null))
    }

    override suspend fun activeShift() = result(shiftActive)

    override suspend fun shifts(limit: Int) = result(listOfNotNull(shiftActive))

    override suspend fun startShift(body: ShiftBody): ApiResult<ShiftDto> {
        startBodies += body
        val shift = ShiftDto(
            "s1",
            body.vehicleId,
            "2026-12-29T01:00:00.000Z",
            null,
            null,
            true,
            0,
            startOdometerKm = body.startOdometerKm,
            incomeNet = 75_000,
            profit = 60_000
        )
        shiftActive = shift
        return result(shift)
    }

    override suspend fun shiftAction(id: String, action: ShiftAction, endOdometerKm: Long?): ApiResult<ShiftDto> {
        actions += action
        if (action == ShiftAction.FINISH) finishOdometer = endOdometerKm
        val current = shiftActive!!
        shiftActive = when (action) {
            ShiftAction.PAUSE -> current.copy(pausedAt = "2026-12-29T02:00:00.000Z")
            ShiftAction.RESUME -> current.copy(pausedAt = null)
            ShiftAction.FINISH -> null
        }
        return result(current)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class FleetViewModelsTest {
    private val repository = FakeFleet()

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun vehicleScreenIsEmptyUntilAVehicleIsSaved() = runTest {
        val vm = VehicleViewModel(repository)
        vm.load()
        advanceUntilIdle()
        assertTrue(vm.state.value.loaded)
        assertNull(vm.state.value.vehicle)

        vm.saveVehicle(null, VehicleForm("Honda Vario", " b 1 xx ", 2022, 1_000, "pertalite", 5.5, false))
        advanceUntilIdle()
        assertEquals("Honda Vario", vm.state.value.vehicle?.name)
        assertEquals("b 1 xx", repository.savedVehicles.single().plate)
        assertEquals(2022, repository.savedVehicles.single().manufactureYear)
        // Motor pertama otomatis menjadi utama walau form tidak mencentang.
        assertTrue(repository.savedVehicles.single().isPrimary)
    }

    @Test
    fun fuelLogRaisesVehicleOdometer() = runTest {
        repository.vehicles = mutableListOf(VehicleDto("v1", "Vario", null, 1_000, 40.0))
        val vm = VehicleViewModel(repository)
        vm.load()
        advanceUntilIdle()

        var result: SaveResult? = null
        vm.addFuelLog("pertalite", 10_000, 30_000, 1_120, "", "tunai") { result = it }
        advanceUntilIdle()

        assertTrue(result is SaveResult.Success)
        assertNull(repository.fuelBodies.single().station)
        assertEquals(1_120L, repository.savedVehicles.single().odometerKm)
        assertEquals(1_120L, vm.state.value.vehicle?.odometerKm)
    }

    @Test
    fun fuelLogWithoutVehicleFails() = runTest {
        val vm = VehicleViewModel(repository)
        var result: SaveResult? = null
        vm.addFuelLog("pertalite", 10_000, 30_000, 10, "", "tunai") { result = it }
        assertTrue(result is SaveResult.Failure)
    }

    @Test
    fun loadFailureIsShown() = runTest {
        repository.failure = "Server tidur"
        val vm = VehicleViewModel(repository)
        vm.load()
        advanceUntilIdle()
        assertEquals("Server tidur", vm.state.value.error)
    }

    @Test
    fun shiftFollowsStartPauseResumeFinish() = runTest {
        var now = 1_000_000L
        val vm = ShiftViewModel(repository, NoTransactions()) { now }
        vm.load()
        advanceUntilIdle()
        assertNull(vm.state.value.active)

        vm.start(ShiftBody("v1", 1_200, listOf("gojek"), 20_000))
        advanceUntilIdle()
        assertNotNull(vm.state.value.active)
        assertEquals(1_200L, repository.startBodies.single().startOdometerKm)
        assertEquals(60_000L, vm.state.value.activeTotals?.profit)
        now += 5_000
        assertEquals(5L, vm.state.value.elapsedSeconds(now))

        vm.act(ShiftAction.PAUSE)
        advanceUntilIdle()
        assertTrue(vm.state.value.isPaused)
        assertEquals(0L, vm.state.value.elapsedSeconds(now + 60_000))

        vm.act(ShiftAction.RESUME)
        advanceUntilIdle()
        vm.act(ShiftAction.FINISH, endOdometerKm = 1_250L)
        advanceUntilIdle()
        assertNull(vm.state.value.active)
        assertEquals(listOf(ShiftAction.PAUSE, ShiftAction.RESUME, ShiftAction.FINISH), repository.actions)
        assertEquals(1_250L, repository.finishOdometer)
    }
}
