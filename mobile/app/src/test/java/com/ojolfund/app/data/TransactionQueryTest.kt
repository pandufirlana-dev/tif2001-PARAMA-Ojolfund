package com.ojolfund.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit test JVM lokal untuk penyaringan, paginasi, dan ringkasan transaksi (tanpa Android). */
class TransactionQueryTest {

    private fun tx(id: Int, amount: Long, kind: TagKind, title: String = "Judul $id", subtitle: String = "-") =
        Transaction(
            id = id,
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
    fun emptyKeywordAndNoFilterReturnsEverything() {
        assertEquals(sample, sample.filterTransactions(TypeFilter.ALL, null, ""))
    }

    @Test
    fun keywordIsCaseInsensitiveAndTrimmed() {
        val result = sample.filterTransactions(TypeFilter.ALL, null, "  TEBET ")

        assertEquals(listOf(1), result.map { it.id })
    }

    @Test
    fun keywordAlsoMatchesSubtitle() {
        val result = sample.filterTransactions(TypeFilter.ALL, null, "operasional")

        assertEquals(listOf(3), result.map { it.id })
    }

    @Test
    fun typeFilterSeparatesIncomeAndExpense() {
        assertEquals(listOf(1, 2), sample.filterTransactions(TypeFilter.INCOME, null, "").map { it.id })
        assertEquals(listOf(3, 4, 5), sample.filterTransactions(TypeFilter.EXPENSE, null, "").map { it.id })
    }

    @Test
    fun categoryFilterKeepsOnlyThatKind() {
        val result = sample.filterTransactions(TypeFilter.ALL, TagKind.MAKAN, "")

        assertEquals(listOf(5), result.map { it.id })
    }

    @Test
    fun filtersCombineWithAnd() {
        val result = sample.filterTransactions(TypeFilter.EXPENSE, TagKind.BBM, "pertalite")

        assertEquals(listOf(3), result.map { it.id })
        assertTrue(sample.filterTransactions(TypeFilter.INCOME, TagKind.BBM, "").isEmpty())
    }

    @Test
    fun upToPageGrowsByPageSize() {
        val rows = (1..12).toList()

        assertEquals(5, rows.upToPage(1, pageSize = 5).size)
        assertEquals(10, rows.upToPage(2, pageSize = 5).size)
        assertEquals(12, rows.upToPage(3, pageSize = 5).size)
        assertEquals(12, rows.upToPage(9, pageSize = 5).size)
    }

    @Test
    fun upToPageTreatsInvalidPageAsFirstPage() {
        assertEquals(listOf(1, 2), listOf(1, 2, 3, 4).upToPage(0, pageSize = 2))
        assertEquals(listOf(1, 2), listOf(1, 2, 3, 4).upToPage(-3, pageSize = 2))
    }

    @Test
    fun totalPagesRoundsUp() {
        assertEquals(0, totalPages(0, pageSize = 5))
        assertEquals(1, totalPages(5, pageSize = 5))
        assertEquals(2, totalPages(6, pageSize = 5))
        assertEquals(3, totalPages(11, pageSize = 5))
    }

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
