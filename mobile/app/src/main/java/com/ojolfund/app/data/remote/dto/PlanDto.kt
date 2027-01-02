package com.ojolfund.app.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Rencana keuangan (docs/api_specifications.md bagian 19). [emergencyPercent] = % pendapatan yang disisihkan. */
data class PlanDto(
    @SerializedName("monthly_target") val monthlyTarget: Long,
    @SerializedName("emergency_target") val emergencyTarget: Long,
    @SerializedName("daily_target") val dailyTarget: Long = 0,
    @SerializedName("emergency_percent") val emergencyPercent: Int = 0
)

data class PlanBody(
    @SerializedName("monthly_target") val monthlyTarget: Long,
    @SerializedName("emergency_target") val emergencyTarget: Long,
    @SerializedName("daily_target") val dailyTarget: Long = 0,
    @SerializedName("emergency_percent") val emergencyPercent: Int = 0
)

/** Amplop anggaran (bagian 20). */
data class EnvelopeDto(
    val id: String,
    val title: String,
    val amount: Long,
    val spent: Long,
    val notes: String?,
    val icon: String? = null,
    @SerializedName("opening_balance") val openingBalance: Long = 0,
    @SerializedName("auto_save") val autoSave: Boolean = false
)

data class EnvelopeBody(
    val title: String,
    val amount: Long,
    val spent: Long,
    val notes: String?,
    val icon: String? = null,
    @SerializedName("opening_balance") val openingBalance: Long = 0,
    @SerializedName("auto_save") val autoSave: Boolean = false
)

fun EnvelopeDto.toBody() = EnvelopeBody(title, amount, spent, notes, icon, openingBalance, autoSave)

/** Cicilan atau tagihan (bagian 20): [kind] `leasing` atau `bill`. */
data class BillDto(
    val id: String,
    val kind: String,
    val name: String,
    val amount: Long,
    @SerializedName("due_date") val dueDate: String?,
    val paid: Boolean,
    @SerializedName("remaining_tenor") val remainingTenor: Int? = null,
    @SerializedName("remind_days_before") val remindDaysBefore: Int = 3,
    @SerializedName("days_until_due") val daysUntilDue: Int? = null,
    @SerializedName("remind_now") val remindNow: Boolean = false
)

data class BillBody(
    val kind: String,
    val name: String,
    val amount: Long,
    @SerializedName("due_date") val dueDate: String?,
    val paid: Boolean,
    @SerializedName("remaining_tenor") val remainingTenor: Int? = null,
    @SerializedName("remind_days_before") val remindDaysBefore: Int = 3
)

fun BillDto.toBody(paid: Boolean = this.paid) =
    BillBody(kind, name, amount, dueDate, paid, remainingTenor, remindDaysBefore)

/** Dana darurat (bagian 21): buku besar tambah-saja, positif = setoran, negatif = penarikan. */
data class SavingsDto(val balance: Long, val entries: List<SavingEntryDto>)

data class SavingEntryDto(
    val id: String,
    val amount: Long,
    val notes: String?,
    @SerializedName("occurred_at") val occurredAt: String?
)

data class SavingBody(val amount: Long, val notes: String?)
