package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.launch

@Composable
fun StartupSplashOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotionEnabled()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(if (reducedMotion) 0 else 160)),
        exit = fadeOut(tween(if (reducedMotion) 0 else 320)),
        modifier = modifier
    ) {
        val entranceScale = remember { Animatable(if (reducedMotion) 1f else 0.5f) }
        val entranceAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
        val entranceOffsetY = remember { Animatable(if (reducedMotion) 0f else 32f) }

        LaunchedEffect(reducedMotion) {
            if (!reducedMotion) {
                launch {
                    entranceScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    )
                }
                launch {
                    entranceAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
                    )
                }
                launch {
                    entranceOffsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
        }

        val pulse: Float
        val floatY: Float
        if (reducedMotion) {
            pulse = 1f
            floatY = 0f
        } else {
            val transition = rememberInfiniteTransition(label = "startupSplash")
            val animatedPulse by transition.animateFloat(
                initialValue = 0.96f,
                targetValue = 1.06f,
                animationSpec = infiniteRepeatable(
                    animation = tween(820, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "logoPulse"
            )
            val animatedFloat by transition.animateFloat(
                initialValue = -5f,
                targetValue = 5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(950, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "logoFloatY"
            )
            pulse = animatedPulse
            floatY = animatedFloat
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .testTag("app_startup_loading"),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_bein_logo),
                contentDescription = stringResource(R.string.cd_brand_logo),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(172.dp)
                    .height(62.dp)
                    .graphicsLayer {
                        val combinedScale = entranceScale.value * pulse
                        scaleX = combinedScale
                        scaleY = combinedScale
                        alpha = entranceAlpha.value
                        translationY = entranceOffsetY.value + floatY
                    }
                    .testTag("splash_animated_logo")
            )
        }
    }
}
