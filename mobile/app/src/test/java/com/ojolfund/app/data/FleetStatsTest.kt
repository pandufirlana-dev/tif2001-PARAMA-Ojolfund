package com.ojolfund.app.data

import com.ojolfund.app.data.remote.dto.FuelLogDto
import com.ojolfund.app.data.remote.dto.ShiftDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FleetStatsTest {

    private fun fuel(odo: Long?, liters: Double?, at: String = "2026-12-20T03:00:00.000Z", amount: Long = 30_000) =
        FuelLogDto("f", "pertalite", 10_000, amount, liters, odo, at)

    private fun shift(start: String, seconds: Long, profit: Long, orders: Int) = ShiftDto(
        id = "s", vehicleId = null, startedAt = start, endedAt = null, pausedAt = null, isActive = false,
        durationSeconds = seconds, profit = profit, orderCount = orders
    )

    @Test
    fun efficiencyIsDistanceSincePreviousFillOverLiters() {
        val logs = listOf(fuel(1_120, 3.0), fuel(1_000, 3.0), fuel(null, 3.0))
        val result = fuelEfficiencies(logs)
        assertEquals(40.0, result[0]!!, 0.001)
        assertNull(result[1])
        assertNull(result[2])
        assertEquals(40.0, averageKmPerL(result)!!, 0.001)
    }

    @Test
    fun efficiencyIgnoresOdometerThatDidNotRise() {
        assertNull(fuelEfficiencies(listOf(fuel(1_000, 3.0), fuel(1_000, 3.0)))[0])
    }

    @Test
    fun badgeComparesToStandardWhenPresent() {
        assertEquals("Sangat Irit", efficiencyBadge(44.0, 40.0))
        assertEquals("Normal", efficiencyBadge(39.0, 40.0))
        assertEquals("Boros", efficiencyBadge(30.0, 40.0))
        assertEquals("Boros", efficiencyBadge(25.0, null))
    }

    @Test
    fun costPerKmNeedsBothInputs() {
        assertEquals(227L, fuelCostPerKm(10_000, 44.0))
        assertNull(fuelCostPerKm(null, 44.0))
        assertNull(fuelCostPerKm(10_000, null))
    }

    @Test
    fun monthTotalCountsOnlyThatMonthInWib() {
        val logs = listOf(
            fuel(1, 3.0, "2026-12-20T03:00:00.000Z", 30_000),
            fuel(1, 2.0, "2026-11-30T20:00:00.000Z", 20_000), // 1 Des 03:00 WIB
            fuel(1, 5.0, "2026-11-10T03:00:00.000Z", 50_000)
        )
        val total = fuelMonthTotal(logs, "2026-12")
        assertEquals(50_000L, total.amount)
        assertEquals(5.0, total.liters, 0.001)
    }

    @Test
    fun shiftSummaryAveragesNetPerHour() {
        val shifts = listOf(
            shift("2026-12-27T00:00:00.000Z", 2 * 3600L, 100_000, 5),
            shift("2026-12-26T00:00:00.000Z", 2 * 3600L, 60_000, 3),
            shift("2026-11-26T00:00:00.000Z", 3600L, 99_000, 9)
        )
        val s = shiftMonthSummary(shifts, "2026-12")
        assertEquals(2, s.count)
        assertEquals(4L, s.hours)
        assertEquals(160_000L, s.net)
        assertEquals(40_000L, s.perHour)
        assertEquals(8, s.orders)
    }
}
