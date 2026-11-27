package com.example.ui.components

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import com.example.R

private const val ACTION_PIP_TOGGLE_PLAY_PAUSE = "com.example.action.PIP_TOGGLE_PLAY_PAUSE"
private const val ACTION_PIP_TOGGLE_MUTE = "com.example.action.PIP_TOGGLE_MUTE"
private const val REQ_PIP_PLAY_PAUSE = 4101
private const val REQ_PIP_MUTE = 4102

private fun Context.findComponentActivity(): ComponentActivity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is ComponentActivity) return current
        current = current.baseContext
    }
    return null
}

fun isPipSupported(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    return try {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    } catch (_: Throwable) {
        false
    }
}

/**
 * Android requires PiP aspect ratios to stay strictly within [1 / 2.39, 2.39]
 * (otherwise setPictureInPictureParams / enterPictureInPictureMode throws IllegalArgumentException).
 */
internal fun safePipAspectRatio(width: Int, height: Int): Rational {
    if (width <= 0 || height <= 0) return Rational(16, 9)
    val ratio = width.toFloat() / height.toFloat()
    return when {
        ratio < 0.45f -> Rational(9, 16)
        ratio > 2.35f -> Rational(21, 9)
        else -> Rational(width, height)
    }
}

@OptIn(UnstableApi::class)
@RequiresApi(Build.VERSION_CODES.O)
internal fun buildPipParams(
    context: Context,
    controller: BroadcastPlayerController,
    autoEnterEnabled: Boolean,
    sourceRectHint: Rect?
): PictureInPictureParams {
    val aspect = safePipAspectRatio(controller.videoWidth, controller.videoHeight)
    val actions = listOf(
        createPipRemoteAction(
            context = context,
            action = ACTION_PIP_TOGGLE_PLAY_PAUSE,
            requestCode = REQ_PIP_PLAY_PAUSE,
            iconRes = if (controller.isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play,
            title = if (controller.isPlaying) "توقف" else "پخش"
        ),
        createPipRemoteAction(
            context = context,
            action = ACTION_PIP_TOGGLE_MUTE,
            requestCode = REQ_PIP_MUTE,
            iconRes = if (controller.isMuted) R.drawable.ic_pip_volume_off else R.drawable.ic_pip_volume_on,
            title = if (controller.isMuted) "وصل صدا" else "قطع صدا"
        )
    )

    val builder = PictureInPictureParams.Builder()
        .setAspectRatio(aspect)
        .setActions(actions)

    if (sourceRectHint != null && sourceRectHint.width() > 0 && sourceRectHint.height() > 0) {
        builder.setSourceRectHint(sourceRectHint)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        builder.setAutoEnterEnabled(autoEnterEnabled)
        builder.setSeamlessResizeEnabled(true)
    }

    return builder.build()
}

@RequiresApi(Build.VERSION_CODES.O)
private fun createPipRemoteAction(
    context: Context,
    action: String,
    requestCode: Int,
    iconRes: Int,
    title: String
): RemoteAction {
    val intent = Intent(action).setPackage(context.packageName)
    val pendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    return RemoteAction(
        Icon.createWithResource(context, iconRes),
        title,
        title,
        pendingIntent
    )
}

@OptIn(UnstableApi::class)
fun enterBroadcastPipMode(
    context: Context,
    controller: BroadcastPlayerController
): Boolean {
    if (!isPipSupported(context)) return false
    val activity = context.findComponentActivity() ?: return false
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    return try {
        controller.controlsVisible = false
        controller.showFullscreenQualityMenu = false
        val params = buildPipParams(
            context = context,
            controller = controller,
            autoEnterEnabled = false,
            sourceRectHint = controller.videoBoundsInWindow
        )
        activity.enterPictureInPictureMode(params)
    } catch (_: Throwable) {
        false
    }
}

@Composable
fun rememberIsInPipMode(): Boolean {
    val context = LocalContext.current
    val activity = remember(context) { context.findComponentActivity() }
    var isInPipMode by remember(activity) {
        mutableStateOf(
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                activity?.isInPictureInPictureMode == true
        )
    }

    DisposableEffect(activity) {
        if (activity == null) {
            onDispose {}
        } else {
            val listener = Consumer<PictureInPictureModeChangedInfo> { info ->
                isInPipMode = info.isInPictureInPictureMode
            }
            activity.addOnPictureInPictureModeChangedListener(listener)
            onDispose {
                activity.removeOnPictureInPictureModeChangedListener(listener)
            }
        }
    }

    return isInPipMode
}

/**
 * Keeps Android PiP parameters, Android 12+ auto-enter, pre-Android 12 onUserLeaveHint,
 * and floating-window Play/Pause & Mute RemoteActions synchronized with the active video player.
 */
@OptIn(UnstableApi::class)
@Composable
fun BroadcastPipIntegrationEffect(
    controller: BroadcastPlayerController,
    shouldAutoEnterPip: Boolean
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findComponentActivity() }
    val supported = remember(context) { isPipSupported(context) }
    val currentShouldAutoEnter by rememberUpdatedState(shouldAutoEnterPip)

    // Register dynamic receiver for PiP floating-window Play/Pause and Mute actions
    DisposableEffect(context, controller, supported) {
        if (!supported) {
            onDispose {}
        } else {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    when (intent?.action) {
                        ACTION_PIP_TOGGLE_PLAY_PAUSE -> controller.togglePlayPause()
                        ACTION_PIP_TOGGLE_MUTE -> controller.toggleMute()
                    }
                }
            }
            val filter = IntentFilter().apply {
                addAction(ACTION_PIP_TOGGLE_PLAY_PAUSE)
                addAction(ACTION_PIP_TOGGLE_MUTE)
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            onDispose {
                try {
                    context.unregisterReceiver(receiver)
                } catch (_: Throwable) {
                }
            }
        }
    }

    // Keep system PictureInPictureParams synchronized (auto-enter on API 31+, sourceRectHint, remote action icons)
    LaunchedEffect(
        activity,
        supported,
        shouldAutoEnterPip,
        controller.isPlaying,
        controller.isMuted,
        controller.videoWidth,
        controller.videoHeight,
        controller.videoBoundsInWindow
    ) {
        if (!supported || activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return@LaunchedEffect
        }
        try {
            val params = buildPipParams(
                context = activity,
                controller = controller,
                autoEnterEnabled = shouldAutoEnterPip,
                sourceRectHint = if (shouldAutoEnterPip) controller.videoBoundsInWindow else null
            )
            activity.setPictureInPictureParams(params)
        } catch (_: Throwable) {
        }
    }

    // Pre-Android 12 (API 26..30): enter PiP automatically when user presses Home / switches apps while watching
    DisposableEffect(activity, supported, controller) {
        if (!supported ||
            activity == null ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            onDispose {}
        } else {
            val onUserLeaveHint = Runnable {
                if (currentShouldAutoEnter) {
                    enterBroadcastPipMode(activity, controller)
                }
            }
            activity.addOnUserLeaveHintListener(onUserLeaveHint)
            onDispose {
                activity.removeOnUserLeaveHintListener(onUserLeaveHint)
            }
        }
    }
}

/**
 * Clean, distraction-free full-window video surface shown exclusively while the Activity
 * is in Android Picture-in-Picture mode.
 */
@OptIn(UnstableApi::class)
@Composable
fun PictureInPictureVideoStage(
    controller: BroadcastPlayerController,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("pip_video_stage")
    ) {
        ExoPlayerViewBox(
            player = controller.exoPlayer,
            useController = false,
            keepScreenOn = true,
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT,
            modifier = Modifier.fillMaxSize()
        )
    }
}
