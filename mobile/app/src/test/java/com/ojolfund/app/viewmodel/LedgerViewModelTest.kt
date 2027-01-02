package com.ojolfund.app.viewmodel

import com.ojolfund.app.data.DaySummary
import com.ojolfund.app.data.ListQuery
import com.ojolfund.app.data.TagKind
import com.ojolfund.app.data.Transaction
import com.ojolfund.app.data.TransactionDraft
import com.ojolfund.app.data.TransactionInput
import com.ojolfund.app.data.TransactionPage
import com.ojolfund.app.data.TypeFilter
import com.ojolfund.app.data.remote.dto.BillBody
import com.ojolfund.app.data.remote.dto.EnvelopeBody
import com.ojolfund.app.data.remote.dto.PlanBody
import com.ojolfund.app.data.remote.dto.PlanDto
import com.ojolfund.app.data.remote.dto.SavingBody
import com.ojolfund.app.data.remote.dto.SavingEntryDto
import com.ojolfund.app.data.repository.ApiResult
import com.ojolfund.app.data.repository.PlanRepository
import com.ojolfund.app.data.repository.ReceiptFile
import com.ojolfund.app.data.repository.TransactionRepository
import com.ojolfund.app.data.toInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Repository palsu yang mencatat pemanggilan, sehingga ViewModel diuji tanpa jaringan. */
private class FakeRepository : TransactionRepository {
    val queries = mutableListOf<ListQuery>()
    val created = mutableListOf<TransactionInput>()
    val updated = mutableListOf<Pair<String, TransactionInput>>()
    val deleted = mutableListOf<String>()
    val uploaded = mutableListOf<String>()
    var pages: Map<Int, TransactionPage> = emptyMap()
    var failList: String? = null
    var failWrite: String? = null
    var failUpload: String? = null

    private fun sample(id: String, amount: Long = 10_000L) = Transaction(
        id = id,
        tag = "GoRide",
        tagKind = TagKind.GORIDE,
        time = "08:00",
        title = "Judul $id",
        subtitle = "-",
        amount = amount,
        method = "Tunai",
        group = "Hari Ini — Senin, 14 Des 2026"
    )

    fun page(page: Int, totalPages: Int, totalRows: Int, vararg ids: String) =
        TransactionPage(ids.map { sample(it) }, page, totalPages, totalRows)

    override suspend fun list(query: ListQuery): ApiResult<TransactionPage> {
        queries += query
        failList?.let { return ApiResult.Failure(it) }
        return ApiResult.Success(pages[query.page] ?: page(query.page, 1, 0))
    }

    override suspend fun create(input: TransactionInput): ApiResult<Transaction> {
        failWrite?.let { return ApiResult.Failure(it) }
        created += input
        return ApiResult.Success(sample("baru"))
    }

    override suspend fun update(id: String, input: TransactionInput): ApiResult<Transaction> {
        failWrite?.let { return ApiResult.Failure(it) }
        updated += id to input
        return ApiResult.Success(sample(id))
    }

    override suspend fun summary(date: String): ApiResult<DaySummary> = ApiResult.Failure("tidak dipakai")

    override suspend fun delete(id: String): ApiResult<Unit> {
        failWrite?.let { return ApiResult.Failure(it) }
        deleted += id
        return ApiResult.Success(Unit)
    }

    override suspend fun uploadReceipt(id: String, file: ReceiptFile): ApiResult<Transaction> {
        failUpload?.let { return ApiResult.Failure(it) }
        uploaded += id
        return ApiResult.Success(sample(id))
    }
}

/** PlanRepository palsu: hanya rencana dan setoran dana darurat yang dipakai aturan sisih otomatis. */
private class LedgerFakePlans(percent: Int) : PlanRepository {
    val plan = PlanDto(0, 0, 0, percent)
    val savings = mutableListOf<SavingBody>()

    override suspend fun plan(): ApiResult<PlanDto> = ApiResult.Success(plan)

