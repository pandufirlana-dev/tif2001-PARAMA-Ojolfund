package com.ojolfund.app.data.repository

import com.ojolfund.app.data.remote.PlanApiService
import com.ojolfund.app.data.remote.dto.BillBody
import com.ojolfund.app.data.remote.dto.BillDto
import com.ojolfund.app.data.remote.dto.EnvelopeBody
import com.ojolfund.app.data.remote.dto.EnvelopeDto
import com.ojolfund.app.data.remote.dto.PlanBody
import com.ojolfund.app.data.remote.dto.PlanDto
import com.ojolfund.app.data.remote.dto.SavingBody
import com.ojolfund.app.data.remote.dto.SavingEntryDto
import com.ojolfund.app.data.remote.dto.SavingsDto
import retrofit2.Response

/** Target bulanan, amplop, tagihan, dan dana darurat milik pengguna (docs/api_specifications.md bagian 19-21). */
interface PlanRepository {
    suspend fun plan(): ApiResult<PlanDto>

    suspend fun savePlan(body: PlanBody): ApiResult<PlanDto>

    suspend fun envelopes(): ApiResult<List<EnvelopeDto>>

    /** [id] null membuat amplop baru, selain itu memperbarui (PUT mengganti semua kolom). */
    suspend fun saveEnvelope(id: String?, body: EnvelopeBody): ApiResult<EnvelopeDto>

    suspend fun deleteEnvelope(id: String): ApiResult<Unit>

    suspend fun bills(): ApiResult<List<BillDto>>

    suspend fun saveBill(id: String?, body: BillBody): ApiResult<BillDto>

    suspend fun deleteBill(id: String): ApiResult<Unit>

    suspend fun savings(): ApiResult<SavingsDto>

    suspend fun addSaving(body: SavingBody): ApiResult<SavingEntryDto>
}

class RemotePlanRepository(private val api: PlanApiService) : PlanRepository {

    override suspend fun plan() = itemCall { api.plan() }

    override suspend fun savePlan(body: PlanBody) = itemCall { api.savePlan(body) }

    override suspend fun envelopes() = listCall { api.envelopes() }

    override suspend fun saveEnvelope(id: String?, body: EnvelopeBody) =
        itemCall { if (id == null) api.createEnvelope(body) else api.updateEnvelope(id, body) }

    override suspend fun deleteEnvelope(id: String) = unitCall { api.deleteEnvelope(id) }

    override suspend fun bills() = listCall { api.bills() }

    override suspend fun saveBill(id: String?, body: BillBody) =
        itemCall { if (id == null) api.createBill(body) else api.updateBill(id, body) }

    override suspend fun deleteBill(id: String) = unitCall { api.deleteBill(id) }

    override suspend fun savings() = itemCall { api.savings() }

    override suspend fun addSaving(body: SavingBody) = itemCall { api.addSaving(body) }
}

internal suspend fun unitCall(call: suspend () -> Response<*>): ApiResult<Unit> = safeApiCall {
    val response = call()
    if (response.isSuccessful) ApiResult.Success(Unit) else ApiResult.Failure(errorMessageOf(response))
}
