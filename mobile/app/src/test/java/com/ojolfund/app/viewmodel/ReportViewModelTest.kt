package com.ojolfund.app.viewmodel

import com.ojolfund.app.data.PeriodReport
import com.ojolfund.app.data.ReportBar
import com.ojolfund.app.data.ReportPeriod
import com.ojolfund.app.data.repository.ApiResult
import com.ojolfund.app.data.repository.ReportRepository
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

private class FakeReportRepository : ReportRepository {
    val calls = mutableListOf<Pair<ReportPeriod, String>>()
    var failure: String? = null
    val result = PeriodReport(
        rangeLabel = "18 - 24 Okt 2026",
        net = 159_000,
        deltaLabel = "+18% vs pekan lalu",
        statusLabel = "Lebih tinggi dari periode sebelumnya",
        onBidLabel = "7,4 Jam",
        perHourLabel = "Rp 21.495/jam kerja",
        distanceKm = 100,
        efficiencyLabel = "~50,0 km/Liter",
        bars = listOf(ReportBar("Sen", 100_000, 80_000)),
        recordLabel = "Laba tertinggi: Senin, 19 Okt (Rp 80.000)",
        recordTag = "Terbaik"
    )

    override suspend fun report(period: ReportPeriod, date: String): ApiResult<PeriodReport> {
        calls += period to date
        failure?.let { return ApiResult.Failure(it) }
        return ApiResult.Success(result)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ReportViewModelTest {
    // 24 Okt 2026 05:00 UTC = 12:00 WIB
    private val now = 1_792_818_000_000L
    private val repository = FakeReportRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = ReportViewModel(repository) { now }

    @Test
    fun `memuat laporan pekan ini saat dibuat`() = runTest {
        val vm = viewModel()
        assertTrue(vm.state.value.loading)
        advanceUntilIdle()

        val state = vm.state.value
        assertFalse(state.loading)
        assertNull(state.error)
        assertTrue(state.isCurrent)
        assertEquals(159_000L, state.report?.net)
        assertEquals(listOf(ReportPeriod.WEEKLY to wibDateParam(now)), repository.calls)
    }

    @Test
    fun `pekan sebelumnya meminta tanggal tujuh hari lebih awal`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.previous()
        advanceUntilIdle()

        assertEquals(1, vm.state.value.offset)
        assertEquals(ReportPeriod.WEEKLY to wibDateParam(wibDayMillis(now, 7)), repository.calls.last())
    }

    @Test
    fun `berikutnya tidak melewati periode berjalan`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.next()
        advanceUntilIdle()

        assertEquals(0, vm.state.value.offset)
        assertEquals(1, repository.calls.size)
    }

    @Test
    fun `tab bulanan memuat bulan ini lalu bulan sebelumnya`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectPeriod(ReportPeriod.MONTHLY)
        advanceUntilIdle()
        assertEquals(ReportPeriod.MONTHLY to "2026-10-15", repository.calls.last())

        vm.previous()
        advanceUntilIdle()
        assertEquals(ReportPeriod.MONTHLY to "2026-09-15", repository.calls.last())
    }

    @Test
    fun `memilih tab yang sama tidak memuat ulang`() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.selectPeriod(ReportPeriod.WEEKLY)
        advanceUntilIdle()

        assertEquals(1, repository.calls.size)
    }

    @Test
    fun `galat tampil sebagai pesan dan retry memuat ulang`() = runTest {
        repository.failure = "Tidak ada koneksi"
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals("Tidak ada koneksi", vm.state.value.error)
        assertNull(vm.state.value.report)

        repository.failure = null
        vm.retry()
        advanceUntilIdle()

        assertNull(vm.state.value.error)
        assertNotNull(vm.state.value.report)
    }
}
