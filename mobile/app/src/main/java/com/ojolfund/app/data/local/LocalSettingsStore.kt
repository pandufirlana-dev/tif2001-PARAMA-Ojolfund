package com.ojolfund.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Pengaturan yang belum punya kolom di backend, jadi hanya disimpan di HP ini (nomor WhatsApp, area narik, foto,
 * platform, komisi, target harian, penanda onboarding). Pindahkan ke server bila backend sudah menyediakannya.
 */
data class LocalSettings(
    val phone: String = "",
    val area: String = "",
    val avatarVersion: Long = 0,
    val platforms: Set<String> = setOf("gojek", "grab", "maxim"),
    val commissionGojek: Int = 20,
    val commissionGrab: Int = 20,
    val commissionMaxim: Int = 15,
    val saveData: Boolean = true,
    val dailyTarget: Long = 150_000,
    val onboardingDone: Boolean = false
)

private val Context.localSettingsDataStore by preferencesDataStore(name = "local_settings")

class LocalSettingsStore(context: Context) {

    private val dataStore = context.applicationContext.localSettingsDataStore

    val flow: Flow<LocalSettings> = dataStore.data.map { it.toSettings() }

    /** Ubah pengaturan: [transform] menerima nilai sekarang dan mengembalikan nilai baru. */
    suspend fun update(transform: (LocalSettings) -> LocalSettings) {
        dataStore.edit { p ->
            val s = transform(p.toSettings())
            p[PHONE] = s.phone
            p[AREA] = s.area
            p[AVATAR] = s.avatarVersion
            p[PLATFORMS] = s.platforms.joinToString(",")
            p[COMM_GOJEK] = s.commissionGojek
            p[COMM_GRAB] = s.commissionGrab
            p[COMM_MAXIM] = s.commissionMaxim
            p[SAVE_DATA] = s.saveData
            p[DAILY_TARGET] = s.dailyTarget
            p[ONBOARDING] = s.onboardingDone
        }
    }

    private fun Preferences.toSettings(): LocalSettings {
        val d = LocalSettings()
        return LocalSettings(
            phone = this[PHONE] ?: d.phone,
            area = this[AREA] ?: d.area,
            avatarVersion = this[AVATAR] ?: d.avatarVersion,
            platforms = this[PLATFORMS]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: d.platforms,
            commissionGojek = this[COMM_GOJEK] ?: d.commissionGojek,
            commissionGrab = this[COMM_GRAB] ?: d.commissionGrab,
            commissionMaxim = this[COMM_MAXIM] ?: d.commissionMaxim,
            saveData = this[SAVE_DATA] ?: d.saveData,
            dailyTarget = this[DAILY_TARGET] ?: d.dailyTarget,
            onboardingDone = this[ONBOARDING] ?: d.onboardingDone
        )
    }

    /** Hapus semua pengaturan lokal (saat keluar akun, agar tidak terbawa ke akun berikutnya). */
    suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    private companion object {
        val PHONE = stringPreferencesKey("phone")
        val AREA = stringPreferencesKey("area")
        val AVATAR = longPreferencesKey("avatar_version")
        val PLATFORMS = stringPreferencesKey("platforms")
        val COMM_GOJEK = intPreferencesKey("comm_gojek")
        val COMM_GRAB = intPreferencesKey("comm_grab")
        val COMM_MAXIM = intPreferencesKey("comm_maxim")
        val SAVE_DATA = booleanPreferencesKey("save_data")
        val DAILY_TARGET = longPreferencesKey("daily_target")
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
    }
}
