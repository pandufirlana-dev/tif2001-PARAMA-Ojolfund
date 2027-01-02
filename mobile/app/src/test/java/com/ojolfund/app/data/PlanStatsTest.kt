package com.ojolfund.app.data

import java.time.Instant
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
    fun autoSaveAmountRoundsAndIgnoresZero() {
        assertEquals(1_800L, autoSaveAmount(18_000, 10))
        assertEquals(1L, autoSaveAmount(15, 5))
        assertEquals(0L, autoSaveAmount(18_000, 0))
        assertEquals(0L, autoSaveAmount(-5_000, 10))
    }

    @Test
    fun reminderTriggersAtEightWibOnRemindDay() {
        // 5 Nov 2026 dikurangi 3 hari = 2 Nov 08.00 WIB = 01.00 UTC
        val nov2 = Instant.parse("2026-11-02T01:00:00Z").toEpochMilli()
        val nov5 = Instant.parse("2026-11-05T01:00:00Z").toEpochMilli()
        assertEquals(nov2, reminderTriggerMillis("2026-11-05", 3))
        assertEquals(nov5, reminderTriggerMillis("2026-11-05T00:00:00.000Z", 0))
        assertEquals(null, reminderTriggerMillis("bukan-tanggal", 3))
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
