package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutGoogleAndFirebase
import com.example.data.model.AppTab
import com.example.data.model.TeamInfo
import com.example.data.repository.LiveChatRepository
import com.example.notifications.MatchNotificationManager
import com.example.ui.components.BroadcastPipIntegrationEffect
import com.example.ui.components.BroadcastPlayerController
import com.example.ui.components.FullscreenBroadcastPlayerOverlay
import com.example.ui.components.KeepActivityScreenOnEffect
import com.example.ui.components.KhateBaziBottomBar
import com.example.ui.components.KhateBaziTopBar
import com.example.ui.components.LiveChatFeedState
import com.example.ui.components.LiveMatchChatSlideOutOverlay
import com.example.ui.components.NotificationSettingsSheet
import androidx.compose.ui.graphics.Color
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.ui.components.PictureInPictureVideoStage
import com.example.ui.components.ProvideSharedLivePulseClock
import com.example.ui.components.StadiumAtmosphericBackdrop
import com.example.ui.components.StartupSplashOverlay
import com.example.ui.components.SubscriptionProxySheet
import com.example.ui.components.TabIconWithLiveBadge
import com.example.ui.components.UserAvatarPreset
import com.example.ui.components.WatchSourceChooserSheet
import com.example.ui.components.rememberBroadcastPlayerController
import com.example.ui.components.rememberIsInPipMode
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.map
import com.example.ui.screens.BroadcastScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HighlightsScreen
import com.example.ui.screens.MatchDetailModal
import com.example.ui.screens.NewsReaderModal
import com.example.ui.screens.NewsScreen
import com.example.ui.screens.PlayerProfileSheet
import com.example.ui.screens.SarzarbStoryScreen
import com.example.ui.screens.ScoresScreen
import com.example.ui.screens.TeamProfileSheet
import com.example.ui.screens.UserAccountSheet
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.theme.KhateBaziTheme
import com.example.ui.viewmodel.LiveChatViewModel
import com.example.ui.viewmodel.SportsViewModel
import com.google.firebase.Firebase
import com.example.auth.AppUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    private val viewModel: SportsViewModel by viewModels()

    companion object {
        private val coilConfigured = AtomicBoolean(false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (coilConfigured.compareAndSet(false, true)) {
            val appCtx = applicationContext
            Coil.setImageLoader {
                ImageLoader.Builder(appCtx)
                    .memoryCache {
                        MemoryCache.Builder(appCtx)
                            .maxSizePercent(0.25)
                            .build()
                    }
                    .diskCache {
                        DiskCache.Builder()
                            .directory(File(appCtx.cacheDir, "coil_image_cache"))
                            .maxSizeBytes(80L * 1024L * 1024L)
                            .build()
                    }
                    .allowHardware(true)
                    .allowRgb565(true)
                    .respectCacheHeaders(false)
                    .crossfade(false)
                    .build()
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                splashScreenView.remove()
            }
        }
        enableEdgeToEdge()
        handleDeepLinkIntent(intent)
        setContent {
            val isDarkTheme by remember(viewModel) {
                viewModel.settings.map { it.isDarkTheme }
            }.collectAsStateWithLifecycle(initialValue = viewModel.settings.value.isDarkTheme)
            val isSplashVisible by remember(viewModel) {
                viewModel.startupState.map { it.splashVisible }
            }.collectAsStateWithLifecycle(initialValue = viewModel.startupState.value.splashVisible)
            val useDarkSystemBars = isDarkTheme || isSplashVisible

            DisposableEffect(useDarkSystemBars) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkSystemBars) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDarkSystemBars) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                KhateBaziTheme(darkTheme = isDarkTheme) {
                    ProvideSharedLivePulseClock {
                        KhateBaziApp(viewModel = viewModel)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val matchId = intent?.getStringExtra(MatchNotificationManager.EXTRA_MATCH_ID)
        if (!matchId.isNullOrBlank()) {
            viewModel.openMatchDetailById(matchId)
        }
    }
}

@Composable
private fun KhateBaziApp(viewModel: SportsViewModel) {
    val context = LocalContext.current
    val startupState by viewModel.startupState.collectAsStateWithLifecycle()
    val authOnboardingCompleted by viewModel.authOnboardingCompleted.collectAsStateWithLifecycle()
    val chatNickname by viewModel.chatNickname.collectAsStateWithLifecycle()
    val chatAvatarId by viewModel.chatAvatarId.collectAsStateWithLifecycle()
    val profilePhotoPath by viewModel.profilePhotoPath.collectAsStateWithLifecycle()
    val currentUser by remember {
        com.example.auth.SessionStore.init(context)
        com.example.auth.authStateFlow()
    }.collectAsStateWithLifecycle(initialValue = com.example.auth.SessionStore.user.value)

    val credentialManager = remember(context) { CredentialManager.create(context) }
    val authScope = rememberCoroutineScope()
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var autoSignInAttempted by rememberSaveable { mutableStateOf(false) }
    var allowMainContentMount by remember { mutableStateOf(!startupState.splashVisible) }

    LaunchedEffect(startupState.splashVisible) {
        if (!startupState.splashVisible) {
            allowMainContentMount = true
        } else if (!allowMainContentMount) {
            // Keep the Main Thread & GPU 100% dedicated to the active Lottie reveal (0s..2.6s),
            // then quietly mount the Home UI underneath the static final frames (~3.0s..4.08s).
            kotlinx.coroutines.delay(3_000L)
            allowMainContentMount = true
        }
    }

    LaunchedEffect(authOnboardingCompleted, currentUser) {
        if (currentUser != null && authOnboardingCompleted == false) {
            viewModel.completeAuthOnboarding()
        } else if (authOnboardingCompleted == false && currentUser == null && !autoSignInAttempted) {
            autoSignInAttempted = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    authError = null
                    viewModel.completeAuthOnboarding()
                },
                onUnauthenticated = {},
                scope = authScope
            )
        }
    }

    val triggerGoogleSignIn: (String?) -> Unit = { preferredNickname ->
        if (!isSigningIn) {
            isSigningIn = true
            authError = null
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    if (!preferredNickname.isNullOrBlank()) {
                        viewModel.updateChatNickname(preferredNickname)
                    }
                    viewModel.completeAuthOnboarding()
                    isSigningIn = false
                    authError = null
                    viewModel.showToast("ورود با حساب گوگل با موفقیت انجام شد.")
                },
                onAuthError = { message ->
                    isSigningIn = false
                    authError = message
                },
                onAuthCancelled = {
                    isSigningIn = false
                },
                scope = authScope
            )
        }
    }

    val triggerSignOut: () -> Unit = {
        authError = null
        signOutGoogleAndFirebase(
            credentialManager = credentialManager,
            scope = authScope,
            onSignOutComplete = {
                viewModel.showToast("از حساب کاربری خارج شدی؛ اکنون به‌عنوان مهمان ادامه می‌دهی.")
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (allowMainContentMount) {
            when {
                currentUser == null && authOnboardingCompleted == null -> {
                    StadiumAtmosphericBackdrop(modifier = Modifier.fillMaxSize()) {}
                }

                currentUser == null && authOnboardingCompleted == false -> {
                    WelcomeAuthScreen(
                        initialNickname = chatNickname,
                        isSigningIn = isSigningIn,
                        authError = authError,
                        onGoogleSignIn = { preferredNickname ->
                            triggerGoogleSignIn(preferredNickname)
                        },
                        onContinueAsGuest = {
                            authError = null
                            viewModel.completeAuthOnboarding()
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                else -> {
                    KhateBaziMainContent(
                        viewModel = viewModel,
                        currentUser = currentUser,
                        chatNickname = chatNickname,
                        chatAvatarId = chatAvatarId,
                        profilePhotoPath = profilePhotoPath,
                        isSigningIn = isSigningIn,
                        authError = authError,
                        onGoogleSignIn = { triggerGoogleSignIn(null) },
                        onSignOut = triggerSignOut
                    )
                }
            }
        }

        StartupSplashOverlay(
            visible = startupState.splashVisible,
            startupState = startupState,
            onRetry = viewModel::retryStartupInitialization,
            onContinueOffline = viewModel::continueOfflineFromStartup,
            onReadyTransitionComplete = viewModel::markSplashTransitionCompleted,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun KhateBaziMainContent(
    viewModel: SportsViewModel,
    currentUser: AppUser?,
    chatNickname: String,
    chatAvatarId: String,
    profilePhotoPath: String,
    isSigningIn: Boolean,
    authError: String?,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    // Collect only narrow playback fields at root so score/search updates never recompose the root Scaffold
    val streamUrl by remember(viewModel) {
        viewModel.broadcast.map { it.streamUrl }
    }.collectAsStateWithLifecycle(initialValue = null)
    val activeProgramId by remember(viewModel) {
        viewModel.broadcast.map { it.activeProgramId }
    }.collectAsStateWithLifecycle(initialValue = null)
    val activeProgramTitle by remember(viewModel) {
        viewModel.broadcast.map { it.activeProgramTitle }
    }.collectAsStateWithLifecycle(initialValue = "")
    val activeMatchId by remember(viewModel) {
        viewModel.broadcastTelemetry.map { it.match?.id }
    }.collectAsStateWithLifecycle(initialValue = null)
    val isPlayerFullscreen by remember(viewModel) {
        viewModel.broadcast.map { it.isFullscreen }
    }.collectAsStateWithLifecycle(initialValue = false)
    val hasActiveProgram = activeProgramId != null || !streamUrl.isNullOrBlank()
    val isHighlightPlaying = activeProgramId?.startsWith("highlight_") == true
    val activeChatRoomKey = remember(activeMatchId, activeProgramTitle, activeProgramId) {
        activeMatchId?.takeIf { it.isNotBlank() }?.let { "match_$it" }
            ?: activeProgramTitle.ifBlank { activeProgramId.orEmpty() }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showNotificationSheet by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showSubscriptionSheet by remember { mutableStateOf(false) }
    var isChatOpen by rememberSaveable { mutableStateOf(false) }
    val subscriptionProxy by viewModel.subscriptionProxy.collectAsStateWithLifecycle()

    LaunchedEffect(hasActiveProgram, isHighlightPlaying) {
        if (!hasActiveProgram || isHighlightPlaying) {
            isChatOpen = false
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingNotificationAction
        pendingNotificationAction = null
        if (granted) {
            action?.invoke()
        } else {
            viewModel.showToast("برای دریافت یادآور بازی، مجوز اعلان را فعال کن.")
        }
    }

    val runWithNotificationPermission: (() -> Unit) -> Unit = remember(context) {
        { action ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    pendingNotificationAction = action
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    action()
                }
            } else {
                action()
            }
        }
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val playerController = rememberBroadcastPlayerController(
        streamUrl = streamUrl,
        onPlayerError = viewModel::onPlayerError,
        proxyConfig = subscriptionProxy,
        applyProxyToStream = !isHighlightPlaying
    )
    KeepActivityScreenOnEffect(enabled = hasActiveProgram)

    val isInPipMode = rememberIsInPipMode()
    val isPlayerScreenVisible = isPlayerFullscreen ||
        (currentTab == AppTab.BROADCAST && !isHighlightPlaying) ||
        (currentTab == AppTab.HIGHLIGHTS && isHighlightPlaying)
    val shouldAutoEnterPip = !streamUrl.isNullOrBlank() &&
        isPlayerScreenVisible &&
        (playerController.isPlaying || playerController.isBuffering)

    BroadcastPipIntegrationEffect(
        controller = playerController,
        shouldAutoEnterPip = shouldAutoEnterPip
    )

    val hasAnyOverlayOpen by remember(viewModel) {
        kotlinx.coroutines.flow.combine(
            viewModel.detail.map { it.isOpen },
            viewModel.broadcast.map { it.isFullscreen },
            viewModel.news.map { it.selectedArticle != null },
            viewModel.storyState.map { it.isScreenOpen },
            viewModel.selectedTeamProfile.map { it != null },
            viewModel.selectedPlayerProfile.map { it != null }
        ) { flags -> flags.any { it } }
    }.collectAsStateWithLifecycle(initialValue = false)

    if (currentTab != AppTab.BROADCAST && !hasAnyOverlayOpen && !isInPipMode) {
        BackHandler { viewModel.selectTab(AppTab.BROADCAST) }
    }

    if (isInPipMode && !streamUrl.isNullOrBlank()) {
        PictureInPictureVideoStage(
            controller = playerController,
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    val handleSignOut: () -> Unit = {
        isChatOpen = false
        showAccountSheet = false
        onSignOut()
    }

    val toggleChatCallback: (() -> Unit)? = if (!isHighlightPlaying && hasActiveProgram) {
        { isChatOpen = !isChatOpen }
    } else {
        null
    }

    val inlineChatOverlay: (@Composable BoxScope.() -> Unit)? = if (!isHighlightPlaying && hasActiveProgram) {
        {
            PlayerLiveChatOverlayHost(
                isOpen = isChatOpen,
                isCompactInline = true,
                roomKey = activeChatRoomKey,
                programTitle = activeProgramTitle,
                currentUser = currentUser,
                chatNickname = chatNickname,
                chatAvatarId = chatAvatarId,
                profilePhotoPath = profilePhotoPath,
                isSigningIn = isSigningIn,
                authError = authError,
                onGoogleSignIn = onGoogleSignIn,
                onSignOut = handleSignOut,
                onChatActionError = viewModel::showToast,
                onClose = { isChatOpen = false }
            )
        }
    } else {
        null
    }

    val fullscreenChatOverlay: (@Composable BoxScope.() -> Unit)? = if (!isHighlightPlaying && hasActiveProgram) {
        {
            PlayerLiveChatOverlayHost(
                isOpen = isChatOpen,
                isCompactInline = false,
                roomKey = activeChatRoomKey,
                programTitle = activeProgramTitle,
                currentUser = currentUser,
                chatNickname = chatNickname,
                chatAvatarId = chatAvatarId,
                profilePhotoPath = profilePhotoPath,
                isSigningIn = isSigningIn,
                authError = authError,
                onGoogleSignIn = onGoogleSignIn,
                onSignOut = handleSignOut,
                onChatActionError = viewModel::showToast,
                onClose = { isChatOpen = false }
            )
        }
    } else {
        null
    }

    val topBarUserInitial = remember(currentUser, chatNickname) {
        val label = chatNickname.ifBlank { currentUser?.displayName.orEmpty() }.trim()
        label.firstOrNull()?.toString()
    }

    StadiumAtmosphericBackdrop(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopBarHost(
                        viewModel = viewModel,
                        isSignedIn = currentUser != null,
                        userInitial = topBarUserInitial,
                        avatarId = chatAvatarId,
                        profilePhotoPath = profilePhotoPath,
                        isSubscriptionActive = subscriptionProxy.isSubscriptionActive,
                        isBroadcastProxyActive = subscriptionProxy.isBroadcastProxyActive,
                        onOpenSubscription = { showSubscriptionSheet = true },
                        onOpenAccount = { showAccountSheet = true },
                        onOpenNotificationSettings = { showNotificationSheet = true }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        BottomBarHost(
                            viewModel = viewModel,
                            currentTab = currentTab
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRailHost(
                            viewModel = viewModel,
                            currentTab = currentTab
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Crossfade(
                            targetState = currentTab,
                            animationSpec = tween(durationMillis = 110),
                            label = "screenTransition"
                        ) { tab ->
                            TabScreenHost(
                                tab = tab,
                                viewModel = viewModel,
                                playerController = playerController,
                                runWithNotificationPermission = runWithNotificationPermission,
                                isChatOpen = isChatOpen,
                                onToggleChat = toggleChatCallback,
                                inlineChatOverlay = inlineChatOverlay
                            )
                        }
                    }
                }
            }
        }

        OverlaysHost(
            viewModel = viewModel,
            playerController = playerController,
            showNotificationSheet = showNotificationSheet,
            onDismissNotificationSheet = { showNotificationSheet = false },
            showAccountSheet = showAccountSheet,
            onDismissAccountSheet = { showAccountSheet = false },
            showSubscriptionSheet = showSubscriptionSheet,
            onOpenSubscriptionSheet = { showSubscriptionSheet = true },
            onDismissSubscriptionSheet = { showSubscriptionSheet = false },
            currentUser = currentUser,
            chatNickname = chatNickname,
            chatAvatarId = chatAvatarId,
            profilePhotoPath = profilePhotoPath,
            isSigningIn = isSigningIn,
            authError = authError,
            onGoogleSignIn = onGoogleSignIn,
            onSignOut = handleSignOut,
            isChatOpen = isChatOpen,
            onToggleChat = toggleChatCallback,
            fullscreenChatOverlay = fullscreenChatOverlay,
            runWithNotificationPermission = runWithNotificationPermission
        )
    }
}

@Composable
private fun BoxScope.PlayerLiveChatOverlayHost(
    isOpen: Boolean,
    isCompactInline: Boolean,
    roomKey: String,
    programTitle: String,
    currentUser: AppUser?,
    chatNickname: String,
    chatAvatarId: String,
    profilePhotoPath: String,
    isSigningIn: Boolean,
    authError: String?,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onChatActionError: (String) -> Unit,
    onClose: () -> Unit
) {
    val activeUid = currentUser?.uid?.takeIf { it.isNotBlank() }
    val resolvedUserName = remember(chatNickname, currentUser) {
        chatNickname.ifBlank {
            currentUser?.displayName?.takeIf { it.isNotBlank() }
        }
    }

    if (activeUid == null) {
        LiveMatchChatSlideOutOverlay(
            isOpen = isOpen,
            isCompactInline = isCompactInline,
            programTitle = programTitle,
            currentUserId = null,
            currentUserName = null,
            feedState = LiveChatFeedState.Idle,
            isSending = false,
            isSigningIn = isSigningIn,
            authError = authError,
            onGoogleSignIn = onGoogleSignIn,
            onSignOut = onSignOut,
            onSendMessage = {},
            onDeleteMessage = {},
            onClose = onClose
        )
    } else {
        key(activeUid) {
            val context = LocalContext.current
            val liveChatViewModel: LiveChatViewModel = viewModel(
                key = "live_chat_$activeUid",
                factory = viewModelFactory {
                    initializer {
                        LiveChatViewModel(
                            repository = LiveChatRepository(context.applicationContext),
                            currentUserId = activeUid
                        )
                    }
                }
            )
            val feedState by liveChatViewModel.feedState.collectAsStateWithLifecycle()
            val isSending by liveChatViewModel.isSending.collectAsStateWithLifecycle()
            val avatarPhotoToken = remember(chatAvatarId) {
                UserAvatarPreset.toPhotoToken(chatAvatarId)
            }

            LaunchedEffect(isOpen, roomKey) {
                val targetRoom = if (isOpen) roomKey.takeIf { it.isNotBlank() } else null
                liveChatViewModel.setRoom(targetRoom)
            }

            LiveMatchChatSlideOutOverlay(
                isOpen = isOpen,
                isCompactInline = isCompactInline,
                programTitle = programTitle,
                currentUserId = activeUid,
                currentUserName = resolvedUserName,
                feedState = feedState,
                isSending = isSending,
                isSigningIn = isSigningIn,
                authError = authError,
                onGoogleSignIn = onGoogleSignIn,
                onSignOut = onSignOut,
                onSendMessage = { text ->
                    liveChatViewModel.sendMessage(
                        text = text,
                        senderNameOverride = resolvedUserName,
                        photoUrlOverride = avatarPhotoToken,
                        onFailure = onChatActionError
                    )
                },
                onDeleteMessage = { messageId ->
                    liveChatViewModel.deleteMessage(
                        messageId = messageId,
                        onFailure = onChatActionError
                    )
                },
                onClose = onClose,
                localProfilePhotoPath = profilePhotoPath
            )
        }
    }
}

@Composable
private fun TopBarHost(
    viewModel: SportsViewModel,
    isSignedIn: Boolean,
    userInitial: String?,
    avatarId: String?,
    profilePhotoPath: String?,
    isSubscriptionActive: Boolean,
    isBroadcastProxyActive: Boolean,
    onOpenSubscription: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    val liveCount by remember(viewModel) {
        viewModel.scores.map { it.liveCount }
    }.collectAsStateWithLifecycle(initialValue = 0)
    val watchedCount by remember(viewModel) {
        viewModel.watchedMatches.map { it.size }
    }.collectAsStateWithLifecycle(initialValue = 0)
    val isDarkTheme by remember(viewModel) {
        viewModel.settings.map { it.isDarkTheme }
    }.collectAsStateWithLifecycle(initialValue = true)
    val isRefreshing by remember(viewModel) {
        kotlinx.coroutines.flow.combine(
            viewModel.scores.map { it.isLoading },
            viewModel.broadcast.map { it.isLoadingPrograms },
            viewModel.news.map { it.isLoading }
        ) { s, b, n -> s || b || n }
    }.collectAsStateWithLifecycle(initialValue = false)

    KhateBaziTopBar(
        liveCount = liveCount,
        watchedCount = watchedCount,
        isDarkTheme = isDarkTheme,
        isRefreshing = isRefreshing,
        onRefreshClick = {
            viewModel.refreshLiveScores()
            viewModel.loadPrograms()
            viewModel.loadNews()
        },
        onOpenNotificationSettings = onOpenNotificationSettings,
        onToggleTheme = viewModel::toggleTheme,
        isSignedIn = isSignedIn,
        userInitial = userInitial,
        avatarId = avatarId,
        profilePhotoPath = profilePhotoPath,
        onOpenAccount = onOpenAccount,
        isSubscriptionActive = isSubscriptionActive,
        isBroadcastProxyActive = isBroadcastProxyActive,
        onOpenSubscription = onOpenSubscription
    )
}

@Composable
private fun BottomBarHost(
    viewModel: SportsViewModel,
    currentTab: AppTab
) {
    val liveCount by remember(viewModel) {
        viewModel.scores.map { it.liveCount }
    }.collectAsStateWithLifecycle(initialValue = 0)

    KhateBaziBottomBar(
        currentTab = currentTab,
        liveCount = liveCount,
        onSelectTab = viewModel::selectTab
    )
}

@Composable
private fun NavigationRailHost(
    viewModel: SportsViewModel,
    currentTab: AppTab
) {
    val liveCount by remember(viewModel) {
        viewModel.scores.map { it.liveCount }
    }.collectAsStateWithLifecycle(initialValue = 0)

    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
        modifier = Modifier.fillMaxHeight()
    ) {
        Spacer(modifier = Modifier.weight(0.2f))
        AppTab.entries.forEach { tab ->
            val selected = currentTab == tab
            NavigationRailItem(
                selected = selected,
                onClick = { viewModel.selectTab(tab) },
                icon = {
                    TabIconWithLiveBadge(
                        tab = tab,
                        selected = selected,
                        liveCount = liveCount,
                        tint = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                },
                label = {
                    Text(
                        text = tab.labelFa,
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                modifier = Modifier
                    .padding(vertical = 6.dp)
                    .testTag("rail_tab_${tab.route}")
            )
        }
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun TabScreenHost(
    tab: AppTab,
    viewModel: SportsViewModel,
    playerController: BroadcastPlayerController,
    runWithNotificationPermission: (() -> Unit) -> Unit,
    isChatOpen: Boolean,
    onToggleChat: (() -> Unit)?,
    inlineChatOverlay: (@Composable BoxScope.() -> Unit)?
) {
    when (tab) {
        AppTab.BROADCAST -> {
            val broadcast by viewModel.broadcast.collectAsStateWithLifecycle()
            val broadcastTelemetry by viewModel.broadcastTelemetry.collectAsStateWithLifecycle()
            val scores by viewModel.scores.collectAsStateWithLifecycle()
            BroadcastScreen(
                broadcastState = broadcast,
                onFilterChange = viewModel::setBroadcastFilter,
                onMergedGameClick = viewModel::onMergedGameClicked,
                onSelectQuality = viewModel::selectStreamQuality,
                onToggleFullscreen = viewModel::setFullscreen,
                onClosePlayer = viewModel::clearMedia,
                onPlayerError = viewModel::onPlayerError,
                onSearchChange = viewModel::updateBroadcastSearch,
                onRefreshPrograms = viewModel::loadPrograms,
                playerController = playerController,
                broadcastTelemetry = broadcastTelemetry,
                liveScoreLeagues = scores.leagues,
                onOpenMatchDetail = viewModel::openMatchDetail,
                isChatOpen = isChatOpen,
                onToggleChat = onToggleChat,
                chatOverlayContent = inlineChatOverlay
            )
        }

        AppTab.HIGHLIGHTS -> {
            val broadcast by viewModel.broadcast.collectAsStateWithLifecycle()
            HighlightsScreen(
                broadcastState = broadcast,
                onHighlightClick = viewModel::playMatchHighlight,
                onToggleFullscreen = viewModel::setFullscreen,
                onClosePlayer = viewModel::clearMedia,
                onPlayerError = viewModel::onPlayerError,
                onRefreshHighlights = viewModel::loadMatchHighlights,
                playerController = playerController
            )
        }

        AppTab.SCORES -> {
            val scores by viewModel.scores.collectAsStateWithLifecycle()
            val watchedMatches by viewModel.watchedMatches.collectAsStateWithLifecycle()
            ScoresScreen(
                scoresState = scores,
                watchedMatchIds = watchedMatches.keys,
                onFilterChange = viewModel::setScoreFilter,
                onSportChange = viewModel::setSportCategory,
                onSearchChange = viewModel::updateScoreSearch,
                onRefreshClick = { viewModel.refreshLiveScores(isUserInitiated = true) },
                onMatchClick = viewModel::openMatchDetail,
                onToggleWatchMatch = { match, leagueTitle ->
                    if (watchedMatches.containsKey(match.id)) {
                        viewModel.toggleWatchMatch(match, leagueTitle)
                    } else {
                        runWithNotificationPermission {
                            viewModel.toggleWatchMatch(match, leagueTitle)
                        }
                    }
                }
            )
        }

        AppTab.NEWS -> {
            val news by viewModel.news.collectAsStateWithLifecycle()
            val storyState by viewModel.storyState.collectAsStateWithLifecycle()
            NewsScreen(
                newsState = news,
                onRefreshClick = {
                    viewModel.loadNews()
                    viewModel.refreshStories()
                },
                onArticleClick = viewModel::openNewsArticle,
                storyState = storyState,
                onOpenStory = { storyId -> viewModel.openSarzarbScreen(storyId) },
                onRetryStories = viewModel::refreshStories,
                onSelectStoryChip = viewModel::selectStoryChip,
                onLoadMoreStories = viewModel::loadMoreStories
            )
        }

        AppTab.FAVORITES -> {
            val favoriteTeams by viewModel.favoriteTeams.collectAsStateWithLifecycle()
            val teamSearch by viewModel.teamSearch.collectAsStateWithLifecycle()
            val leagues by remember(viewModel) {
                viewModel.scores.map { it.leagues }
            }.collectAsStateWithLifecycle(initialValue = emptyList())
            val watchedMatches by viewModel.watchedMatches.collectAsStateWithLifecycle()
            val notificationSettings by viewModel.notificationSettings.collectAsStateWithLifecycle()
            FavoritesScreen(
                favoriteTeams = favoriteTeams,
                leagues = leagues,
                watchedMatches = watchedMatches.values.toList(),
                notificationSettings = notificationSettings,
                onToggleFavoriteTeam = viewModel::toggleFavoriteTeam,
                onTeamClick = viewModel::openTeamProfile,
                onMatchClick = viewModel::openMatchDetail,
                onToggleWatchMatch = { match, leagueTitle ->
                    if (watchedMatches.containsKey(match.id)) {
                        viewModel.toggleWatchMatch(match, leagueTitle)
                    } else {
                        runWithNotificationPermission {
                            viewModel.toggleWatchMatch(match, leagueTitle)
                        }
                    }
                },
                onUnwatchMatch = viewModel::unwatchMatch,
                onUpdateNotificationSettings = viewModel::updateNotificationSettings,
                onSendTestNotification = {
                    runWithNotificationPermission {
                        viewModel.sendTestNotification()
                    }
                },
                teamSearchState = teamSearch,
                onTeamSearchQueryChange = viewModel::updateTeamSearchQuery
            )
        }
    }
}

@Composable
private fun OverlaysHost(
    viewModel: SportsViewModel,
    playerController: BroadcastPlayerController,
    showNotificationSheet: Boolean,
    onDismissNotificationSheet: () -> Unit,
    showAccountSheet: Boolean,
    onDismissAccountSheet: () -> Unit,
    showSubscriptionSheet: Boolean,
    onOpenSubscriptionSheet: () -> Unit,
    onDismissSubscriptionSheet: () -> Unit,
    currentUser: AppUser?,
    chatNickname: String,
    chatAvatarId: String,
    profilePhotoPath: String,
    isSigningIn: Boolean,
    authError: String?,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    isChatOpen: Boolean,
    onToggleChat: (() -> Unit)?,
    fullscreenChatOverlay: (@Composable BoxScope.() -> Unit)?,
    runWithNotificationPermission: (() -> Unit) -> Unit
) {
    val watchedMatches by viewModel.watchedMatches.collectAsStateWithLifecycle()
    val favoriteTeams by viewModel.favoriteTeams.collectAsStateWithLifecycle()
    val subscriptionProxy by viewModel.subscriptionProxy.collectAsStateWithLifecycle()
    val proxyTestState by viewModel.proxyTestState.collectAsStateWithLifecycle()
    val favoriteTeamNames = remember(favoriteTeams) {
        favoriteTeams.map { it.name.lowercase() }.toSet()
    }

    if (showSubscriptionSheet) {
        SubscriptionProxySheet(
            config = subscriptionProxy,
            testState = proxyTestState,
            onSaveConfig = { updated -> viewModel.saveSubscriptionProxyConfig(updated) },
            onTestConnection = viewModel::testBroadcastProxyConnection,
            onClearTestState = viewModel::clearProxyTestState,
            onDismiss = onDismissSubscriptionSheet
        )
    }

    if (showAccountSheet) {
        UserAccountSheet(
            currentUser = currentUser,
            chatNickname = chatNickname,
            selectedAvatarId = chatAvatarId,
            profilePhotoPath = profilePhotoPath,
            onSelectAvatar = viewModel::updateChatAvatar,
            onPickProfilePhoto = viewModel::saveProfilePhotoFromUri,
            onRemoveProfilePhoto = viewModel::clearProfilePhoto,
            isSigningIn = isSigningIn,
            authError = authError,
            onGoogleSignIn = onGoogleSignIn,
            onSaveNickname = { newNick ->
                viewModel.updateChatNickname(newNick)
                viewModel.showToast("تغییرات پروفایل ذخیره شد.")
            },
            onSignOut = onSignOut,
            onDismiss = onDismissAccountSheet,
            subscriptionProxyConfig = subscriptionProxy,
            onOpenSubscription = onOpenSubscriptionSheet
        )
    }

    if (showNotificationSheet) {
        val notificationSettings by viewModel.notificationSettings.collectAsStateWithLifecycle()
        NotificationSettingsSheet(
            notificationSettings = notificationSettings,
            watchedMatches = watchedMatches.values.toList(),
            onUpdateSettings = viewModel::updateNotificationSettings,
            onUnwatchMatch = viewModel::unwatchMatch,
            onSendTestNotification = {
                runWithNotificationPermission {
                    viewModel.sendTestNotification()
                }
            },
            onDismiss = onDismissNotificationSheet
        )
    }

    val watchChooserGame by remember(viewModel) {
        viewModel.broadcast.map { it.watchChooserGame }
    }.collectAsStateWithLifecycle(initialValue = null)
    watchChooserGame?.let { game ->
        WatchSourceChooserSheet(
            game = game,
            onSelectSource = { source -> viewModel.selectProgramFromChooser(game, source) },
            onDismiss = viewModel::dismissWatchChooser
        )
    }

    val news by viewModel.news.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = news.selectedArticle != null,
        enter = slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            initialOffsetY = { it / 3 }
        ) + fadeIn(tween(200)),
        exit = slideOutVertically(
            animationSpec = tween(170),
            targetOffsetY = { it / 3 }
        ) + fadeOut(tween(150))
    ) {
        news.selectedArticle?.let { article ->
            NewsReaderModal(
                article = article,
                articleBody = news.articleBody,
                isLoadingBody = news.isLoadingArticleBody,
                onClose = viewModel::closeNewsArticle
            )
        }
    }

    val storyState by viewModel.storyState.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = storyState.isScreenOpen,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150))
    ) {
        if (storyState.isScreenOpen) {
            SarzarbStoryScreen(
                storyState = storyState,
                onClose = viewModel::closeSarzarbScreen,
                onRetry = { viewModel.loadStoryFeed(isRefresh = false) },
                onLoadMore = viewModel::loadMoreStories,
                onStoryViewed = viewModel::markStorySeen
            )
        }
    }

    val detail by viewModel.detail.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = detail.isOpen,
        enter = slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            initialOffsetY = { it / 3 }
        ) + fadeIn(tween(200)),
        exit = slideOutVertically(
            animationSpec = tween(170),
            targetOffsetY = { it / 3 }
        ) + fadeOut(tween(150))
    ) {
        if (detail.isOpen) {
            val detailMatch = detail.match
            val isDetailWatched = detailMatch?.id?.let { watchedMatches.containsKey(it) } ?: false
            MatchDetailModal(
                state = detail,
                isWatched = isDetailWatched,
                onToggleWatch = {
                    if (detailMatch != null) {
                        if (isDetailWatched) {
                            viewModel.toggleWatchMatch(detailMatch, detail.leagueTitle)
                        } else {
                            runWithNotificationPermission {
                                viewModel.toggleWatchMatch(detailMatch, detail.leagueTitle)
                            }
                        }
                    }
                },
                onSelectTab = viewModel::selectDetailTab,
                onToggleHighlight = viewModel::toggleHighlightVideo,
                onCloseHighlight = viewModel::closeHighlightVideo,
                onClose = viewModel::closeMatchDetail,
                onTeamClick = viewModel::openTeamProfile,
                onPlayerClick = viewModel::openPlayerProfile,
                onPlayerNameClick = viewModel::openPlayerProfileByName,
                favoriteTeamNames = favoriteTeamNames,
                onToggleFavoriteTeam = viewModel::toggleFavoriteTeam
            )
        }
    }

    val selectedTeamProfile by viewModel.selectedTeamProfile.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = selectedTeamProfile != null,
        enter = slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            initialOffsetY = { it / 3 }
        ) + fadeIn(tween(200)),
        exit = slideOutVertically(
            animationSpec = tween(170),
            targetOffsetY = { it / 3 }
        ) + fadeOut(tween(150))
    ) {
        selectedTeamProfile?.let { profile ->
            val isFav = profile.teamName.lowercase() in favoriteTeamNames
            TeamProfileSheet(
                profile = profile,
                isFavorite = isFav,
                onToggleFavorite = {
                    viewModel.toggleFavoriteTeam(
                        team = TeamInfo(name = profile.teamName, logoUrl = profile.logoUrl),
                        leagueTitle = profile.leagueTitle,
                        sport = profile.sport
                    )
                },
                onMatchClick = { match, league, sport ->
                    viewModel.closeTeamProfile()
                    viewModel.openMatchDetail(match, league, sport)
                },
                onBroadcastClick = { game ->
                    viewModel.closeTeamProfile()
                    viewModel.selectTab(AppTab.BROADCAST)
                    viewModel.onMergedGameClicked(game)
                },
                onPlayerClick = viewModel::openPlayerProfile,
                onArticleClick = viewModel::openNewsArticle,
                onClose = viewModel::closeTeamProfile
            )
        }
    }

    val selectedPlayerProfile by viewModel.selectedPlayerProfile.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = selectedPlayerProfile != null,
        enter = slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            initialOffsetY = { it / 3 }
        ) + fadeIn(tween(200)),
        exit = slideOutVertically(
            animationSpec = tween(170),
            targetOffsetY = { it / 3 }
        ) + fadeOut(tween(150))
    ) {
        selectedPlayerProfile?.let { profile ->
            PlayerProfileSheet(
                profile = profile,
                onTeamClick = { teamName, teamLogo ->
                    viewModel.closePlayerProfile()
                    viewModel.openTeamProfile(
                        team = TeamInfo(name = teamName, logoUrl = teamLogo),
                        leagueTitle = profile.leagueTitle
                    )
                },
                onClose = viewModel::closePlayerProfile
            )
        }
    }

    val broadcastState by viewModel.broadcast.collectAsStateWithLifecycle()
    val broadcastTelemetry by viewModel.broadcastTelemetry.collectAsStateWithLifecycle()
    if (broadcastState.isFullscreen && !broadcastState.streamUrl.isNullOrBlank()) {
        val isHighlightFullscreen = broadcastState.activeProgramId?.startsWith("highlight_") == true
        FullscreenBroadcastPlayerOverlay(
            controller = playerController,
            programTitle = broadcastState.activeProgramTitle,
            onExitFullscreen = { viewModel.setFullscreen(false) },
            isChatOpen = if (isHighlightFullscreen) false else isChatOpen,
            onToggleChat = if (isHighlightFullscreen) null else onToggleChat,
            chatOverlayContent = if (isHighlightFullscreen) null else fullscreenChatOverlay,
            telemetry = if (isHighlightFullscreen) com.example.data.model.BroadcastMatchTelemetry() else broadcastTelemetry,
            qualities = broadcastState.qualities,
            activeQualityIndex = broadcastState.activeQualityIndex,
            onSelectQuality = viewModel::selectStreamQuality,
            onOpenMatchDetail = viewModel::openMatchDetail,
            enablePremierLeagueBroadcastHud = !isHighlightFullscreen,
            activeProgramId = broadcastState.activeProgramId,
            multiViewSlots = broadcastState.multiViewSlots,
            multiViewLayoutMode = broadcastState.multiViewLayoutMode,
            multiViewAudioSlotKey = broadcastState.multiViewAudioSlotKey,
            isMultiViewPickerOpen = broadcastState.isMultiViewPickerOpen,
            mergedGames = broadcastState.mergedGames,
            isLoadingPrograms = broadcastState.isLoadingPrograms,
            onOpenMultiViewPicker = { viewModel.setMultiViewPickerOpen(true) },
            onCloseMultiViewPicker = { viewModel.setMultiViewPickerOpen(false) },
            onAddOrToggleMultiViewGame = { game -> viewModel.addGameToMultiView(game) },
            onRemoveMultiViewSlot = viewModel::removeMultiViewSlot,
            onRetryMultiViewSlot = viewModel::retryMultiViewSlot,
            onSwapMultiViewToPrimary = viewModel::swapMultiViewSlotToPrimary,
            onSelectMultiViewAudioSlot = viewModel::selectMultiViewAudioSlot,
            onToggleMultiViewLayout = viewModel::toggleMultiViewLayoutMode,
            onClearMultiView = viewModel::clearMultiViewSlots,
            onRefreshPrograms = viewModel::loadPrograms
        )
    }
}
