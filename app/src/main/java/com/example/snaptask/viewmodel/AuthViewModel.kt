package com.example.snaptask.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.snaptask.data.network.Resource
import com.example.snaptask.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ForgotPasswordStep {
    EmailInput,
    OtpVerification,
    NewPassword,
    Completed,
}

data class AuthUiState(
    val isLoading: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isOnboardingDone: Boolean = false,
    val hasSeenIntro: Boolean = false,
    val error: String? = null,
    val infoMessage: String? = null,
    val userName: String? = null,
    val userEmail: String? = null,
    // Registration email OTP state
    val pendingVerificationEmail: String? = null,
    // Forgot password state
    val forgotStep: ForgotPasswordStep = ForgotPasswordStep.EmailInput,
    val forgotEmail: String = "",
    val resetToken: String? = null,
    val loginSuccessBanner: String? = null,
    // Change password state
    val changePasswordSuccess: String? = null,
)

class AuthViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init { checkSession() }

    private fun checkSession() {
        viewModelScope.launch {
            val loggedIn = authRepository.isLoggedIn()
            val onboardingDone = authRepository.isOnboardingDone()
            val introSeen = authRepository.hasSeenIntro()
            val savedName = authRepository.getSavedUserName()
            val savedEmail = authRepository.getSavedUserEmail()
            _uiState.value = _uiState.value.copy(
                isLoggedIn = loggedIn,
                isOnboardingDone = onboardingDone,
                hasSeenIntro = introSeen,
                userName = savedName,
                userEmail = savedEmail,
            )
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, loginSuccessBanner = null)
            when (val result = authRepository.login(email, password)) {
                is Resource.Success -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoggedIn = true,
                    userName = result.data.user.name,
                    userEmail = result.data.user.email,
                )
                is Resource.Error -> {
                    val unverified = result.errorCode == "EMAIL_NOT_VERIFIED"
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = result.message,
                        pendingVerificationEmail = if (unverified) email.trim().lowercase() else _uiState.value.pendingVerificationEmail,
                    )
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun register(name: String, email: String, password: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, infoMessage = null)
            when (val result = authRepository.register(name, email, password)) {
                is Resource.Success -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    pendingVerificationEmail = result.data.email,
                    infoMessage = "A 6-digit verification OTP has been sent to ${result.data.email}. It expires in 5 minutes.",
                )
                is Resource.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.message,
                )
                is Resource.Loading -> Unit
            }
        }
    }

    fun verifyRegistrationOtp(otp: String) {
        val email = _uiState.value.pendingVerificationEmail ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, infoMessage = null)
            when (val result = authRepository.verifyEmailOtp(email, otp)) {
                is Resource.Success -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoggedIn = true,
                    pendingVerificationEmail = null,
                    userName = result.data.user.name,
                    userEmail = result.data.user.email,
                    infoMessage = null,
                )
                is Resource.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.message,
                )
                is Resource.Loading -> Unit
            }
        }
    }

    fun resendRegistrationOtp() {
        val email = _uiState.value.pendingVerificationEmail ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, infoMessage = null)
            when (val result = authRepository.resendVerificationOtp(email)) {
                is Resource.Success -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    infoMessage = "A new verification OTP has been sent to ${result.data.email}.",
                )
                is Resource.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.message,
                )
                is Resource.Loading -> Unit
            }
        }
    }

    fun clearPendingVerification() {
        _uiState.value = _uiState.value.copy(
            pendingVerificationEmail = null,
            error = null,
            infoMessage = null,
        )
    }

    fun requestForgotPasswordOtp(email: String) {
        val normalized = email.trim()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, infoMessage = null)
            when (val result = authRepository.forgotPassword(normalized)) {
                is Resource.Success -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    forgotStep = ForgotPasswordStep.OtpVerification,
                    forgotEmail = result.data.email,
                    infoMessage = "A 6-digit OTP has been sent to ${result.data.email}. Valid for 5 minutes.",
                )
                is Resource.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.message,
                )
                is Resource.Loading -> Unit
            }
        }
    }

    fun resendForgotPasswordOtp() {
        val email = _uiState.value.forgotEmail
        if (email.isBlank()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, infoMessage = null)
            when (val result = authRepository.forgotPassword(email)) {
                is Resource.Success -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    infoMessage = "A new 6-digit OTP has been sent to ${result.data.email}.",
                )
                is Resource.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.message,
                )
                is Resource.Loading -> Unit
            }
        }
    }

    fun verifyForgotPasswordOtp(otp: String) {
        val email = _uiState.value.forgotEmail
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, infoMessage = null)
            when (val result = authRepository.verifyForgotPasswordOtp(email, otp)) {
                is Resource.Success -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    forgotStep = ForgotPasswordStep.NewPassword,
                    resetToken = result.data.resetToken,
                    infoMessage = "OTP verified. Please choose your new password.",
                )
                is Resource.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.message,
                )
                is Resource.Loading -> Unit
            }
        }
    }

    fun resetForgotPassword(newPassword: String, confirmPassword: String) {
        val email = _uiState.value.forgotEmail
        val resetToken = _uiState.value.resetToken
        if (resetToken.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(error = "OTP verification required first.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, infoMessage = null)
            when (val result = authRepository.resetPassword(email, resetToken, newPassword, confirmPassword)) {
                is Resource.Success -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    forgotStep = ForgotPasswordStep.Completed,
                    resetToken = null,
                    loginSuccessBanner = "Password reset successful. Sign in with your new password.",
                    infoMessage = result.data,
                )
                is Resource.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.message,
                )
                is Resource.Loading -> Unit
            }
        }
    }

    fun resetForgotPasswordFlow() {
        _uiState.value = _uiState.value.copy(
            forgotStep = ForgotPasswordStep.EmailInput,
            forgotEmail = "",
            resetToken = null,
            error = null,
            infoMessage = null,
        )
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                error = null,
                changePasswordSuccess = null,
            )
            when (val result = authRepository.changePassword(currentPassword, newPassword, confirmPassword)) {
                is Resource.Success -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    changePasswordSuccess = result.data,
                )
                is Resource.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.message,
                )
                is Resource.Loading -> Unit
            }
        }
    }

    fun clearChangePasswordState() {
        _uiState.value = _uiState.value.copy(
            error = null,
            changePasswordSuccess = null,
        )
    }

    fun clearLoginSuccessBanner() {
        _uiState.value = _uiState.value.copy(loginSuccessBanner = null)
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _uiState.value = AuthUiState(isLoggedIn = false)
        }
    }

    fun setOnboardingDone() {
        viewModelScope.launch {
            authRepository.setOnboardingDone()
            _uiState.value = _uiState.value.copy(isOnboardingDone = true)
        }
    }

    fun setIntroSeen() {
        viewModelScope.launch {
            authRepository.setIntroSeen()
            _uiState.value = _uiState.value.copy(hasSeenIntro = true)
        }
    }

    fun clearError() { _uiState.value = _uiState.value.copy(error = null) }

    class Factory(private val repository: AuthRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AuthViewModel(repository) as T
    }
}
