package com.ojolfund.app.data.repository

import com.ojolfund.app.data.PeriodReport
import com.ojolfund.app.data.ReportPeriod
import com.ojolfund.app.data.remote.ReportApiService
import com.ojolfund.app.data.toPeriodReport

interface ReportRepository {
    /** Laporan satu [period] yang memuat [date] (`yyyy-MM-dd`, hari WIB). */
    suspend fun report(period: ReportPeriod, date: String): ApiResult<PeriodReport>
}

class RemoteReportRepository(private val api: ReportApiService) : ReportRepository {

    override suspend fun report(period: ReportPeriod, date: String): ApiResult<PeriodReport> = safeApiCall {
        val response = api.report(period.code, date)
        val body = response.body()
        if (response.isSuccessful && body != null) {
            ApiResult.Success(body.data.toPeriodReport(period))
        } else {
            ApiResult.Failure(errorMessageOf(response), response.code())
        }
    }
}
