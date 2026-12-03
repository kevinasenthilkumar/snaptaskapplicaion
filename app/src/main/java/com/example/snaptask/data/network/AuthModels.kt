package com.example.snaptask.data.network

import com.google.gson.annotations.SerializedName

data class LoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("device_name") val deviceName: String = "android",
)

data class RegisterRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("name") val name: String,
)

data class RegisterPendingResponse(
    @SerializedName("requires_verification") val requiresVerification: Boolean = true,
    @SerializedName("email") val email: String,
    @SerializedName("expires_in_seconds") val expiresInSeconds: Int = 300,
    @SerializedName("user") val user: UserDto? = null,
)

data class VerifyEmailOtpRequest(
    @SerializedName("email") val email: String,
    @SerializedName("otp") val otp: String,
    @SerializedName("device_name") val deviceName: String = "android",
)

data class ResendOtpRequest(
    @SerializedName("email") val email: String,
)

data class ForgotPasswordRequest(
    @SerializedName("email") val email: String,
)

data class ForgotPasswordResponse(
    @SerializedName("email") val email: String,
    @SerializedName("expires_in_seconds") val expiresInSeconds: Int = 300,
)

data class VerifyResetOtpRequest(
    @SerializedName("email") val email: String,
    @SerializedName("otp") val otp: String,
)

data class VerifyResetOtpResponse(
    @SerializedName("email") val email: String,
    @SerializedName("reset_token") val resetToken: String,
)

data class ResetPasswordRequest(
    @SerializedName("email") val email: String,
    @SerializedName("reset_token") val resetToken: String,
    @SerializedName("new_password") val newPassword: String,
    @SerializedName("confirm_password") val confirmPassword: String,
)

data class AuthResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String,
    @SerializedName("token_type") val tokenType: String? = "Bearer",
    @SerializedName("expires_in") val expiresIn: Int,
    @SerializedName("user") val user: UserDto,
)

data class UserDto(
    @SerializedName("id") val id: Long,
    @SerializedName("email") val email: String,
    @SerializedName("name") val name: String,
    @SerializedName("avatar_url") val avatarUrl: String?,
    @SerializedName("status") val status: String,
    @SerializedName("email_verified_at") val emailVerifiedAt: String? = null,
    @SerializedName("created_at") val createdAt: String,
)

data class RefreshTokenRequest(
    @SerializedName("refresh_token") val refreshToken: String,
)

data class ChangePasswordRequest(
    @SerializedName("current_password") val currentPassword: String,
    @SerializedName("new_password") val newPassword: String,
    @SerializedName("confirm_password") val confirmPassword: String,
)

data class UpdateProfileRequest(
    @SerializedName("name") val name: String,
    @SerializedName("avatar_url") val avatarUrl: String? = null,
)
