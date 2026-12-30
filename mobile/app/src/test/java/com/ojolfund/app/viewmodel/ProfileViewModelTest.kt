package com.ojolfund.app.viewmodel

import com.ojolfund.app.data.local.LocalSettings
import com.ojolfund.app.data.local.LocalSettingsStore
import com.ojolfund.app.data.local.StoredProfile
import com.ojolfund.app.data.local.TokenStore
import com.ojolfund.app.data.remote.AuthApiService
import com.ojolfund.app.data.repository.AuthRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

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
}
