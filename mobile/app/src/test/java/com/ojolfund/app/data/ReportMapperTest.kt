package com.ojolfund.app.data

import com.ojolfund.app.data.remote.dto.BestDayDto
import com.ojolfund.app.data.remote.dto.ReportBarDto
import com.ojolfund.app.data.remote.dto.ReportDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportMapperTest {

    // Contoh respons pada docs/api_specifications.md bagian 22.
    private val weekly = ReportDto(
        incomeGross = 230_000,
        expenseTotal = 25_000,
        profit = 159_000,
        dateFrom = "2026-12-21",
        dateTo = "2026-12-27",
        deltaAmount = 159_000,
        deltaPercent = null,
        workSeconds = 26_630,
        profitPerHour = 21_495,
        distanceKm = 100,
        kmPerLiter = 50.0,
        bestDay = BestDayDto("2026-12-21", 80_000),
        bars = listOf(ReportBarDto("2026-12-21", 100_000, 80_000), ReportBarDto("2026-12-22", 0, 0))
    )

    private val empty = weekly.copy(
        incomeGross = 0,
        expenseTotal = 0,
        profit = 0,
        deltaAmount = 0,
        workSeconds = 0,
        profitPerHour = null,
        distanceKm = null,
        kmPerLiter = null,
        bestDay = null,
        bars = emptyList()
    )

    @Test
    fun `laporan mingguan diformat untuk layar`() {
        val report = weekly.toPeriodReport(ReportPeriod.WEEKLY)

        assertEquals("21 - 27 Des 2026", report.rangeLabel)
        assertEquals(159_000L, report.net)
        assertEquals("+Rp 159.000 vs pekan lalu", report.deltaLabel)
        assertEquals("7,4 Jam", report.onBidLabel)
        assertEquals("Rp 21.495/jam kerja", report.perHourLabel)
        assertEquals(100, report.distanceKm)
        assertEquals("~50,0 km/Liter", report.efficiencyLabel)
        assertEquals(listOf("Sen", "Sel"), report.bars.map { it.label })
        assertEquals("Laba tertinggi: Senin, 21 Des (Rp 80.000)", report.recordLabel)
        assertFalse(report.isEmpty)
    }

    @Test
    fun `laporan bulanan memberi label pekan berurutan`() {
        val report = weekly.copy(dateFrom = "2026-12-01", dateTo = "2026-12-31")
            .toPeriodReport(ReportPeriod.MONTHLY)

        assertEquals("1 - 31 Des 2026", report.rangeLabel)
        assertEquals(listOf("Mgg 1", "Mgg 2"), report.bars.map { it.label })
    }

    @Test
    fun `persen perubahan memakai tanda dan pembanding periode`() {
        val up = weekly.copy(deltaPercent = 18).toPeriodReport(ReportPeriod.MONTHLY)
        val down = weekly.copy(deltaPercent = -5).toPeriodReport(ReportPeriod.WEEKLY)

        assertEquals("+18% vs bulan lalu", up.deltaLabel)
        assertEquals("-5% vs pekan lalu", down.deltaLabel)
    }

    @Test
    fun `rentang lintas tahun menampilkan kedua tahun`() {
        val report = weekly.copy(dateFrom = "2026-12-28", dateTo = "2027-01-03").toPeriodReport(ReportPeriod.WEEKLY)

        assertEquals("28 Des 2026 - 3 Jan 2027", report.rangeLabel)
    }

    @Test
    fun `periode tanpa catatan dianggap kosong dengan label cadangan`() {
        val report = empty.toPeriodReport(ReportPeriod.WEEKLY)

        assertTrue(report.isEmpty)
        assertEquals("Belum ada pembanding", report.deltaLabel)
        assertEquals("Belum ada data shift", report.perHourLabel)
        assertEquals("Belum cukup catatan BBM", report.efficiencyLabel)
        assertEquals("Belum ada hari terbaik", report.recordLabel)
        assertEquals(0, report.distanceKm)
    }
}
