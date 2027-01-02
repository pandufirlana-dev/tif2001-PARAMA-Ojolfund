package com.ojolfund.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ojolfund.app.OjolFundApplication
import com.ojolfund.app.data.ExpenseCategory
import com.ojolfund.app.data.GROUP_TODAY_PREFIX
import com.ojolfund.app.data.ListQuery
import com.ojolfund.app.data.Platform
import com.ojolfund.app.data.RECENT_LIMIT
import com.ojolfund.app.data.TagKind
import com.ojolfund.app.data.Transaction
import com.ojolfund.app.data.TransactionInput
import com.ojolfund.app.data.TypeFilter
import com.ojolfund.app.data.autoSaveAmount
import com.ojolfund.app.data.expenseInput
import com.ojolfund.app.data.fuelInput
import com.ojolfund.app.data.orderInput
import com.ojolfund.app.data.remote.dto.SavingBody
import com.ojolfund.app.data.repository.ApiResult
import com.ojolfund.app.data.repository.PlanRepository
import com.ojolfund.app.data.repository.ReceiptFile
import com.ojolfund.app.data.repository.TransactionRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Filter yang sedang dipakai layar Transaksi; setiap perubahan memuat ulang halaman pertama dari server. */
data class LedgerFilter(val search: String = "", val type: TypeFilter = TypeFilter.ALL, val category: TagKind? = null)

/** Keadaan daftar transaksi berhalaman: halaman yang sudah dimuat digabung, [hasMore] menandai halaman berikutnya. */
data class LedgerListState(
    val items: List<Transaction> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val moreError: String? = null,
    val page: Int = 0,
    val totalPages: Int = 0,
    val totalRows: Int = 0
) {
    val hasMore: Boolean get() = page < totalPages
}

/** Hasil simpan atau hapus. [Success.notice] berisi peringatan, misalnya foto struk gagal diunggah. */
sealed interface SaveResult {
    data class Success(val notice: String? = null) : SaveResult

    data class Failure(val message: String) : SaveResult
}

/**
 * Buku kas yang membaca dan menulis ke API transaksi (CRUD, pencarian, filter, dan paginasi dikerjakan server).
 * Data tidak lagi disimpan di memori: setiap perubahan dikirim ke server lalu daftar dimuat ulang.
 */
private const val AUTO_SAVE_NOTE_MAX = 200

