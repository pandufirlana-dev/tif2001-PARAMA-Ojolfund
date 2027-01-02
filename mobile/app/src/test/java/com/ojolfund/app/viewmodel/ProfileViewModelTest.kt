package com.ojolfund.app.viewmodel

import com.ojolfund.app.data.local.LocalSettings
import com.ojolfund.app.data.local.LocalSettingsStore
import com.ojolfund.app.data.local.StoredProfile
import com.ojolfund.app.data.local.TokenStore
import com.ojolfund.app.data.remote.AuthApiService
import com.ojolfund.app.data.remote.dto.MeResponse
import com.ojolfund.app.data.remote.dto.UpdateMeRequest
import com.ojolfund.app.data.remote.dto.UserDto
import com.ojolfund.app.data.repository.AuthRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val stored = MutableStateFlow<StoredProfile?>(null)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun profileFollowsStoredAccountAndClearsOnLogout() = runTest(dispatcher) {
        val tokenStore = mockk<TokenStore>()
        every { tokenStore.profileFlow } returns stored
        val settingsStore = mockk<LocalSettingsStore>()
        every { settingsStore.flow } returns flowOf(LocalSettings())
        val vm = ProfileViewModel(AuthRepository(mockk<AuthApiService>(), tokenStore), settingsStore)
        advanceUntilIdle()
        assertNull(vm.profile.value)

        stored.value = StoredProfile("Rafi Alfa", "rafi@mail.com")
        advanceUntilIdle()
        assertEquals(StoredProfile("Rafi Alfa", "rafi@mail.com"), vm.profile.value)

        stored.value = null
        advanceUntilIdle()
        assertNull(vm.profile.value)
    }

    @Test
    fun saveProfileSendsToServerAndCachesContact() = runTest(dispatcher) {
        val tokenStore = mockk<TokenStore>(relaxed = true)
        every { tokenStore.profileFlow } returns stored
        val api = mockk<AuthApiService>()
        coEvery { api.updateMe(UpdateMeRequest("Rafi", "+628123456789", "Kediri")) } returns Response.success(
            MeResponse(
                "ok",
                UserDto(name = "Rafi", email = "r@mail.com", phone = "+628123456789", areaNarik = "Kediri")
            )
        )
        val settingsStore = mockk<LocalSettingsStore>(relaxed = true)
        every { settingsStore.flow } returns flowOf(LocalSettings())
        val vm = ProfileViewModel(AuthRepository(api, tokenStore), settingsStore)

        var error: String? = "belum"
        vm.saveProfile(" Rafi ", "+628123456789", "Kediri ", null) { error = it }
        advanceUntilIdle()

        assertNull(error)
        coVerify { tokenStore.saveProfile("Rafi", "r@mail.com") }
        coVerify { settingsStore.update(any()) }
    }

    @Test
    fun saveProfileUploadsAvatarAfterProfileAndReportsUploadFailure() = runTest(dispatcher) {
        val tokenStore = mockk<TokenStore>(relaxed = true)
        every { tokenStore.profileFlow } returns stored
        val api = mockk<AuthApiService>()
        val me = MeResponse("ok", UserDto(name = "Rafi", email = "r@mail.com", avatarUrl = "https://x/a.jpg"))
        coEvery { api.updateMe(any()) } returns Response.success(me)
        coEvery { api.uploadAvatar(any()) } returns Response.success(me) andThen
            Response.error(400, """{"message":"Ukuran berkas maksimal 2 MB"}""".toResponseBody())
        val settingsStore = mockk<LocalSettingsStore>(relaxed = true)
        every { settingsStore.flow } returns flowOf(LocalSettings())
        val vm = ProfileViewModel(AuthRepository(api, tokenStore), settingsStore)

        var first: String? = "belum"
        vm.saveProfile("Rafi", "", "", byteArrayOf(1, 2, 3)) { first = it }
        advanceUntilIdle()
        assertNull(first)

        var second: String? = null
        vm.saveProfile("Rafi", "", "", byteArrayOf(1, 2, 3)) { second = it }
        advanceUntilIdle()
        assertEquals("Profil tersimpan, tetapi foto gagal diunggah: Ukuran berkas maksimal 2 MB", second)
        coVerify(exactly = 2) { api.uploadAvatar(any()) }
    }

    @Test
    fun changePasswordShowsServerMessageOnWrongOldPassword() = runTest(dispatcher) {
        val tokenStore = mockk<TokenStore>()
        every { tokenStore.profileFlow } returns stored
        val api = mockk<AuthApiService>()
        val body = """{"message":"Kata sandi lama salah"}""".toResponseBody("application/json".toMediaType())
        coEvery { api.changePassword(any()) } returns Response.error(400, body)
        val settingsStore = mockk<LocalSettingsStore>()
        every { settingsStore.flow } returns flowOf(LocalSettings())
        val vm = ProfileViewModel(AuthRepository(api, tokenStore), settingsStore)

        var error: String? = null
        vm.changePassword("salah123", "baru12345") { error = it }
        advanceUntilIdle()

        assertEquals("Kata sandi lama salah", error)
    }
}
