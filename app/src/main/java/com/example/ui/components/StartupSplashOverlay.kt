package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.airbnb.lottie.AsyncUpdates
import com.airbnb.lottie.RenderMode
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCancellationBehavior
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R
import com.example.ui.viewmodel.AppStartupState
import com.example.ui.viewmodel.StartupPhase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private val SplashSolidBackground = Color(0xFF1C1C1C)

@Composable
fun StartupSplashOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
    startupState: AppStartupState = AppStartupState(
        phase = StartupPhase.READY,
        splashVisible = visible,
        completedSteps = 3,
        totalSteps = 3
    ),
    onRetry: () -> Unit = {},
    onContinueOffline: () -> Unit = {},
    onReadyTransitionComplete: () -> Unit = {}
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(durationMillis = 0)),
        exit = fadeOut(
            animationSpec = tween(
                durationMillis = 280,
                easing = FastOutSlowInEasing
            )
        ),
        modifier = modifier
    ) {
        val compositionResult = rememberLottieComposition(
            LottieCompositionSpec.RawRes(R.raw.bein_splash)
        )
        val composition = compositionResult.value
        val lottieState = animateLottieCompositionAsState(
            composition = composition,
            isPlaying = visible && composition != null,
            iterations = 1,
            speed = 1f,
            restartOnPlay = false,
            ignoreSystemAnimatorScale = true,
            cancellationBehavior = LottieCancellationBehavior.Immediately
        )

        var hasCompleted by remember { mutableStateOf(false) }

        fun completeOnce() {
            if (!hasCompleted) {
                hasCompleted = true
                onReadyTransitionComplete()
            }
        }

        // Observe Lottie completion via snapshotFlow so reading progress NEVER recomposes this composable per frame
        LaunchedEffect(composition) {
            if (composition == null) return@LaunchedEffect
            var hasStarted = false
            snapshotFlow {
                Triple(lottieState.isPlaying, lottieState.isAtEnd, lottieState.progress)
            }.collectLatest { (isPlaying, isAtEnd, progress) ->
                if (isPlaying) {
                    hasStarted = true
                }
                if (hasStarted && !isPlaying && (isAtEnd || progress >= 0.999f)) {
                    completeOnce()
                }
            }
        }

        // Safety fallback: never stall if composition fails to decode or playback is interrupted
        LaunchedEffect(compositionResult.isFailure) {
            if (compositionResult.isFailure) {
                delay(200L)
                completeOnce()
            }
        }

        LaunchedEffect(Unit) {
            delay(5_500L)
            completeOnce()
        }

        val brandDescription = stringResource(R.string.cd_brand_logo)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SplashSolidBackground)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("app_startup_loading"),
            contentAlignment = Alignment.Center
        ) {
            LottieAnimation(
                composition = composition,
                progress = { lottieState.progress },
                contentScale = ContentScale.Fit,
                alignment = Alignment.Center,
                renderMode = RenderMode.HARDWARE,
                asyncUpdates = AsyncUpdates.ENABLED,
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = brandDescription }
                    .testTag("splash_animated_logo")
            )
        }
    }
}
