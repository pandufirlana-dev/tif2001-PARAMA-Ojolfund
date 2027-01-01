package com.ojolfund.app.data

/** Jumlah transaksi per halaman yang diminta ke server (parameter `limit`; server membatasi maksimal 50). */
const val TRANSACTION_PAGE_SIZE = 10

/** Jumlah transaksi terbaru yang dimuat untuk rekap dan beranda. */
const val RECENT_LIMIT = 50

/** Jeda setelah pengguna berhenti mengetik sebelum pencarian dijalankan. */
const val SEARCH_DEBOUNCE_MS = 300L

private const val PERCENT = 100

enum class TypeFilter { ALL, INCOME, EXPENSE }

/** Filter daftar yang dikirim ke server sebagai parameter search, type, category, page, dan limit. */
data class ListQuery(
    val search: String = "",
    val type: TypeFilter = TypeFilter.ALL,
    val category: TagKind? = null,
    val page: Int = 1,
    val limit: Int = TRANSACTION_PAGE_SIZE,
    val shiftId: String? = null
)

/** Satu halaman hasil dari server beserta info paginasinya. */
data class TransactionPage(val items: List<Transaction>, val page: Int, val totalPages: Int, val totalRows: Int)

/** Ringkasan buku kas yang dihitung dari daftar transaksi, bukan angka tetap. */
data class LedgerSummary(val income: Long, val expense: Long, val incomeCount: Int, val expenseCount: Int) {
    val net: Long get() = income - expense

    /** Sisa untung terhadap pemasukan, dibulatkan ke bawah; 0 bila belum ada pemasukan. */
    val marginPercent: Int get() = if (income <= 0L) 0 else (net * PERCENT / income).toInt()
}

fun List<Transaction>.summarize(): LedgerSummary {
    val incomes = filter { it.isIncome }
    val expenses = filterNot { it.isIncome }
    return LedgerSummary(
        income = incomes.sumOf { it.amount },
        expense = expenses.sumOf { -it.amount },
        incomeCount = incomes.size,
        expenseCount = expenses.size
    )
}
