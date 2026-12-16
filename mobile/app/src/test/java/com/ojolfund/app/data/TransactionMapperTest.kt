package com.ojolfund.app.data

import com.ojolfund.app.data.remote.dto.TransactionDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Unit test JVM lokal untuk pemetaan data API ke model tampilan dan sebaliknya. */
class TransactionMapperTest {

    // 2026-12-09 12:00 WIB (UTC+7) = 05:00 UTC
    private val now = parseIsoMillis("2026-12-09T05:00:00.000Z")!!

    private fun dto(
        type: String = "income",
        category: String? = "order",
        platform: String? = "gojek",
        amount: Long = 22_500L,
        commission: Double? = 20.0,
        signed: Long = 18_000L,
        occurredAt: String? = "2026-12-09T04:42:00.000Z"
    ) = TransactionDto(
        id = "uuid-1",
        type = type,
        category = category,
        platform = platform,
        amount = amount,
        commissionPercent = commission,
        signedAmount = signed,
        paymentMethod = "dompet",
        title = "Tebet ke Senayan",
        notes = "Termasuk tip",
        receiptUrl = null,
        occurredAt = occurredAt
    )

    @Test
    fun incomeMapsPlatformCommissionAndWibTime() {
        val tx = dto().toTransaction(now)

        assertEquals("uuid-1", tx.id)
        assertEquals(TagKind.GORIDE, tx.tagKind)
        assertEquals("GoRide", tx.tag)
        assertEquals(18_000L, tx.amount)
        assertEquals("11:42", tx.time)
        assertEquals("Dompet", tx.method)
        assertEquals("Kotor: Rp22.500 (Komisi 20%) • Termasuk tip", tx.subtitle)
        assertEquals("Hari Ini — Rabu, 9 Des 2026", tx.group)
        assertEquals("Termasuk tip", tx.notes)
    }

    @Test
    fun expenseKeepsServerCategoryCodeAndIsNegative() {
        val tx = dto(type = "expense", category = "paket_data", platform = null, amount = 50_000L, signed = -50_000L)
            .toTransaction(now)

        assertEquals(-50_000L, tx.amount)
        assertEquals(TagKind.LAINNYA, tx.tagKind)
        assertEquals("Paket Data", tx.tag)
        assertEquals("paket_data", tx.categoryCode)
    }

    @Test
    fun groupLabelCoversTodayYesterdayAndOlder() {
        val yesterday = parseIsoMillis("2026-12-08T04:00:00.000Z")!!
        val older = parseIsoMillis("2026-11-27T04:00:00.000Z")!!

        assertEquals("Kemarin — Selasa, 8 Des 2026", groupLabel(yesterday, now))
        assertEquals("Jumat, 27 Nov 2026", groupLabel(older, now))
    }

    @Test
    fun invalidDateFallsBackWithoutCrash() {
        val tx = dto(occurredAt = "bukan-tanggal").toTransaction(now)

        assertEquals("--:--", tx.time)
        assertNull(parseIsoMillis("bukan-tanggal"))
    }

    @Test
    fun draftBecomesApiInputWithCodes() {
        val input = TransactionDraft(
            isIncome = true,
            amount = 18_000L,
            category = TagKind.MAXIM,
            title = "  Rute A  ",
            note = "",
            method = "QRIS / GoPay"
        ).toInput()

        assertEquals("income", input.type)
        assertEquals("order", input.category)
        assertEquals("maxim", input.platform)
        assertEquals("qris", input.paymentMethod)
        assertEquals("Rute A", input.title)
        assertNull(input.notes)
    }

    @Test
    fun editingKeepsOriginalCategoryCodeWhenCategoryUnchanged() {
        val original = dto(type = "expense", category = "servis", platform = null, amount = 80_000L, signed = -80_000L)
            .toTransaction(now)
        val draft = original.toDraft().copy(amount = 90_000L)

        val input = draft.toInput(original)

        assertEquals("servis", input.category)
        assertNull(input.platform)
        assertEquals(90_000L, input.amount)
    }

    @Test
    fun methodCodeMatchesScreenLabels() {
        assertEquals("dompet", methodCode("Dompet / Non-Tunai"))
        assertEquals("tunai", methodCode("Tunai (Cash)"))
        assertEquals("qris", methodCode("QRIS / GoPay"))
        assertEquals("debit", methodCode("Debit Card"))
    }
}
