package com.ojolfund.app.viewmodel

import com.ojolfund.app.data.PeriodReport
import com.ojolfund.app.data.ReportPeriod
import com.ojolfund.app.data.remote.dto.BillBody
import com.ojolfund.app.data.remote.dto.BillDto
import com.ojolfund.app.data.remote.dto.EnvelopeBody
import com.ojolfund.app.data.remote.dto.EnvelopeDto
import com.ojolfund.app.data.remote.dto.PlanBody
import com.ojolfund.app.data.remote.dto.PlanDto
import com.ojolfund.app.data.remote.dto.SavingBody
import com.ojolfund.app.data.remote.dto.SavingEntryDto
import com.ojolfund.app.data.remote.dto.SavingsDto
import com.ojolfund.app.data.repository.ApiResult
import com.ojolfund.app.data.repository.PlanRepository
import com.ojolfund.app.data.repository.ReportRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakePlans : PlanRepository {
    var plan = PlanDto(6_000_000, 3_000_000)
    var envelopes = mutableListOf(EnvelopeDto("e1", "Bensin", 200_000, 50_000, null))
    var bills = mutableListOf(BillDto("b1", "leasing", "Cicilan motor", 800_000, "2027-01-10", false))
    var balance = 500_000L
    var failure: String? = null
    val savedEnvelopes = mutableListOf<EnvelopeBody>()
    val savedBills = mutableListOf<BillBody>()
    val savings = mutableListOf<SavingBody>()

    private fun <T> result(value: T): ApiResult<T> = failure?.let { ApiResult.Failure(it) } ?: ApiResult.Success(value)

    override suspend fun plan() = result(plan)

    override suspend fun savePlan(body: PlanBody): ApiResult<PlanDto> {
        plan = PlanDto(body.monthlyTarget, body.emergencyTarget, body.dailyTarget, body.emergencyPercent)
        return result(plan)
    }

    override suspend fun envelopes() = result(envelopes.toList())

    override suspend fun saveEnvelope(id: String?, body: EnvelopeBody): ApiResult<EnvelopeDto> {
        savedEnvelopes += body
        return result(EnvelopeDto(id ?: "e2", body.title, body.amount, body.spent, body.notes))
    }

    override suspend fun deleteEnvelope(id: String) = result(Unit)

    override suspend fun bills() = result(bills.toList())

    override suspend fun saveBill(id: String?, body: BillBody): ApiResult<BillDto> {
        savedBills += body
        return result(BillDto(id ?: "b2", body.kind, body.name, body.amount, body.dueDate, body.paid))
    }

    override suspend fun deleteBill(id: String) = result(Unit)

    override suspend fun savings() = result(SavingsDto(balance, emptyList()))

    override suspend fun addSaving(body: SavingBody): ApiResult<SavingEntryDto> {
        savings += body
        balance += body.amount
        return result(SavingEntryDto("s1", body.amount, body.notes, null))
    }
}

private class MonthReport(private val net: Long) : ReportRepository {
    override suspend fun report(period: ReportPeriod, date: String): ApiResult<PeriodReport> = ApiResult.Success(
        PeriodReport("", net, "", "", "", "", 0, "", emptyList(), "", "")
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
class PlanViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val plans = FakePlans()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        plans.failure = null
        Dispatchers.resetMain()
    }

    private fun viewModel() = PlanViewModel(plans, MonthReport(1_500_000)) { 1_792_818_000_000L }

    @Test
    fun loadFillsTargetsFundAndProgressFromApi() = runTest(dispatcher) {
        val vm = viewModel()
        vm.load()
        advanceUntilIdle()
        val state = vm.state.value
        assertEquals(6_000_000L, state.monthlyTarget)
        assertEquals(500_000L, state.balance)
        assertEquals(1, state.envelopes.size)
        assertEquals(0.25f, state.targetProgress, 0.001f)
        assertEquals(0.1667f, state.fundProgress, 0.001f)
    }

    @Test
    fun withdrawSendsNegativeAmountAndReloadsBalance() = runTest(dispatcher) {
        val vm = viewModel()
        vm.load()
        advanceUntilIdle()
        vm.moveSavings(-200_000)
        advanceUntilIdle()
        assertEquals(-200_000L, plans.savings.single().amount)
        assertEquals(300_000L, vm.state.value.balance)
    }

    @Test
    fun envelopeSpentKeepsOldFieldsAndAddsUsage() = runTest(dispatcher) {
        val vm = viewModel()
        vm.load()
        advanceUntilIdle()
        vm.addEnvelopeSpent(vm.state.value.envelopes.first(), 25_000)
        advanceUntilIdle()
        assertEquals(EnvelopeBody("Bensin", 200_000, 75_000, null), plans.savedEnvelopes.single())
    }

    @Test
    fun togglePaidFlipsFlagAndKeepsReminderFields() = runTest(dispatcher) {
        val vm = viewModel()
        vm.load()
        advanceUntilIdle()
        vm.togglePaid(vm.state.value.bills.first())
        vm.saveBill(null, BillBody("bill", "BPJS", 16_800, null, false, null, 0))
        advanceUntilIdle()
        assertTrue(plans.savedBills.first().paid)
        assertEquals(3, plans.savedBills.first().remindDaysBefore)
        // Permintaan kedua diabaikan selama yang pertama masih berjalan (satu simpan pada satu waktu).
        assertEquals(1, plans.savedBills.size)
    }

    @Test
    fun saveTargetsSendsAllFourFieldsAndReloads() = runTest(dispatcher) {
        val vm = viewModel()
        vm.load()
        advanceUntilIdle()
        vm.saveTargets(PlanBody(6_500_000, 2_000_000, 250_000, 10))
        advanceUntilIdle()
        assertEquals(250_000L, vm.state.value.dailyTarget)
        assertEquals(10, vm.state.value.emergencyPercent)
        assertEquals(2_000_000L, vm.state.value.emergencyTarget)
    }

    @Test
    fun failureIsShownButScreenStaysLoaded() = runTest(dispatcher) {
        plans.failure = "Server tidur"
        val vm = viewModel()
        vm.load()
        advanceUntilIdle()
        assertEquals("Server tidur", vm.state.value.error)
        assertTrue(vm.state.value.loaded)
    }
}
