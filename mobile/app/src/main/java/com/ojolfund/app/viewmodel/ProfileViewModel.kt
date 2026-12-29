package com.ojolfund.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ojolfund.app.OjolFundApplication
import com.ojolfund.app.data.local.LocalSettings
import com.ojolfund.app.data.local.LocalSettingsStore
import com.ojolfund.app.data.local.StoredProfile
import com.ojolfund.app.data.repository.AuthRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Data akun untuk layar Profil. Null = belum tersimpan (sesi lama sebelum fitur ini, atau belum login). */
class ProfileViewModel(private val repository: AuthRepository, private val settingsStore: LocalSettingsStore) :
    ViewModel() {

    val profile: StateFlow<StoredProfile?> =
        repository.profile.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Pengaturan yang hanya ada di HP ini (nomor WA, area, platform, komisi, target harian). */
    val settings: StateFlow<LocalSettings> =
        settingsStore.flow.stateIn(viewModelScope, SharingStarted.Eagerly, LocalSettings())

    fun updateSettings(transform: (LocalSettings) -> LocalSettings) {
        viewModelScope.launch { settingsStore.update(transform) }
    }

    /** Nama dan email disimpan di HP ini; backend belum punya `PUT /auth/me`. */
    fun saveProfile(name: String, email: String, phone: String, area: String, avatarChanged: Boolean) {
        viewModelScope.launch {
            repository.updateProfile(name.trim(), email.trim())
            settingsStore.update {
                it.copy(
                    phone = phone.trim(),
                    area = area.trim(),
                    avatarVersion = if (avatarChanged) System.currentTimeMillis() else it.avatarVersion
                )
            }
        }
    }

    /** Hapus pengaturan lokal saat keluar akun agar tidak terbawa ke akun berikutnya. */
    fun clearLocal() {
        viewModelScope.launch { settingsStore.clear() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as OjolFundApplication
                ProfileViewModel(app.container.authRepository, app.container.localSettingsStore)
            }
        }
    }
}
