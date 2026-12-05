package com.example.snaptask.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val DollEase = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)

/**
 * Playful, lightweight animated mascot composable.
 * Bounces, tilts, squishes softly on landing, and hops happily when tapped
 * without interfering with layout bounds, buttons, or screen-reader focus.
 */
@Composable
fun AnimatedPocketDoll(
    @DrawableRes drawableRes: Int,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    jumpHeightDp: Float = 5.5f,
    wanderWidthDp: Float = 6f,
    durationMs: Int = 2400,
) {
    val infinite = rememberInfiniteTransition(label = "pocketDollIdle")
    val scope = rememberCoroutineScope()

    val idleJumpY by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = durationMs
                0f at 0 using DollEase
                (-jumpHeightDp) at (durationMs * 0.28f).toInt() using DollEase
                0f at (durationMs * 0.56f).toInt() using DollEase
                (-jumpHeightDp * 0.45f) at (durationMs * 0.72f).toInt() using DollEase
                0f at (durationMs * 0.88f).toInt()
                0f at durationMs
            },
        ),
        label = "dollJumpY",
    )

    val idleWanderX by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = durationMs * 2
                0f at 0 using DollEase
                wanderWidthDp at (durationMs * 0.5f).toInt() using DollEase
                0f at durationMs using DollEase
                (-wanderWidthDp) at (durationMs * 1.5f).toInt() using DollEase
                0f at durationMs * 2
            },
        ),
        label = "dollWanderX",
    )

    val idleTilt by infinite.animateFloat(
        initialValue = -3f,
        targetValue = -3f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = durationMs
                (-3f) at 0 using DollEase
                4.5f at (durationMs * 0.45f).toInt() using DollEase
                (-3f) at durationMs
            },
        ),
        label = "dollTilt",
    )

    val idleSquishY by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = durationMs
                0.95f at 0 using DollEase
                1.05f at (durationMs * 0.28f).toInt() using DollEase
                0.96f at (durationMs * 0.56f).toInt() using DollEase
                1f at durationMs
            },
        ),
        label = "dollSquishY",
    )

    // Interactive extra tap jump + wiggle
    val tapJump = remember { Animatable(0f) }
    val tapSpin = remember { Animatable(0f) }

    Image(
        painter = painterResource(drawableRes),
        contentDescription = null,
        modifier = modifier
            .size(width = width, height = height)
            .pointerInput(Unit) {
                detectTapGestures {
                    scope.launch {
                        launch {
                            tapJump.snapTo(0f)
                            tapJump.animateTo(
                                targetValue = -10f,
                                animationSpec = tween(durationMillis = 160, easing = DollEase),
                            )
                            tapJump.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                        launch {
                            tapSpin.snapTo(0f)
                            tapSpin.animateTo(
                                targetValue = 14f,
                                animationSpec = tween(durationMillis = 120),
                            )
                            tapSpin.animateTo(
                                targetValue = -10f,
                                animationSpec = tween(durationMillis = 120),
                            )
                            tapSpin.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            )
                        }
                    }
                }
            }
            .graphicsLayer {
                translationX = idleWanderX.dp.toPx()
                translationY = (idleJumpY + tapJump.value).dp.toPx()
                rotationZ = idleTilt + tapSpin.value
                scaleY = idleSquishY
                scaleX = 2f - idleSquishY
            },
    )
}
