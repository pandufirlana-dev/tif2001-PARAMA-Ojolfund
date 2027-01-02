package com.ojolfund.app.data.repository

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.ojolfund.app.data.DaySummary
import com.ojolfund.app.data.ListQuery
import com.ojolfund.app.data.Transaction
import com.ojolfund.app.data.TransactionInput
import com.ojolfund.app.data.TransactionPage
import com.ojolfund.app.data.TypeFilter
import com.ojolfund.app.data.filterCode
import com.ojolfund.app.data.remote.TransactionApiService
import com.ojolfund.app.data.remote.dto.ErrorResponse
import com.ojolfund.app.data.remote.dto.TransactionRequest
import com.ojolfund.app.data.remote.dto.TransactionResponse
import com.ojolfund.app.data.toDaySummary
import com.ojolfund.app.data.toTransaction
import java.io.IOException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response

/** Hasil pemanggilan API transaksi: sukses membawa data, gagal membawa pesan siap tampil. */
sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()

    data class Failure(val message: String, val code: Int? = null) : ApiResult<Nothing>()
}

/** Foto struk yang sudah dibaca ke memori dan siap diunggah (server menampungnya di memory buffer). */
class ReceiptFile(val bytes: ByteArray, val mimeType: String, val fileName: String)

interface TransactionRepository {
    suspend fun list(query: ListQuery): ApiResult<TransactionPage>

    suspend fun create(input: TransactionInput): ApiResult<Transaction>

    suspend fun update(id: String, input: TransactionInput): ApiResult<Transaction>

    suspend fun delete(id: String): ApiResult<Unit>

    suspend fun uploadReceipt(id: String, file: ReceiptFile): ApiResult<Transaction>

    /** Ringkasan satu hari; [date] berformat `yyyy-MM-dd` (hari WIB). */
    suspend fun summary(date: String): ApiResult<DaySummary>
}

class RemoteTransactionRepository(
    private val api: TransactionApiService,
    private val gson: Gson = Gson(),
    private val clock: () -> Long = { System.currentTimeMillis() }
) : TransactionRepository {

    override suspend fun list(query: ListQuery): ApiResult<TransactionPage> = safeCall {
        val response = api.list(
            search = query.search.trim().takeIf { it.isNotEmpty() },
            type = when (query.type) {
                TypeFilter.ALL -> null
                TypeFilter.INCOME -> "income"
                TypeFilter.EXPENSE -> "expense"
            },
            category = query.category?.filterCode,
            page = query.page,
            limit = query.limit,
            shiftId = query.shiftId
        )
        val body = response.body()
        if (response.isSuccessful && body != null) {
            val now = clock()
            ApiResult.Success(
                TransactionPage(
                    items = body.data.map { it.toTransaction(now) },
                    page = body.pagination.currentPage,
                    totalPages = body.pagination.totalPages,
                    totalRows = body.pagination.totalRows
                )
            )
        } else {
            ApiResult.Failure(errorMessage(response), response.code())
        }
    }

    override suspend fun create(input: TransactionInput): ApiResult<Transaction> = safeCall {
        toTransactionResult(api.create(input.toRequest()))
    }

    override suspend fun update(id: String, input: TransactionInput): ApiResult<Transaction> = safeCall {
        toTransactionResult(api.update(id, input.toRequest()))
    }

    override suspend fun delete(id: String): ApiResult<Unit> = safeCall {
        val response = api.delete(id)
        if (response.isSuccessful) {
            ApiResult.Success(Unit)
        } else {
            ApiResult.Failure(errorMessage(response), response.code())
        }
    }

    override suspend fun uploadReceipt(id: String, file: ReceiptFile): ApiResult<Transaction> = safeCall {
        val part = MultipartBody.Part.createFormData(
            RECEIPT_FIELD,
            file.fileName,
            file.bytes.toRequestBody(file.mimeType.toMediaType())
        )
        toTransactionResult(api.uploadReceipt(id, part))
    }

    override suspend fun summary(date: String): ApiResult<DaySummary> = safeCall {
        val response = api.summary(dateFrom = date)
        val body = response.body()
        if (response.isSuccessful && body != null) {
            ApiResult.Success(body.data.toDaySummary())
        } else {
            ApiResult.Failure(errorMessage(response), response.code())
        }
    }

    private fun toTransactionResult(response: Response<TransactionResponse>): ApiResult<Transaction> {
        val body = response.body()
        return if (response.isSuccessful && body != null) {
            ApiResult.Success(body.data.toTransaction(clock()))
        } else {
            ApiResult.Failure(errorMessage(response), response.code())
        }
    }

    private suspend fun <T> safeCall(block: suspend () -> ApiResult<T>): ApiResult<T> = try {
        block()
    } catch (_: IOException) {
        ApiResult.Failure(AuthRepository.MSG_NETWORK)
    } catch (_: JsonParseException) {
        ApiResult.Failure(AuthRepository.MSG_SERVER)
    }

    /** Pesan dari body galat backend (`{ "message": "..." }`), dengan cadangan berdasarkan kode HTTP. */
    private fun errorMessage(response: Response<*>): String {
        val fromServer = try {
            response.errorBody()?.string()?.let { gson.fromJson(it, ErrorResponse::class.java)?.message }
        } catch (_: JsonParseException) {
            null
        }
        return fromServer?.takeIf { it.isNotBlank() } ?: when (response.code()) {
            400 -> "Permintaan tidak valid"
            401 -> "Sesi berakhir. Silakan masuk lagi."
            404 -> "Data tidak ditemukan"
            else -> AuthRepository.MSG_SERVER
        }
    }

    private fun TransactionInput.toRequest() = TransactionRequest(
        type = type,
        category = category,
        platform = platform,
        amount = amount,
        commissionPercent = commissionPercent,
        paymentMethod = paymentMethod,
        title = title,
        notes = notes,
        shiftId = shiftId
    )

    private companion object {
        const val RECEIPT_FIELD = "receipt"
    }
}

/** Repository kosong untuk @Preview Compose: tidak memanggil jaringan. */
object EmptyTransactionRepository : TransactionRepository {
    override suspend fun list(query: ListQuery): ApiResult<TransactionPage> =
        ApiResult.Success(TransactionPage(emptyList(), 1, 0, 0))

    override suspend fun create(input: TransactionInput): ApiResult<Transaction> = ApiResult.Failure("Pratinjau")

    override suspend fun update(id: String, input: TransactionInput): ApiResult<Transaction> =
        ApiResult.Failure("Pratinjau")

    override suspend fun delete(id: String): ApiResult<Unit> = ApiResult.Failure("Pratinjau")

    override suspend fun uploadReceipt(id: String, file: ReceiptFile): ApiResult<Transaction> =
        ApiResult.Failure("Pratinjau")

    override suspend fun summary(date: String): ApiResult<DaySummary> = ApiResult.Failure("Pratinjau")
}
