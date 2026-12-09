package com.example.snaptask

import com.example.snaptask.data.network.ChangePasswordRequest
import com.example.snaptask.data.network.LoginRequest
import com.example.snaptask.data.network.RefreshTokenRequest
import com.example.snaptask.data.network.RegisterRequest
import com.example.snaptask.data.network.UpdateProfileRequest
import com.example.snaptask.viewmodel.AuthUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class AuthModelsTest {

    @Test
    fun `auth ui state defaults are clean`() {
        val state = AuthUiState()
        assertFalse(state.isLoading)
        assertFalse(state.isLoggedIn)
        assertFalse(state.isOnboardingDone)
        assertFalse(state.hasSeenIntro)
        assertNull(state.error)
        assertNull(state.userName)
        assertNull(state.userEmail)
    }

    @Test
    fun `auth request dtos preserve fields cleanly`() {
        val login = LoginRequest("user@example.com", "Secret123!")
        val register = RegisterRequest("user@example.com", "Secret123!", "Alex")
        val refresh = RefreshTokenRequest("refresh_tok_123")
        val change = ChangePasswordRequest("OldPass123!", "NewPass123!")
        val updateProfile = UpdateProfileRequest("Alex Updated")

        assertEquals("user@example.com", login.email)
        assertEquals("android", login.deviceName)
        assertEquals("Alex", register.name)
        assertEquals("refresh_tok_123", refresh.refreshToken)
        assertEquals("NewPass123!", change.newPassword)
        assertEquals("Alex Updated", updateProfile.name)
    }
}
