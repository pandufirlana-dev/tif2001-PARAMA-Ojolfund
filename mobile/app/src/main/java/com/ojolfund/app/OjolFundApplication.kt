package com.ojolfund.app

import android.app.Application
import com.ojolfund.app.di.AppContainer
import io.sentry.Sentry

class OjolFundApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Satu event uji per peluncuran build debug agar muncul di dasbor Sentry; hanya bila DSN terisi.
        if (BuildConfig.DEBUG && BuildConfig.SENTRY_DSN.isNotBlank()) {
            Sentry.captureMessage("OjolFund debug: uji pemantauan Sentry klien")
        }
    }
}
