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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppTab
import com.example.data.model.TeamInfo
import com.example.notifications.MatchNotificationManager
import com.example.ui.components.BroadcastPipIntegrationEffect
import com.example.ui.components.BroadcastPlayerController
import com.example.ui.components.FullscreenBroadcastPlayerOverlay
import com.example.ui.components.KeepActivityScreenOnEffect
import com.example.ui.components.KhateBaziBottomBar
import com.example.ui.components.KhateBaziTopBar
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
import com.example.ui.components.TabIconWithLiveBadge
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
import com.example.ui.theme.KhateBaziTheme
import com.example.ui.viewmodel.SportsViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: SportsViewModel by viewModels()

    companion object {
        private val coilConfigured = AtomicBoolean(false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Crm.attach(this, applicationContext, viewModel)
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
                        CrmUpdate(viewModel)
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
    val startupState by viewModel.startupState.collectAsStateWithLifecycle()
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

    Box(modifier = Modifier.fillMaxSize()) {
        if (allowMainContentMount) {
            KhateBaziMainContent(viewModel = viewModel)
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
private fun KhateBaziMainContent(viewModel: SportsViewModel) {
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
    val isPlayerFullscreen by remember(viewModel) {
        viewModel.broadcast.map { it.isFullscreen }
    }.collectAsStateWithLifecycle(initialValue = false)
    val hasActiveProgram = activeProgramId != null || !streamUrl.isNullOrBlank()

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showNotificationSheet by remember { mutableStateOf(false) }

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
        onPlayerError = viewModel::onPlayerError
    )
    KeepActivityScreenOnEffect(enabled = hasActiveProgram)

    val isInPipMode = rememberIsInPipMode()
    val isHighlightPlaying = activeProgramId?.startsWith("highlight_") == true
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
                        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
                          CrmStrip(currentTab, viewModel)
                          Crossfade(
                            modifier = Modifier.weight(1f),
                            targetState = currentTab,
                            animationSpec = tween(durationMillis = 110),
                            label = "screenTransition"
                        ) { tab ->
                            TabScreenHost(
                                tab = tab,
                                viewModel = viewModel,
                                playerController = playerController,
                                runWithNotificationPermission = runWithNotificationPermission
                            )
                          }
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
            runWithNotificationPermission = runWithNotificationPermission
        )
    }
}

@Composable
private fun TopBarHost(
    viewModel: SportsViewModel,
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
        onToggleTheme = viewModel::toggleTheme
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
    runWithNotificationPermission: (() -> Unit) -> Unit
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
                onOpenMatchDetail = viewModel::openMatchDetail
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
    runWithNotificationPermission: (() -> Unit) -> Unit
) {
    val watchedMatches by viewModel.watchedMatches.collectAsStateWithLifecycle()
    val favoriteTeams by viewModel.favoriteTeams.collectAsStateWithLifecycle()
    val favoriteTeamNames = remember(favoriteTeams) {
        favoriteTeams.map { it.name.lowercase() }.toSet()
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
        CrmChooser(game, viewModel) {
          WatchSourceChooserSheet(
            game = game,
            onSelectSource = { source -> viewModel.selectProgramFromChooser(game, source) },
            onDismiss = viewModel::dismissWatchChooser
          )
        }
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
