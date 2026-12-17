package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

@Volatile
private var cachedReducedMotionFlag: Boolean? = null

/**
 * Checks Android accessibility animator duration scale once and caches it to avoid repeated IPC during scrolling.
 */
@Composable
fun rememberReducedMotionEnabled(): Boolean {
    val existing = cachedReducedMotionFlag
    if (existing != null) return existing
    val context = LocalContext.current
    return remember(context) {
        val value = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Throwable) {
            false
        }
        cachedReducedMotionFlag = value
        value
    }
}

/**
 * Single shared live-pulse animation clock provided once at the root of the app so
 * dozens of live badges/cards across LazyColumns share ONE InfiniteTransition instead
 * of spawning a separate animation clock per visible row.
 */
internal val LocalSharedLivePulseStates = compositionLocalOf<Pair<State<Float>, State<Float>>?> { null }

@Composable
fun ProvideSharedLivePulseClock(
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val sharedStates: Pair<State<Float>, State<Float>> = if (reducedMotion) {
        remember { mutableFloatStateOf(1f) to mutableFloatStateOf(0.55f) }
    } else {
        val transition = rememberInfiniteTransition(label = "sharedAppLivePulse")
        val blinkState = transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.16f,
            animationSpec = infiniteRepeatable(
                animation = tween(560, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sharedAppLiveBlink"
        )
        val radarState = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1120, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sharedAppLiveRadar"
        )
        blinkState to radarState
    }
    CompositionLocalProvider(LocalSharedLivePulseStates provides sharedStates, content = content)
}

/**
 * Deferred live blink & radar animation states.
 * Uses the single root-provided clock when available so scrolling live lists allocates ZERO InfiniteTransitions.
 * IMPORTANT: Callers must read `.value` ONLY inside `Canvas {}`, `drawWithContent {}`, or `graphicsLayer {}`
 * so the surrounding composable NEVER recomposes at 60fps.
 */
@Composable
fun rememberDeferredLivePulseStates(
    label: String = "livePulse",
    minAlpha: Float = 0.14f,
    blinkDurationMs: Int = 520
): Pair<State<Float>, State<Float>> {
    LocalSharedLivePulseStates.current?.let { return it }
    val reducedMotion = rememberReducedMotionEnabled()
    if (reducedMotion) {
        return remember { mutableFloatStateOf(1f) to mutableFloatStateOf(0.55f) }
    }
    val transition = rememberInfiniteTransition(label = label)
    val blinkState = transition.animateFloat(
        initialValue = 1f,
        targetValue = minAlpha,
        animationSpec = infiniteRepeatable(
            animation = tween(blinkDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "${label}_blink"
    )
    val radarState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(blinkDurationMs * 2, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "${label}_radar"
    )
    return blinkState to radarState
}

/**
 * Lightweight zero-jank clickable modifier for scrollable cards, chips, and buttons.
 * Avoids `Modifier.composed`, per-item `collectIsPressedAsState()` coroutines, `Animatable`
 * channels, and per-card `graphicsLayer` allocations that stall LazyColumn flings.
 */
@Composable
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    enableHaptics: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val haptic = if (enableHaptics) LocalHapticFeedback.current else null
    return this.clickable(
        enabled = enabled,
        onClick = {
            haptic?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
    )
}

/**
 * Zero-jank list item container (kept API-compatible without per-item LaunchedEffect scroll stutter).
 */
@Composable
fun StaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    maxStaggerItems: Int = 8,
    content: @Composable () -> Unit
) {
    if (modifier == Modifier) {
        content()
    } else {
        Box(modifier = modifier) {
            content()
        }
    }
}

/**
 * Smooth rolling counter / score digit transition.
 */
@Composable
fun RollingScoreText(
    text: String,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    modifier: Modifier = Modifier
) {
    if (rememberReducedMotionEnabled()) {
        Text(
            text = text,
            style = style,
            color = color,
            fontWeight = fontWeight,
            modifier = modifier
        )
        return
    }

    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(tween(200)) { -it / 2 } + fadeIn(tween(160)))
                .togetherWith(slideOutVertically(tween(160)) { it / 2 } + fadeOut(tween(130)))
        },
        label = "rollingScore",
        modifier = modifier
    ) { target ->
        Text(
            text = target,
            style = style,
            color = color,
            fontWeight = fontWeight
        )
    }
}

@Composable
fun SmoothFadeVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotionEnabled()
    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(200)) + slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ) { it / 6 },
        exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(140)) + slideOutVertically(tween(140)) { it / 6 },
        modifier = modifier
    ) {
        content()
    }
}
