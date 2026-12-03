package com.example.snaptask.ui.auth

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

@Composable
fun VerifyEmailScreen(
    email: String,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    infoMessage: String? = null,
    onBack: () -> Unit,
    onVerifyOtp: (otp: String) -> Unit,
    onResendOtp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    var otp by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SnapTaskColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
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
                Text("EMAIL VERIFICATION", style = SnapTaskType.Eyebrow, color = SnapTaskColors.GoldenYellow)
            }

            Text(
                text = "Verify your\nemail address.",
                style = TextStyle(
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 36.sp,
                    lineHeight = 44.sp,
                ),
                color = SnapTaskColors.TextPrimary,
            )

            Text(
                text = "Enter the 6-digit verification code sent to $email. Your account will be activated only after OTP confirmation.",
                style = SnapTaskType.Body,
                color = SnapTaskColors.TextSecondary,
            )

            if (infoMessage != null) {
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

            AuthTextField(
                value = otp,
                onValueChange = { next ->
                    val digits = next.filter { it.isDigit() }.take(6)
                    otp = digits
                    localError = null
                },
                label = "6-digit OTP",
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
                onImeAction = {
                    focusManager.clearFocus()
                    if (otp.length == 6) onVerifyOtp(otp)
                },
            )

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
                SnapTaskPrimaryButton(
                    label = "Verify email",
                    onClick = {
                        focusManager.clearFocus()
                        if (otp.trim().length != 6) {
                            localError = "Please enter the 6-digit OTP from your email"
                        } else {
                            localError = null
                            onVerifyOtp(otp.trim())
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
        }
    }
}
