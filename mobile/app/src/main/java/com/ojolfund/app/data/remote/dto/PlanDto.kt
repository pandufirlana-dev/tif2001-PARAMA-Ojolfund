package com.ojolfund.app.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Rencana keuangan (docs/api_specifications.md bagian 19). */
data class PlanDto(
    @SerializedName("monthly_target") val monthlyTarget: Long,
    @SerializedName("emergency_target") val emergencyTarget: Long
)

data class PlanBody(
    @SerializedName("monthly_target") val monthlyTarget: Long,
    @SerializedName("emergency_target") val emergencyTarget: Long
)

/** Amplop anggaran (bagian 20). */
data class EnvelopeDto(val id: String, val title: String, val amount: Long, val spent: Long, val notes: String?)

data class EnvelopeBody(val title: String, val amount: Long, val spent: Long, val notes: String?)

/** Cicilan atau tagihan (bagian 20): [kind] `leasing` atau `bill`. */
data class BillDto(
    val id: String,
    val kind: String,
    val name: String,
    val amount: Long,
    @SerializedName("due_date") val dueDate: String?,
    val paid: Boolean
)

data class BillBody(
    val kind: String,
    val name: String,
    val amount: Long,
    @SerializedName("due_date") val dueDate: String?,
    val paid: Boolean
)

/** Dana darurat (bagian 21): buku besar tambah-saja, positif = setoran, negatif = penarikan. */
data class SavingsDto(val balance: Long, val entries: List<SavingEntryDto>)

data class SavingEntryDto(
    val id: String,
    val amount: Long,
    val notes: String?,
    @SerializedName("occurred_at") val occurredAt: String?
)

data class SavingBody(val amount: Long, val notes: String?)
