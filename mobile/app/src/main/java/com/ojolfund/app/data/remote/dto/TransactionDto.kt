package com.ojolfund.app.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Satu transaksi dari API (lihat docs/api_specifications.md bagian 6). Field opsional bernilai null bila kosong. */
data class TransactionDto(
    val id: String,
    val type: String,
    val category: String?,
    val platform: String?,
    val amount: Long,
    @SerializedName("commission_percent") val commissionPercent: Double?,
    @SerializedName("signed_amount") val signedAmount: Long,
    @SerializedName("payment_method") val paymentMethod: String?,
    val title: String?,
    val notes: String?,
    @SerializedName("receipt_url") val receiptUrl: String?,
    @SerializedName("occurred_at") val occurredAt: String?,
    @SerializedName("shift_id") val shiftId: String? = null
)

data class PaginationDto(val currentPage: Int, val limit: Int, val totalRows: Int, val totalPages: Int)

data class TransactionListResponse(val data: List<TransactionDto>, val pagination: PaginationDto)

data class TransactionResponse(val message: String? = null, val data: TransactionDto)

data class MessageResponse(val message: String? = null)

/** Isi body POST dan PUT /transactions. Field null tidak ikut terkirim (Gson tidak menulis null). */
data class TransactionRequest(
    val type: String,
    val category: String,
    val platform: String?,
    val amount: Long,
    @SerializedName("commission_percent") val commissionPercent: Int,
    @SerializedName("payment_method") val paymentMethod: String,
    val title: String?,
    val notes: String?,
    @SerializedName("shift_id") val shiftId: String? = null
)
