package com.ojolfund.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class StoredProfile(val name: String, val email: String)

/** Penyimpanan token sesi (JWT). Antarmuka dipisah agar mudah di-mock pada unit test. */
interface TokenStore {
    val tokenFlow: Flow<String?>

    /** Nama dan email akun yang sedang masuk. `GET /auth/me` hanya mengirim id dan role, jadi disimpan saat login. */
    val profileFlow: Flow<StoredProfile?>

    suspend fun getToken(): String?

    suspend fun saveToken(token: String)

    suspend fun saveProfile(name: String, email: String)

    suspend fun clear()
}

private val Context.sessionDataStore by preferencesDataStore(name = "session")

/** Implementasi berbasis Jetpack DataStore Preferences (bukan SharedPreferences biasa). */
class DataStoreTokenStore(context: Context) : TokenStore {

    private val dataStore = context.applicationContext.sessionDataStore

    override val tokenFlow: Flow<String?> = dataStore.data.map { it[KEY_TOKEN] }

    override val profileFlow: Flow<StoredProfile?> = dataStore.data.map { prefs ->
        prefs[KEY_EMAIL]?.let { StoredProfile(prefs[KEY_NAME].orEmpty(), it) }
    }

    override suspend fun getToken(): String? = tokenFlow.first()

    override suspend fun saveToken(token: String) {
        dataStore.edit { it[KEY_TOKEN] = token }
    }

    override suspend fun saveProfile(name: String, email: String) {
        dataStore.edit {
            it[KEY_NAME] = name
            it[KEY_EMAIL] = email
        }
    }

    override suspend fun clear() {
        dataStore.edit {
            it.remove(KEY_TOKEN)
            it.remove(KEY_NAME)
            it.remove(KEY_EMAIL)
        }
    }

    private companion object {
        val KEY_TOKEN = stringPreferencesKey("jwt_token")
        val KEY_NAME = stringPreferencesKey("profile_name")
        val KEY_EMAIL = stringPreferencesKey("profile_email")
    }
}
