package com.example.snaptask.ui.auth

import android.util.Patterns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.snaptask.R
import com.example.snaptask.ui.components.SnapTaskPrimaryButton
import com.example.snaptask.ui.components.SnapTaskSecondaryButton
import com.example.snaptask.ui.theme.InterFamily
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType
import com.example.snaptask.viewmodel.ForgotPasswordStep

@Composable
fun ForgotPasswordScreen(
    step: ForgotPasswordStep,
    registeredEmail: String,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    infoMessage: String? = null,
    onBack: () -> Unit,
    onSendOtp: (email: String) -> Unit,
    onVerifyOtp: (otp: String) -> Unit,
    onResendOtp: () -> Unit,
    onResetPassword: (newPassword: String, confirmPassword: String) -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    var emailInput by remember { mutableStateOf(registeredEmail) }
    var otpInput by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SnapTaskColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // App bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_scan_line),
                contentDescription = null,
                colorFilter = ColorFilter.tint(SnapTaskColors.GoldenYellow),
                modifier = Modifier.size(22.dp),
            )
            Text("SnapTask", style = SnapTaskType.AppBarTitle, color = SnapTaskColors.GoldenYellow)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onBack)
                    .padding(4.dp),
            ) {
                Text(
                    "Back",
                    style = TextStyle(fontFamily = InterFamily, fontSize = 14.sp),
                    color = SnapTaskColors.TextSecondary,
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_sparkles_eyebrow),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(SnapTaskColors.GoldenYellow),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = when (step) {
                        ForgotPasswordStep.EmailInput -> "FORGOT PASSWORD"
                        ForgotPasswordStep.OtpVerification -> "VERIFY OTP"
                        ForgotPasswordStep.NewPassword -> "RESET PASSWORD"
                        ForgotPasswordStep.Completed -> "PASSWORD UPDATED"
                    },
                    style = SnapTaskType.Eyebrow,
                    color = SnapTaskColors.GoldenYellow,
                )
            }

            Text(
                text = when (step) {
                    ForgotPasswordStep.EmailInput -> "Recover your\naccount."
                    ForgotPasswordStep.OtpVerification -> "Enter the\n6-digit code."
                    ForgotPasswordStep.NewPassword -> "Create a new\npassword."
                    ForgotPasswordStep.Completed -> "Password reset\nsuccessful."
                },
                style = TextStyle(
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 36.sp,
                    lineHeight = 44.sp,
                ),
                color = SnapTaskColors.TextPrimary,
            )

            Text(
                text = when (step) {
                    ForgotPasswordStep.EmailInput -> "Enter the email address you used to register with SnapTask. We will send a 6-digit verification code."
                    ForgotPasswordStep.OtpVerification -> "Enter the 6-digit OTP sent to $registeredEmail. It expires in 5 minutes and can only be used once."
                    ForgotPasswordStep.NewPassword -> "Choose a strong new SnapTask password for $registeredEmail."
                    ForgotPasswordStep.Completed -> "Your SnapTask password has been securely updated. You can now sign in with your new password."
                },
                style = SnapTaskType.Body,
                color = SnapTaskColors.TextSecondary,
            )

            if (infoMessage != null && step != ForgotPasswordStep.Completed) {
                val infoShape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(infoShape)
                        .background(SnapTaskColors.GoldenSoft)
                        .border(1.dp, SnapTaskColors.GoldenBorder, infoShape)
                        .padding(12.dp),
                ) {
                    Text(
                        text = infoMessage,
                        style = SnapTaskType.Caption,
                        color = SnapTaskColors.GoldenYellowLight,
                    )
                }
            }

            when (step) {
                ForgotPasswordStep.EmailInput -> {
                    AuthTextField(
                        value = emailInput,
                        onValueChange = {
                            emailInput = it
                            localError = null
                        },
                        label = "Registered email address",
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done,
                        onImeAction = {
                            focusManager.clearFocus()
                            val trimmed = emailInput.trim()
                            if (Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()) {
                                onSendOtp(trimmed)
                            }
                        },
                    )
                }

                ForgotPasswordStep.OtpVerification -> {
                    AuthTextField(
                        value = otpInput,
                        onValueChange = { next ->
                            otpInput = next.filter { it.isDigit() }.take(6)
                            localError = null
                        },
                        label = "6-digit OTP",
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                        onImeAction = {
                            focusManager.clearFocus()
                            if (otpInput.length == 6) onVerifyOtp(otpInput)
                        },
                    )
                }

                ForgotPasswordStep.NewPassword -> {
                    AuthTextField(
                        value = newPassword,
                        onValueChange = {
                            newPassword = it
                            localError = null
                        },
                        label = "New password",
                        keyboardType = KeyboardType.Password,
                        isPassword = true,
                        imeAction = ImeAction.Next,
                        onImeAction = { focusManager.moveFocus(FocusDirection.Down) },
                    )

                    AuthTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            localError = null
                        },
                        label = "Confirm password",
                        keyboardType = KeyboardType.Password,
                        isPassword = true,
                        imeAction = ImeAction.Done,
                        onImeAction = { focusManager.clearFocus() },
                    )
                }

                ForgotPasswordStep.Completed -> {
                    val successShape = RoundedCornerShape(16.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(successShape)
                            .background(SnapTaskColors.SuccessSoft)
                            .border(1.dp, SnapTaskColors.Success, successShape)
                            .padding(16.dp),
                    ) {
                        Text(
                            text = infoMessage ?: "Password reset successful. A confirmation email has been sent to $registeredEmail.",
                            style = SnapTaskType.Body,
                            color = SnapTaskColors.Success,
                        )
                    }
                }
            }

            val displayError = localError ?: errorMessage
            if (displayError != null) {
                Text(
                    text = displayError,
                    style = SnapTaskType.Caption,
                    color = SnapTaskColors.Error,
                )
            }

            Spacer(Modifier.height(4.dp))

            if (isLoading) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SnapTaskColors.GoldenYellow)
                }
            } else {
                when (step) {
                    ForgotPasswordStep.EmailInput -> {
                        SnapTaskPrimaryButton(
                            label = "Send OTP",
                            onClick = {
                                focusManager.clearFocus()
                                val trimmed = emailInput.trim()
                                localError = when {
                                    trimmed.isBlank() -> "Please enter your registered email address"
                                    !Patterns.EMAIL_ADDRESS.matcher(trimmed).matches() -> "Please enter a valid email address"
                                    else -> null
                                }
                                if (localError == null) onSendOtp(trimmed)
                            },
                        )
                    }

                    ForgotPasswordStep.OtpVerification -> {
                        SnapTaskPrimaryButton(
                            label = "Verify OTP",
                            onClick = {
                                focusManager.clearFocus()
                                if (otpInput.length != 6) {
                                    localError = "Please enter the 6-digit OTP"
                                } else {
                                    localError = null
                                    onVerifyOtp(otpInput)
                                }
                            },
                        )
                        SnapTaskSecondaryButton(
                            label = "Resend OTP",
                            onClick = {
                                localError = null
                                onResendOtp()
                            },
                        )
                    }

                    ForgotPasswordStep.NewPassword -> {
                        SnapTaskPrimaryButton(
                            label = "Save new password",
                            onClick = {
                                focusManager.clearFocus()
                                localError = when {
                                    newPassword.length < 8 -> "Password must be at least 8 characters"
                                    newPassword != confirmPassword -> "Passwords do not match"
                                    else -> null
                                }
                                if (localError == null) {
                                    onResetPassword(newPassword, confirmPassword)
                                }
                            },
                        )
                    }

                    ForgotPasswordStep.Completed -> {
                        SnapTaskPrimaryButton(
                            label = "Back to Sign in",
                            onClick = onBackToLogin,
                        )
                    }
                }
            }
        }
    }
}
