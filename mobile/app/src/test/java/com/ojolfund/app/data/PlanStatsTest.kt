package com.ojolfund.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PlanStatsTest {
    // 24 Okt 2026 05:00 UTC = 12:00 WIB
    private val now = 1_792_818_000_000L

    @Test
    fun dailyTargetIsMonthlyOverWorkDays() {
        assertEquals(250_000L, suggestedDailyTarget(6_500_000))
    }

    @Test
    fun daysLeftIncludesToday() {
        assertEquals(8, daysLeftInMonth(now))
        assertEquals(125_000L, neededPerDay(1_000_000, now))
        assertEquals(0L, neededPerDay(-5, now))
    }

    @Test
    fun nextDueDateRollsToNextMonthWhenPassed() {
        assertEquals("2026-10-28", nextDueDate(28, now))
        assertEquals("2026-11-05", nextDueDate(5, now))
        assertEquals("2026-10-31", nextDueDate(31, now))
        // 24 Nov 2026: tanggal 31 dipotong ke hari terakhir November.
        assertEquals("2026-11-30", nextDueDate(31, now + 31L * 24 * 3600 * 1000))
    }
}
