package com.ojolfund.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Unit test JVM lokal untuk ringkasan transaksi (tanpa Android). Penyaringan dan paginasi kini dikerjakan server. */
class TransactionQueryTest {

    private fun tx(id: Int, amount: Long, kind: TagKind, title: String = "Judul $id", subtitle: String = "-") =
        Transaction(
            id = id.toString(),
            tag = kind.categoryLabel,
            tagKind = kind,
            time = "08:00",
            title = title,
            subtitle = subtitle,
            amount = amount,
            method = "Tunai",
            group = "Hari Ini"
        )

    private val sample = listOf(
        tx(1, 20_000L, TagKind.GORIDE, title = "Tebet ke Senayan"),
        tx(2, 15_000L, TagKind.GRAB, title = "Kuningan ke Blok M"),
        tx(3, -25_000L, TagKind.BBM, title = "Pertalite SPBU", subtitle = "Operasional Motor"),
        tx(4, -5_000L, TagKind.PARKIR),
        tx(5, -10_000L, TagKind.MAKAN, title = "Makan siang")
    )

    @Test
    fun summarizeCountsAndSumsIncomeAndExpense() {
        val summary = sample.summarize()

        assertEquals(35_000L, summary.income)
        assertEquals(40_000L, summary.expense)
        assertEquals(2, summary.incomeCount)
        assertEquals(3, summary.expenseCount)
        assertEquals(-5_000L, summary.net)
    }

    @Test
    fun marginPercentIsZeroWithoutIncome() {
        assertEquals(0, listOf(tx(1, -5_000L, TagKind.PARKIR)).summarize().marginPercent)
        assertEquals(0, emptyList<Transaction>().summarize().marginPercent)
    }

    @Test
    fun marginPercentIsNetShareOfIncome() {
        val summary = listOf(tx(1, 100_000L, TagKind.GORIDE), tx(2, -25_000L, TagKind.BBM)).summarize()

        assertEquals(75, summary.marginPercent)
    }
}
