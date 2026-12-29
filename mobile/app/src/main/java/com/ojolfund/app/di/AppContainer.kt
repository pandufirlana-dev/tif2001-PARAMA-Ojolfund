package com.ojolfund.app.di

import android.content.Context
import com.ojolfund.app.BuildConfig
import com.ojolfund.app.data.local.DataStoreThemeStore
import com.ojolfund.app.data.local.DataStoreTokenStore
import com.ojolfund.app.data.local.LocalSettingsStore
import com.ojolfund.app.data.local.ThemeStore
import com.ojolfund.app.data.local.TokenStore
import com.ojolfund.app.data.remote.AuthApiService
import com.ojolfund.app.data.remote.AuthInterceptor
import com.ojolfund.app.data.remote.FleetApiService
import com.ojolfund.app.data.remote.PlanApiService
import com.ojolfund.app.data.remote.ReportApiService
import com.ojolfund.app.data.remote.TransactionApiService
import com.ojolfund.app.data.repository.AuthRepository
import com.ojolfund.app.data.repository.FleetRepository
import com.ojolfund.app.data.repository.PlanRepository
import com.ojolfund.app.data.repository.RemoteFleetRepository
import com.ojolfund.app.data.repository.RemotePlanRepository
import com.ojolfund.app.data.repository.RemoteReportRepository
import com.ojolfund.app.data.repository.RemoteTransactionRepository
import com.ojolfund.app.data.repository.ReportRepository
import com.ojolfund.app.data.repository.TransactionRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** Dependency injection manual: satu tempat merakit Retrofit, OkHttp, DataStore, dan repository. */
class AppContainer(context: Context) {

    val tokenStore: TokenStore = DataStoreTokenStore(context)

    val themeStore: ThemeStore = DataStoreThemeStore(context)

    val localSettingsStore = LocalSettingsStore(context)

    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Sinyal saat server menolak token (401), agar UI kembali ke layar Masuk. Logout biasa tidak memicunya. */
    val sessionExpired: SharedFlow<Unit> = _sessionExpired.asSharedFlow()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(
            AuthInterceptor(
                tokenProvider = { runBlocking { tokenStore.getToken() } },
                // Token kedaluwarsa (401 pada request bertoken): hapus sesi agar tidak dipakai lagi.
                onSessionExpired = {
                    runBlocking { tokenStore.clear() }
                    _sessionExpired.tryEmit(Unit)
                }
            )
        )
        .apply {
            if (BuildConfig.DEBUG) {
                // Level BASIC: hanya method, URL, dan status. Header/body (token, password) tidak dicatat.
                addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            }
        }
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val authApi: AuthApiService = retrofit.create(AuthApiService::class.java)

    val authRepository: AuthRepository = AuthRepository(authApi, tokenStore)

    val transactionApi: TransactionApiService = retrofit.create(TransactionApiService::class.java)

    val transactionRepository: TransactionRepository = RemoteTransactionRepository(transactionApi)

    val reportRepository: ReportRepository = RemoteReportRepository(retrofit.create(ReportApiService::class.java))

    val fleetRepository: FleetRepository = RemoteFleetRepository(retrofit.create(FleetApiService::class.java))

    val planRepository: PlanRepository = RemotePlanRepository(retrofit.create(PlanApiService::class.java))

    private companion object {
        // Server gratis di Render tidur setelah 15 menit tanpa trafik dan butuh sekitar 1 menit untuk bangun,
        // jadi batas waktu 15 detik akan menggagalkan request pertama setelah server tidur.
        const val TIMEOUT_SECONDS = 60L
    }
}