    override suspend fun addSaving(body: SavingBody): ApiResult<SavingEntryDto> {
        savings += body
        return ApiResult.Success(SavingEntryDto("s", body.amount, body.notes, null))
    }

    override suspend fun savePlan(body: PlanBody) = error("tidak dipakai")

    override suspend fun envelopes() = error("tidak dipakai")

    override suspend fun saveEnvelope(id: String?, body: EnvelopeBody) = error("tidak dipakai")

    override suspend fun deleteEnvelope(id: String) = error("tidak dipakai")

    override suspend fun bills() = error("tidak dipakai")

    override suspend fun saveBill(id: String?, body: BillBody) = error("tidak dipakai")

    override suspend fun deleteBill(id: String) = error("tidak dipakai")

    override suspend fun savings() = error("tidak dipakai")
}

/** Unit test JVM lokal untuk [LedgerViewModel]: pemuatan, filter, paginasi, dan operasi tulis (repository palsu). */
@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var repo: FakeRepository
    private lateinit var vm: LedgerViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repo = FakeRepository()
        vm = LedgerViewModel(repo)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun refreshLoadsFirstPageAndRecent() = runTest(dispatcher) {
        repo.pages = mapOf(1 to repo.page(1, 3, 25, "a", "b"))

        vm.refresh()
        advanceUntilIdle()

        assertEquals(listOf("a", "b"), vm.list.value.items.map { it.id })
        assertEquals(25, vm.list.value.totalRows)
        assertTrue(vm.list.value.hasMore)
        assertEquals(listOf("a", "b"), vm.transactions.value.map { it.id })
        assertEquals(2, vm.tripsToday.value)
    }

    @Test
    fun loadMoreAppendsNextPageWithoutDuplicates() = runTest(dispatcher) {
        repo.pages = mapOf(
            1 to repo.page(1, 2, 3, "a", "b"),
            2 to repo.page(2, 2, 3, "b", "c")
        )
        vm.refresh()
        advanceUntilIdle()

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(listOf("a", "b", "c"), vm.list.value.items.map { it.id })
        assertFalse(vm.list.value.hasMore)
        assertTrue(repo.queries.any { it.page == 2 })
    }

    @Test
    fun loadMoreDoesNothingOnLastPage() = runTest(dispatcher) {
        repo.pages = mapOf(1 to repo.page(1, 1, 1, "a"))
        vm.refresh()
        advanceUntilIdle()
        val calls = repo.queries.size

        vm.loadMore()
        advanceUntilIdle()

        assertEquals(calls, repo.queries.size)
    }

    @Test
    fun searchAndFiltersAreSentToServerAsQuery() = runTest(dispatcher) {
        vm.setSearch("  goride ")
        vm.setType(TypeFilter.INCOME)
        vm.setCategory(TagKind.GRAB)
        advanceUntilIdle()

        val last = repo.queries.last()
        assertEquals("goride", last.search)
        assertEquals(TypeFilter.INCOME, last.type)
        assertEquals(TagKind.GRAB, last.category)
        assertEquals(1, last.page)
    }

    @Test
    fun sameFilterDoesNotReload() = runTest(dispatcher) {
        vm.setType(TypeFilter.ALL)
        vm.setSearch("")
        advanceUntilIdle()

        assertTrue(repo.queries.isEmpty())
    }

    @Test
    fun listFailureIsExposedAsError() = runTest(dispatcher) {
        repo.failList = "Tidak dapat terhubung ke server."

        vm.refresh()
        advanceUntilIdle()

        assertEquals("Tidak dapat terhubung ke server.", vm.list.value.error)
        assertFalse(vm.list.value.loading)
    }

    @Test
    fun recentFailureIsExposedThenClearedOnRetry() = runTest(dispatcher) {
        repo.failList = "Tidak dapat terhubung ke server."

        vm.refreshRecent()
        advanceUntilIdle()

        assertEquals("Tidak dapat terhubung ke server.", vm.recentError.value)
        assertFalse(vm.recentLoading.value)

        repo.failList = null
        vm.refreshRecent()
        advanceUntilIdle()

        assertNull(vm.recentError.value)
    }

    @Test
    fun createSendsInputAndReloadsList() = runTest(dispatcher) {
        var result: SaveResult? = null

        val draft = TransactionDraft(isIncome = true, amount = 18_000L, category = TagKind.GRAB)

        vm.create(draft.toInput()) { result = it }
        advanceUntilIdle()

        assertEquals(SaveResult.Success(), result)
        assertEquals(1, repo.created.size)
        assertEquals("grab", repo.created.first().platform)
        assertTrue(repo.queries.isNotEmpty())
        assertFalse(vm.saving.value)
    }

    @Test
    fun incomeTriggersOneAutoSavingOfEmergencyPercent() = runTest(dispatcher) {
        val plans = LedgerFakePlans(percent = 10)
        vm = LedgerViewModel(repo, plans)
        var created: String? = null

        vm.create(TransactionDraft(isIncome = true, amount = 10_000L).toInput(), onCreated = { created = it.id })
        advanceUntilIdle()

        assertEquals("baru", created)
        assertEquals(listOf(1_000L), plans.savings.map { it.amount })
        assertTrue(plans.savings.single().notes.orEmpty().startsWith("Sisih otomatis"))
    }

    @Test
    fun noAutoSavingWhenPercentIsZero() = runTest(dispatcher) {
        val plans = LedgerFakePlans(percent = 0)
        vm = LedgerViewModel(repo, plans)

        vm.create(TransactionDraft(isIncome = true, amount = 10_000L).toInput())
        advanceUntilIdle()

        assertTrue(plans.savings.isEmpty())
    }

    @Test
    fun createWithReceiptUploadsToCreatedId() = runTest(dispatcher) {
        vm.create(
            TransactionDraft(amount = 5_000L, category = TagKind.PARKIR).toInput(),
            ReceiptFile(byteArrayOf(1, 2, 3), "image/png", "struk.png")
        )
        advanceUntilIdle()

        assertEquals(listOf("baru"), repo.uploaded)
    }

    @Test
    fun receiptFailureStillSucceedsWithNotice() = runTest(dispatcher) {
        repo.failUpload = "Ukuran berkas maksimal 2 MB"
        var result: SaveResult? = null

        vm.create(
            TransactionDraft(amount = 5_000L).toInput(),
            ReceiptFile(byteArrayOf(1), "image/png", "struk.png")
        ) { result = it }
        advanceUntilIdle()

        val success = result as SaveResult.Success
        assertTrue(success.notice.orEmpty().contains("Ukuran berkas maksimal 2 MB"))
    }

    @Test
    fun writeFailureIsReportedAndSkipsReload() = runTest(dispatcher) {
        repo.failWrite = "Amount harus bilangan bulat positif"
        var result: SaveResult? = null

        vm.create(TransactionDraft(amount = 1L).toInput()) { result = it }
        advanceUntilIdle()

        assertEquals(SaveResult.Failure("Amount harus bilangan bulat positif"), result)
        assertTrue(repo.queries.isEmpty())
        assertFalse(vm.saving.value)
    }

    @Test
    fun updateAndDeleteCallRepositoryWithId() = runTest(dispatcher) {
        vm.update("id-1", TransactionDraft(amount = 9_000L).toInput())
        advanceUntilIdle()
        vm.delete("id-2")
        advanceUntilIdle()

        assertEquals("id-1", repo.updated.single().first)
        assertEquals(listOf("id-2"), repo.deleted)
    }

    @Test
    fun clearResetsAllState() = runTest(dispatcher) {
        repo.pages = mapOf(1 to repo.page(1, 1, 1, "a"))
        vm.setSearch("x")
        vm.refresh()
        advanceUntilIdle()

        vm.clear()

        assertTrue(vm.list.value.items.isEmpty())
        assertTrue(vm.transactions.value.isEmpty())
        assertEquals("", vm.filter.value.search)
        assertNull(vm.list.value.error)
    }
}
