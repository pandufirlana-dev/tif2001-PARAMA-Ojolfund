package com.ojolfund.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Unit test JVM lokal untuk validasi tipe dan ukuran foto struk. */
class ReceiptValidatorTest {

    @Test
    fun acceptsAllowedTypesWithinLimit() {
        assertNull(validateReceipt("image/jpeg", 500_000L))
        assertNull(validateReceipt("image/png", 1_000L))
        assertNull(validateReceipt("image/webp", RECEIPT_MAX_BYTES))
    }

    @Test
    fun typeCheckIgnoresCase() {
        assertNull(validateReceipt("IMAGE/JPEG", 1_000L))
    }

    @Test
    fun rejectsOtherTypes() {
        assertEquals(ReceiptError.WRONG_TYPE, validateReceipt("image/gif", 1_000L))
        assertEquals(ReceiptError.WRONG_TYPE, validateReceipt("application/pdf", 1_000L))
    }

    @Test
    fun rejectsFilesOverTwoMegabytes() {
        assertEquals(ReceiptError.TOO_LARGE, validateReceipt("image/jpeg", RECEIPT_MAX_BYTES + 1))
    }

    @Test
    fun rejectsUnknownTypeOrSize() {
        assertEquals(ReceiptError.UNREADABLE, validateReceipt(null, 1_000L))
        assertEquals(ReceiptError.UNREADABLE, validateReceipt("image/png", null))
    }
}
