package com.example.snaptask

import com.example.snaptask.data.network.ChangePasswordRequest
import com.example.snaptask.data.network.ForgotPasswordRequest
import com.example.snaptask.data.network.ResetPasswordRequest
import com.example.snaptask.data.network.VerifyEmailOtpRequest
import com.example.snaptask.data.network.VerifyResetOtpRequest
import com.example.snaptask.viewmodel.AuthUiState
import com.example.snaptask.viewmodel.ForgotPasswordStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthModelsTest {

    @Test
    fun `auth ui state defaults are clean`() {
        val state = AuthUiState()
        assertEquals(ForgotPasswordStep.EmailInput, state.forgotStep)
        assertNull(state.pendingVerificationEmail)
        assertNull(state.resetToken)
        assertNull(state.changePasswordSuccess)
    }

    @Test
    fun `auth request dtos preserve trimmed fields`() {
        val verifyEmail = VerifyEmailOtpRequest("user@example.com", "123456")
        val forgot = ForgotPasswordRequest("user@example.com")
        val verifyReset = VerifyResetOtpRequest("user@example.com", "654321")
        val reset = ResetPasswordRequest("user@example.com", "tok123", "NewPass123!", "NewPass123!")
        val change = ChangePasswordRequest("OldPass123!", "NewPass123!", "NewPass123!")

        assertEquals("123456", verifyEmail.otp)
        assertEquals("user@example.com", forgot.email)
        assertEquals("654321", verifyReset.otp)
        assertEquals(reset.newPassword, reset.confirmPassword)
        assertEquals(change.newPassword, change.confirmPassword)
    }
}