class LedgerViewModel(private val repository: TransactionRepository, private val plans: PlanRepository? = null) :
    ViewModel() {

    private val _list = MutableStateFlow(LedgerListState())
    val list: StateFlow<LedgerListState> = _list.asStateFlow()

    private val _filter = MutableStateFlow(LedgerFilter())
    val filter: StateFlow<LedgerFilter> = _filter.asStateFlow()

    private val _transactions = MutableStateFlow<List<Transaction>>(emptyList())

    /** Transaksi terbaru tanpa filter (maksimal [RECENT_LIMIT]) untuk beranda dan rekap. */
    val transactions: StateFlow<List<Transaction>> = _transactions.asStateFlow()

    private val _recentLoading = MutableStateFlow(false)
    val recentLoading: StateFlow<Boolean> = _recentLoading.asStateFlow()

    private val _recentError = MutableStateFlow<String?>(null)

    /** Pesan galat saat memuat transaksi terbaru; null bila pemuatan terakhir berhasil. */
    val recentError: StateFlow<String?> = _recentError.asStateFlow()

    private val _tripsToday = MutableStateFlow(0)

    /** Jumlah order (pemasukan) yang tercatat hari ini. */
    val tripsToday: StateFlow<Int> = _tripsToday.asStateFlow()

    /** Id shift yang sedang berjalan; transaksi baru otomatis ditautkan ke shift ini. Diisi oleh layar utama. */
    var activeShiftId: String? = null

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private var listJob: Job? = null
    private var recentJob: Job? = null

    /** Memuat ulang daftar (halaman 1 dengan filter aktif) dan transaksi terbaru. */
    fun refresh() {
        loadFirstPage()
        refreshRecent()
    }

    fun refreshRecent() {
        recentJob?.cancel()
        _recentLoading.value = true
        _recentError.value = null
        recentJob = viewModelScope.launch {
            when (val result = repository.list(ListQuery(page = 1, limit = RECENT_LIMIT))) {
                is ApiResult.Success -> {
                    val items = result.data.items
                    _transactions.value = items
                    _tripsToday.value = items.count { it.isIncome && it.group.startsWith(GROUP_TODAY_PREFIX) }
                }
                is ApiResult.Failure -> _recentError.value = result.message
            }
            _recentLoading.value = false
        }
    }

    fun setSearch(keyword: String) {
        val clean = keyword.trim()
        if (clean == _filter.value.search) return
        _filter.update { it.copy(search = clean) }
        loadFirstPage()
    }

    fun setType(type: TypeFilter) {
        if (type == _filter.value.type) return
        _filter.update { it.copy(type = type) }
        loadFirstPage()
    }

    fun setCategory(category: TagKind?) {
        if (category == _filter.value.category) return
        _filter.update { it.copy(category = category) }
        loadFirstPage()
    }

    /** Memuat halaman berikutnya dan menambahkannya ke bawah daftar (tombol "Muat lebih banyak"). */
    fun loadMore() {
        val current = _list.value
        if (current.loading || current.loadingMore || !current.hasMore) return
        _list.update { it.copy(loadingMore = true, moreError = null) }
        val query = _filter.value.toQuery(page = current.page + 1)
        listJob = viewModelScope.launch {
            when (val result = repository.list(query)) {
                is ApiResult.Success -> _list.update {
                    val known = it.items.map { tx -> tx.id }.toSet()
                    it.copy(
                        items = it.items + result.data.items.filterNot { tx -> tx.id in known },
                        loadingMore = false,
                        page = result.data.page,
                        totalPages = result.data.totalPages,
                        totalRows = result.data.totalRows
                    )
                }
                is ApiResult.Failure -> _list.update { it.copy(loadingMore = false, moreError = result.message) }
            }
        }
    }

    private fun loadFirstPage() {
        listJob?.cancel()
        _list.update { it.copy(loading = true, loadingMore = false, error = null, moreError = null) }
        val query = _filter.value.toQuery(page = 1)
        listJob = viewModelScope.launch {
            when (val result = repository.list(query)) {
                is ApiResult.Success -> _list.value = LedgerListState(
                    items = result.data.items,
                    page = result.data.page,
                    totalPages = result.data.totalPages,
                    totalRows = result.data.totalRows
                )
                is ApiResult.Failure -> _list.update { it.copy(loading = false, error = result.message) }
            }
        }
    }

    /** Tambah transaksi; bila ada [receipt], foto diunggah setelah transaksi tersimpan. */
    fun create(
        input: TransactionInput,
        receipt: ReceiptFile? = null,
        onCreated: (Transaction) -> Unit = {},
        onResult: (SaveResult) -> Unit = {}
    ) {
        val request: suspend () -> ApiResult<Transaction> = {
            val saved = repository.create(input.copy(shiftId = input.shiftId ?: activeShiftId))
            if (saved is ApiResult.Success) {
                onCreated(saved.data)
                viewModelScope.launch { autoSave(saved.data) }
            }
            saved
        }
        save(receipt, onResult, request)
    }

    /**
     * Aturan sisih otomatis dari backend: setelah pemasukan tercatat, kirim satu `POST /savings` sebesar
     * `emergency_percent` dari pemasukan itu. Server tidak menyisihkan sendiri dan tidak mencegah kiriman ganda,
     * jadi hanya dipanggil sekali per transaksi baru. Gagal diam-diam: transaksinya sendiri sudah tersimpan.
     */
    private suspend fun autoSave(tx: Transaction) {
        val repo = plans ?: return
        if (!tx.isIncome) return
        val percent = (repo.plan() as? ApiResult.Success)?.data?.emergencyPercent ?: return
        val amount = autoSaveAmount(tx.amount, percent)
        if (amount > 0) repo.addSaving(SavingBody(amount, "Sisih otomatis dari ${tx.title}".take(AUTO_SAVE_NOTE_MAX)))
    }

    /** Ubah transaksi [id]; bila ada [receipt], foto baru menggantikan foto lama. */
    fun update(id: String, input: TransactionInput, receipt: ReceiptFile? = null, onResult: (SaveResult) -> Unit = {}) {
        save(receipt, onResult) { repository.update(id, input) }
    }

    fun delete(id: String, onResult: (SaveResult) -> Unit = {}) {
        if (_saving.value) return
        _saving.value = true
        viewModelScope.launch {
            val result = when (val response = repository.delete(id)) {
                is ApiResult.Success -> SaveResult.Success()
                is ApiResult.Failure -> SaveResult.Failure(response.message)
            }
            _saving.value = false
            if (result is SaveResult.Success) refresh()
            onResult(result)
        }
    }

    fun addExpense(amount: Long, category: ExpenseCategory, note: String, onResult: (SaveResult) -> Unit = {}) =
        create(expenseInput(amount, category, note), onResult = onResult)

    /** Mencatat order masuk; server menghitung pendapatan bersih setelah komisi. */
    fun addOrder(
        platform: Platform,
        gross: Long,
        commissionPct: Int,
        route: String,
        method: String,
        note: String,
        onResult: (SaveResult) -> Unit = {}
    ) = create(orderInput(platform, gross, commissionPct, route, method, note), onResult = onResult)

    /** Mencatat pengisian BBM sebagai pengeluaran operasional. */
    fun addFuel(
        fuelLabel: String,
        liters: Double,
        amount: Long,
        method: String,
        station: String,
        onCreated: (Transaction) -> Unit = {},
        onResult: (SaveResult) -> Unit = {}
    ) = create(fuelInput(fuelLabel, liters, amount, method, station), onCreated = onCreated, onResult = onResult)

    /** Mengosongkan data saat keluar akun agar transaksi pengguna lama tidak terlihat oleh pengguna berikutnya. */
    fun clear() {
        listJob?.cancel()
        recentJob?.cancel()
        _list.value = LedgerListState()
        _filter.value = LedgerFilter()
        _transactions.value = emptyList()
        _recentLoading.value = false
        _recentError.value = null
        _tripsToday.value = 0
    }

    private fun save(
        receipt: ReceiptFile?,
        onResult: (SaveResult) -> Unit,
        request: suspend () -> ApiResult<Transaction>
    ) {
        if (_saving.value) return
        _saving.value = true
        viewModelScope.launch {
            val result = when (val saved = request()) {
                is ApiResult.Failure -> SaveResult.Failure(saved.message)
                is ApiResult.Success -> uploadIfAny(saved.data.id, receipt)
            }
            _saving.value = false
            if (result is SaveResult.Success) refresh()
            onResult(result)
        }
    }

    private suspend fun uploadIfAny(id: String, receipt: ReceiptFile?): SaveResult {
        if (receipt == null) return SaveResult.Success()
        return when (val upload = repository.uploadReceipt(id, receipt)) {
            is ApiResult.Success -> SaveResult.Success()
            is ApiResult.Failure ->
                SaveResult.Success("Transaksi tersimpan, tetapi foto struk gagal diunggah: ${upload.message}")
        }
    }

    private fun LedgerFilter.toQuery(page: Int) =
        ListQuery(search = search, type = type, category = category, page = page)

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as OjolFundApplication
                LedgerViewModel(app.container.transactionRepository, app.container.planRepository)
            }
        }
    }
}
