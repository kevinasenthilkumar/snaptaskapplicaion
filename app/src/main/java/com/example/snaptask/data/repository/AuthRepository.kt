package com.example.snaptask.data.repository

import com.example.snaptask.data.local.AppDatabase
import com.example.snaptask.data.local.PreferencesManager
import com.example.snaptask.data.network.*
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import retrofit2.Response

class AuthRepository(
    private val apiService: ApiService,
    private val prefsManager: PreferencesManager,
    private val database: AppDatabase,
) {
    suspend fun login(email: String, password: String): Resource<AuthResponse> {
        return try {
            val response = apiService.login(LoginRequest(email.trim(), password))
            if (response.isSuccessful && response.body()?.success == true) {
                val authData = response.body()!!.data!!
                prefsManager.saveAuthData(authData.accessToken, authData.refreshToken, authData.user)
                Resource.Success(authData)
            } else {
                val (msg, errCode) = parseError(response)
                Resource.Error(msg, errorCode = errCode)
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Network error")
        }
    }

    suspend fun register(name: String, email: String, password: String): Resource<RegisterPendingResponse> {
        return try {
            val response = apiService.register(RegisterRequest(email.trim(), password, name.trim()))
            if (response.isSuccessful && response.body()?.success == true) {
                val pending = response.body()!!.data!!
                Resource.Success(pending)
            } else {
                val (msg, errCode) = parseError(response)
                Resource.Error(msg, errorCode = errCode)
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Network error")
        }
    }

    suspend fun verifyEmailOtp(email: String, otp: String): Resource<AuthResponse> {
        return try {
            val response = apiService.verifyEmailOtp(VerifyEmailOtpRequest(email.trim(), otp.trim()))
            if (response.isSuccessful && response.body()?.success == true) {
                val authData = response.body()!!.data!!
                prefsManager.saveAuthData(authData.accessToken, authData.refreshToken, authData.user)
                Resource.Success(authData)
            } else {
                val (msg, errCode) = parseError(response)
                Resource.Error(msg, errorCode = errCode)
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Network error")
        }
    }

    suspend fun resendVerificationOtp(email: String): Resource<ForgotPasswordResponse> {
        return try {
            val response = apiService.resendVerificationOtp(ResendOtpRequest(email.trim()))
            if (response.isSuccessful && response.body()?.success == true) {
                Resource.Success(response.body()!!.data!!)
            } else {
                val (msg, errCode) = parseError(response)
                Resource.Error(msg, errorCode = errCode)
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Network error")
        }
    }

    suspend fun forgotPassword(email: String): Resource<ForgotPasswordResponse> {
        return try {
            val response = apiService.forgotPassword(ForgotPasswordRequest(email.trim()))
            if (response.isSuccessful && response.body()?.success == true) {
                Resource.Success(response.body()!!.data!!)
            } else {
                val (msg, errCode) = parseError(response)
                Resource.Error(msg, errorCode = errCode)
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Network error")
        }
    }

    suspend fun verifyForgotPasswordOtp(email: String, otp: String): Resource<VerifyResetOtpResponse> {
        return try {
            val response = apiService.verifyForgotPasswordOtp(VerifyResetOtpRequest(email.trim(), otp.trim()))
            if (response.isSuccessful && response.body()?.success == true) {
                Resource.Success(response.body()!!.data!!)
            } else {
                val (msg, errCode) = parseError(response)
                Resource.Error(msg, errorCode = errCode)
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Network error")
        }
    }

    suspend fun resetPassword(
        email: String,
        resetToken: String,
        newPassword: String,
        confirmPassword: String,
    ): Resource<String> {
        return try {
            val response = apiService.resetPassword(
                ResetPasswordRequest(
                    email = email.trim(),
                    resetToken = resetToken,
                    newPassword = newPassword,
                    confirmPassword = confirmPassword,
                )
            )
            if (response.isSuccessful && response.body()?.success == true) {
                Resource.Success(response.body()?.message ?: "Password reset successfully")
            } else {
                val (msg, errCode) = parseError(response)
                Resource.Error(msg, errorCode = errCode)
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Network error")
        }
    }

    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
    ): Resource<String> {
        return try {
            val response = apiService.changePassword(
                ChangePasswordRequest(
                    currentPassword = currentPassword,
                    newPassword = newPassword,
                    confirmPassword = confirmPassword,
                )
            )
            if (response.isSuccessful && response.body()?.success == true) {
                Resource.Success(response.body()?.message ?: "Password changed successfully")
            } else {
                val (msg, errCode) = parseError(response)
                Resource.Error(msg, errorCode = errCode)
            }
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Network error")
        }
    }

    private fun parseError(response: Response<*>): Pair<String, String?> {
        val bodyMsg = try {
            (response.body() as? ApiResponse<*>)?.message
        } catch (_: Exception) {
            null
        }
        return try {
            val errorJson = response.errorBody()?.string()
            if (!errorJson.isNullOrBlank()) {
                val jsonObject = JsonParser.parseString(errorJson).asJsonObject
                val errCode = if (jsonObject.has("error_code") && !jsonObject.get("error_code").isJsonNull) {
                    jsonObject.get("error_code").asString
                } else null

                if (jsonObject.has("errors") && jsonObject.get("errors").isJsonObject) {
                    val errorsObj = jsonObject.getAsJsonObject("errors")
                    val firstKey = errorsObj.keySet().firstOrNull()
                    if (firstKey != null) {
                        val element = errorsObj.get(firstKey)
                        if (element.isJsonArray && element.asJsonArray.size() > 0) {
                            return element.asJsonArray.get(0).asString to errCode
                        }
                    }
                }
                if (jsonObject.has("message") && !jsonObject.get("message").isJsonNull) {
                    return jsonObject.get("message").asString to errCode
                }
            }
            (bodyMsg ?: "Request failed (${response.code()})") to null
        } catch (_: Exception) {
            (bodyMsg ?: "Request failed (${response.code()})") to null
        }
    }

    /**
     * Complete Unified Logout:
     * 1. Calls backend logout/revoke endpoint (swallows network failures)
     * 2. Clears stored tokens and preferences from DataStore
     * 3. Clears Room database tables so user B never sees user A's screenshots
     */
    suspend fun logout(): Resource<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                apiService.logout()
            } catch (_: Exception) {
                // Ignore network failure when revoking token on server
            } finally {
                prefsManager.clearAuthData()
                try {
                    database.clearAllTables()
                } catch (_: Exception) {
                }
            }
            Resource.Success(Unit)
        }
    }

    suspend fun isLoggedIn(): Boolean = prefsManager.isLoggedIn.first()
    suspend fun isOnboardingDone(): Boolean = prefsManager.onboardingDone.first()
    suspend fun setOnboardingDone() = prefsManager.setOnboardingDone()
    suspend fun hasSeenIntro(): Boolean = prefsManager.introSeen.first()
    suspend fun setIntroSeen() = prefsManager.setIntroSeen()
    suspend fun getSavedUserName(): String? = prefsManager.userName.first()
    suspend fun getSavedUserEmail(): String? = prefsManager.userEmail.first()
    val introSeen: Flow<Boolean> = prefsManager.introSeen
}
