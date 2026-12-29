package com.ojolfund.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class GreetingTest {
    @Test
    fun greetingFollowsHourOfDay() {
        assertEquals("Selamat malam", greeting(3))
        assertEquals("Selamat pagi", greeting(4))
        assertEquals("Selamat siang", greeting(11))
        assertEquals("Selamat sore", greeting(17))
        assertEquals("Selamat malam", greeting(18))
    }

    @Test
    fun wibHourUsesJakartaZone() {
        // 24 Okt 2026 05:00 UTC = 12:00 WIB
        assertEquals(12, wibHour(1_792_818_000_000L))
    }
}
