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
import com.ojolfund.app.data.remote.dto.UserDto
import com.ojolfund.app.data.repository.AuthRepository
import com.ojolfund.app.data.repository.AuthResult
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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

    /** Muat profil dari server; nomor WhatsApp dan area disalin ke penyimpanan lokal sebagai cache. */
    fun refresh() {
        viewModelScope.launch {
            val result = repository.loadMe()
            if (result is AuthResult.Success) cacheContact(result.data)
        }
    }

    /** Simpan nama, nomor WhatsApp, dan area ke server; [avatarJpeg] (bila ada) diunggah setelahnya. */
    fun saveProfile(name: String, phone: String, area: String, avatarJpeg: ByteArray?, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            when (val result = repository.updateMe(name, phone, area)) {
                is AuthResult.Failure -> onResult(result.message)
                is AuthResult.Success -> {
                    cacheContact(result.data)
                    if (avatarJpeg == null) return@launch onResult(null)
                    when (val upload = repository.uploadAvatar(avatarJpeg)) {
                        is AuthResult.Success -> {
                            cacheContact(upload.data)
                            settingsStore.update { it.copy(avatarVersion = System.currentTimeMillis()) }
                            onResult(null)
                        }
                        is AuthResult.Failure ->
                            onResult("Profil tersimpan, tetapi foto gagal diunggah: ${upload.message}")
                    }
                }
            }
        }
    }

    /** [onResult] menerima null bila berhasil, atau pesan galat dari server. */
    fun changePassword(current: String, new: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            onResult((repository.changePassword(current, new) as? AuthResult.Failure)?.message)
        }
    }

    private suspend fun cacheContact(user: UserDto) {
        settingsStore.update {
            it.copy(
                phone = user.phone.orEmpty(),
                area = user.areaNarik.orEmpty(),
                avatarUrl = user.avatarUrl.orEmpty()
            )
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
