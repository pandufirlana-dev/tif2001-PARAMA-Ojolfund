package com.ojolfund.app.data

/** Jumlah transaksi per halaman. Sengaja kecil agar tombol "Muat lebih banyak" terlihat pada data contoh. */
const val TRANSACTION_PAGE_SIZE = 5

/** Jeda setelah pengguna berhenti mengetik sebelum pencarian dijalankan. */
const val SEARCH_DEBOUNCE_MS = 300L

private const val PERCENT = 100

enum class TypeFilter { ALL, INCOME, EXPENSE }

/**
 * Menyaring transaksi menurut jenis, kategori, dan kata kunci (tanpa membedakan huruf besar/kecil).
 * Aturannya sama dengan parameter search dan category pada API (GET /items?search=&category=), supaya
 * pemanggilan ke server nanti hanya mengganti sumber data.
 */
fun List<Transaction>.filterTransactions(type: TypeFilter, category: TagKind?, keyword: String): List<Transaction> {
    val key = keyword.trim()
    return filter { tx ->
        val typeMatches = when (type) {
            TypeFilter.ALL -> true
            TypeFilter.INCOME -> tx.isIncome
            TypeFilter.EXPENSE -> !tx.isIncome
        }
        val categoryMatches = category == null || tx.tagKind == category
        val queryMatches = key.isEmpty() ||
            listOf(tx.tag, tx.title, tx.subtitle).any { it.contains(key, ignoreCase = true) }
        typeMatches && categoryMatches && queryMatches
    }
}

/** Isi halaman 1 sampai [page]: dipakai untuk "Muat lebih banyak" (daftar bertambah, tidak berganti halaman). */
fun <T> List<T>.upToPage(page: Int, pageSize: Int = TRANSACTION_PAGE_SIZE): List<T> =
    take(page.coerceAtLeast(1) * pageSize)

/** Jumlah halaman untuk [count] baris; 0 baris berarti 0 halaman. */
fun totalPages(count: Int, pageSize: Int = TRANSACTION_PAGE_SIZE): Int =
    if (count <= 0) 0 else (count + pageSize - 1) / pageSize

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
