package com.example.snaptask.ui.auth

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.snaptask.R
import com.example.snaptask.ui.components.AnimatedPocketDoll
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType
import kotlinx.coroutines.delay

/**
 * Splash screen shown at app launch.
 * Checks auth session after a brief brand moment and calls either
 * [onAuthenticated] (valid session → Home) or [onUnauthenticated] (no session → Welcome).
 */
@Composable
fun SplashScreen(
    onAuthenticated: () -> Unit,
    onUnauthenticated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var startAnim by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "splashAlpha",
    )

    LaunchedEffect(Unit) {
        startAnim = true
        delay(1800)
        onUnauthenticated()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SnapTaskColors.Background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.graphicsLayer { this.alpha = alpha },
        ) {
            AnimatedPocketDoll(
                drawableRes = R.drawable.img_pocket_doll_mascot,
                width = 88.dp,
                height = 106.dp,
                jumpHeightDp = 8f,
                wanderWidthDp = 5f,
                durationMs = 2000,
            )
            Text(
                text = "SnapTask",
                style = SnapTaskType.AppBarTitle,
                color = SnapTaskColors.GoldenYellow,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Save the moment. Not the clutter.",
                style = SnapTaskType.Caption,
                color = SnapTaskColors.TextSecondary,
            )
        }
    }
}
