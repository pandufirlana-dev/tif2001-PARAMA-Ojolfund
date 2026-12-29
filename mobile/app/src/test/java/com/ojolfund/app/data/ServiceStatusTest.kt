package com.ojolfund.app.data

import com.ojolfund.app.data.remote.dto.ReminderDto
import org.junit.Assert.assertEquals
import org.junit.Test

class ServiceStatusTest {
    private val today = "2026-12-29"

    private fun reminder(last: Long? = null, interval: Long? = null, due: String? = null) =
        ReminderDto("r1", "Oli", interval, last, due)

    @Test
    fun withoutScheduleStatusIsUnknown() {
        assertEquals(ServiceLevel.UNKNOWN, serviceStatus(reminder(), 1000, today).level)
    }

    @Test
    fun kmScheduleMovesFromOkToSoonToOverdue() {
        val r = reminder(last = 10_000, interval = 2_000)
        assertEquals(ServiceLevel.OK, serviceStatus(r, 10_500, today).level)
        assertEquals(ServiceLevel.SOON, serviceStatus(r, 11_600, today).level)
        val late = serviceStatus(r, 12_300, today)
        assertEquals(ServiceLevel.OVERDUE, late.level)
        assertEquals("Lewat 300 km", late.detail)
    }

    @Test
    fun dueDateDecidesWhenThereIsNoKmSchedule() {
        assertEquals(ServiceLevel.OVERDUE, serviceStatus(reminder(due = "2026-12-20"), 0, today).level)
        assertEquals(ServiceLevel.SOON, serviceStatus(reminder(due = "2027-01-03"), 0, today).level)
        assertEquals(ServiceLevel.OK, serviceStatus(reminder(due = "2027-03-01"), 0, today).level)
    }

    @Test
    fun durationAndClockFormats() {
        assertEquals("4j 45m", formatDuration(4 * 3600L + 45 * 60 + 15))
        assertEquals("12m", formatDuration(725))
        assertEquals("04:45:15", formatClock(4 * 3600L + 45 * 60 + 15))
    }
}
