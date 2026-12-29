package com.ojolfund.app.viewmodel

import com.ojolfund.app.data.DaySummary
import com.ojolfund.app.data.ListQuery
import com.ojolfund.app.data.PlatformShare
import com.ojolfund.app.data.Transaction
import com.ojolfund.app.data.TransactionInput
import com.ojolfund.app.data.TransactionPage
import com.ojolfund.app.data.repository.ApiResult
import com.ojolfund.app.data.repository.ReceiptFile
import com.ojolfund.app.data.repository.TransactionRepository
import com.ojolfund.app.data.wibDateParam
import com.ojolfund.app.data.wibDayMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Repository palsu: hanya [summary] yang dipakai, sisanya tidak boleh terpanggil. */
private class SummaryRepository : TransactionRepository {
    val dates = mutableListOf<String>()
    var failure: String? = null
    var result = DaySummary(
        gross = 165_000,
        commission = 25_000,
        operational = 15_000,
        net = 125_000,
        orders = 14,
        expenseCount = 2,
        fuelCost = 10_000,
        parkingCost = 5_000,
        platforms = listOf(PlatformShare("GR", "GoRide", 14, 100.0, 140_000, 165_000))
    )

    override suspend fun summary(date: String): ApiResult<DaySummary> {
        dates += date
        failure?.let { return ApiResult.Failure(it) }
        return ApiResult.Success(result)
    }

    override suspend fun list(query: ListQuery): ApiResult<TransactionPage> = error("tidak dipakai")

    override suspend fun create(input: TransactionInput): ApiResult<Transaction> = error("tidak dipakai")

    override suspend fun update(id: String, input: TransactionInput): ApiResult<Transaction> = error("tidak dipakai")

    override suspend fun delete(id: String): ApiResult<Unit> = error("tidak dipakai")

    override suspend fun uploadReceipt(id: String, file: ReceiptFile): ApiResult<Transaction> = error("tidak dipakai")
}

@OptIn(ExperimentalCoroutinesApi::class)
class SummaryViewModelTest {
    // 24 Okt 2026 05:00 UTC = 12:00 WIB
    private val now = 1_792_818_000_000L
    private val repository = SummaryRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = SummaryViewModel(repository) { now }

    @Test
    fun `memuat ringkasan hari ini saat dibuat`() = runTest {
        val vm = viewModel()
        assertTrue(vm.state.value.loading)
        advanceUntilIdle()

        val state = vm.state.value
        assertFalse(state.loading)
        assertNull(state.error)
        assertTrue(state.isToday)
        assertEquals(125_000L, state.summary?.net)
        assertEquals(listOf(wibDateParam(now)), repository.dates)
    }

    @Test
    fun `hari sebelumnya meminta tanggal satu hari lebih awal`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.previousDay()
        advanceUntilIdle()

        assertEquals(1, vm.state.value.dayOffset)
        assertFalse(vm.state.value.isToday)
        assertEquals(wibDateParam(wibDayMillis(now, 1)), repository.dates.last())
    }

    @Test
    fun `hari berikutnya tidak melewati hari ini`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.nextDay()
        advanceUntilIdle()

        assertEquals(0, vm.state.value.dayOffset)
        assertEquals(1, repository.dates.size)
    }

    @Test
    fun `galat jaringan tampil sebagai pesan dan retry memuat ulang`() = runTest {
        repository.failure = "Tidak ada koneksi"
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals("Tidak ada koneksi", vm.state.value.error)
        assertNull(vm.state.value.summary)

        repository.failure = null
        vm.retry()
        advanceUntilIdle()

        assertNull(vm.state.value.error)
        assertNotNull(vm.state.value.summary)
    }

    @Test
    fun `ringkasan tanpa catatan dianggap kosong`() {
        val empty = repository.result.copy(orders = 0, expenseCount = 0)
        assertTrue(empty.isEmpty)
        assertFalse(repository.result.isEmpty)
    }

    @Test
    fun `biaya lain adalah sisa setelah BBM dan parkir`() {
        assertEquals(0L, repository.result.otherCost)
        assertEquals(7_000L, repository.result.copy(operational = 22_000).otherCost)
    }

    @Test
    fun refreshKeepsNumbersAndReloadsOnlyAfterFirstLoad() = runTest {
        val vm = viewModel()
        vm.refresh()
        advanceUntilIdle()
        assertEquals(1, repository.dates.size)

        vm.refresh()
        assertFalse(vm.state.value.loading)
        assertNotNull(vm.state.value.summary)
        advanceUntilIdle()
        assertEquals(2, repository.dates.size)
    }
}
