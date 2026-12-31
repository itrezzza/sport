package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.io.FileOutputStream
import com.example.R
import com.example.Crm
import com.example.fixture
import com.example.key
import com.example.rows
import com.example.s
import org.json.JSONObject
import com.example.data.model.AppTab
import com.example.data.model.BroadcastFilter
import com.example.data.model.BroadcastMatchTelemetry
import com.example.data.model.BroadcastProgram
import com.example.data.model.BroadcastSource
import com.example.data.model.ConnectionSettings
import com.example.data.model.FavoriteTeam
import com.example.data.model.HighlightVideo
import com.example.data.model.LeagueGroup
import com.example.data.model.LineupPlayer
import com.example.data.model.MAX_MULTI_VIEW_EXTRA_SLOTS
import com.example.data.model.MULTI_VIEW_PRIMARY_KEY
import com.example.data.model.MatchDetailInfo
import com.example.data.model.MatchEntry
import com.example.data.model.MatchEvent
import com.example.data.model.MatchHighlightItem
import com.example.data.model.MatchSummary
import com.example.data.model.MergedBroadcastGame
import com.example.data.model.MultiViewLayoutMode
import com.example.data.model.MultiViewSlot
import com.example.data.model.NewsArticle
import com.example.data.model.NewsCategory
import com.example.data.model.NotificationSettings
import com.example.data.model.PlayerMatchContribution
import com.example.data.model.PlayerProfileData
import com.example.data.model.ProxyConnectionTestState
import com.example.data.model.ProxyProtocol
import com.example.data.model.ScoreFilter
import com.example.data.model.SportCategory
import com.example.data.model.StoryUiState
import com.example.data.model.StreamQuality
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionProxyConfig
import com.example.data.model.TeamInfo
import com.example.data.model.TeamProfileData
import com.example.data.model.TeamSearchResult
import com.example.data.model.WatchedMatch
import com.example.data.model.WorldTeamDirectory
import com.example.data.network.BroadcastProxyNetwork
import com.example.data.network.HttpStatusException
import com.example.data.network.SportsRepository
import com.example.data.network.StoryRepository
import com.example.data.preferences.SettingsStore
import com.example.notifications.MatchNotificationManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DetailTab(val labelFa: String) {
    TIMELINE("لحظه‌به‌لحظه"),
    STATS("آمار بازی"),
    LINEUP("ترکیب تیم‌ها")
}

@Immutable
data class BroadcastUiState(
    val filter: BroadcastFilter = BroadcastFilter.ALL,
    val mergedGames: List<MergedBroadcastGame> = emptyList(),
    val rawPrograms: List<BroadcastProgram> = emptyList(),
    val isLoadingPrograms: Boolean = false,
    val programsStatus: String = "در حال دریافت بازی‌ها…",
    val activeProgramId: String? = null,
    val activeProgramTitle: String = "پخش موردنظرت را انتخاب کن",
    val activeSourceLabel: String = "پخش زنده",
    val playerStatus: String = "یک بازی را انتخاب کن تا پخش زنده شروع شود.",
    val qualities: List<StreamQuality> = emptyList(),
    val activeQualityIndex: Int = 0,
    val streamUrl: String? = null,
    val isFullscreen: Boolean = false,
    val watchChooserGame: MergedBroadcastGame? = null,
    val searchQuery: String = "",
    val highlights: List<MatchHighlightItem> = emptyList(),
    val isLoadingHighlights: Boolean = false,
    val multiViewSlots: List<MultiViewSlot> = emptyList(),
    val multiViewLayoutMode: MultiViewLayoutMode = MultiViewLayoutMode.GRID,
    val multiViewAudioSlotKey: String = MULTI_VIEW_PRIMARY_KEY,
    val isMultiViewPickerOpen: Boolean = false
)

@Immutable
data class ScoresUiState(
    val leagues: List<LeagueGroup> = emptyList(),
    val featuredMatches: List<MatchEntry> = emptyList(),
    val liveCount: Int = 0,
    val filter: ScoreFilter = ScoreFilter.LIVE,
    val filterTouched: Boolean = false,
    val sportCategory: SportCategory = SportCategory.ALL,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val isManualScoreSyncing: Boolean = false,
    val statusText: String = "در حال دریافت نتایج…",
    val lastUpdatedTime: String = "",
    val lastUpdatedEpochMs: Long = 0L,
    val pollIntervalSeconds: Int = 15
)

@Immutable
data class MatchDetailUiState(
    val isOpen: Boolean = false,
    val match: MatchSummary? = null,
    val leagueTitle: String = "",
    val leagueLogoUrl: String = "",
    val sport: Int = 1,
    val activeTab: DetailTab = DetailTab.TIMELINE,
    val events: List<MatchEvent> = emptyList(),
    val isLoadingEvents: Boolean = false,
    val eventsMessage: String? = null,
    val detailInfo: MatchDetailInfo? = null,
    val isLoadingDetails: Boolean = false,
    val detailsMessage: String? = null,
    val activeHighlightEventId: String? = null,
    val highlightVideo: HighlightVideo? = null,
    val isLoadingHighlight: Boolean = false,
    val highlightStatus: String = ""
)

@Immutable
data class NewsUiState(
    val sliderArticles: List<NewsArticle> = emptyList(),
    val articles: List<NewsArticle> = emptyList(),
    val selectedCategory: NewsCategory = NewsCategory.ALL,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val selectedArticle: NewsArticle? = null,
    val articleBody: String = "",
    val isLoadingArticleBody: Boolean = false
)

@Immutable
data class TeamSearchUiState(
    val query: String = "",
    val results: List<TeamSearchResult> = emptyList(),
    val isSearching: Boolean = false
)

enum class StartupPhase {
    INITIALIZING,
    READY,
    ERROR
}

@Immutable
data class AppStartupState(
    val phase: StartupPhase = StartupPhase.INITIALIZING,
    val splashVisible: Boolean = true,
    val completedSteps: Int = 0,
    val totalSteps: Int = 3,
    val statusMessage: String = "در حال آماده‌سازی تنظیمات…",
    val errorTitle: String? = null,
    val errorMessage: String? = null,
    val isOfflineError: Boolean = false
) {
    val progress: Float
        get() = if (totalSteps <= 0) 0f else (completedSteps.toFloat() / totalSteps.toFloat()).coerceIn(0f, 1f)
}

class SportsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SportsRepository()
    private val storyRepository = StoryRepository()
    private val settingsStore = SettingsStore(application.applicationContext)

    private val _currentTab = MutableStateFlow(AppTab.BROADCAST)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _settings = MutableStateFlow(ConnectionSettings())
    val settings: StateFlow<ConnectionSettings> = _settings.asStateFlow()

    private val _broadcast = MutableStateFlow(BroadcastUiState())
    val broadcast: StateFlow<BroadcastUiState> = _broadcast.asStateFlow()

    private val _broadcastTelemetry = MutableStateFlow(BroadcastMatchTelemetry())
    val broadcastTelemetry: StateFlow<BroadcastMatchTelemetry> = _broadcastTelemetry.asStateFlow()

    private val _scores = MutableStateFlow(ScoresUiState())
    val scores: StateFlow<ScoresUiState> = _scores.asStateFlow()

    private val _detail = MutableStateFlow(MatchDetailUiState())
    val detail: StateFlow<MatchDetailUiState> = _detail.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _notificationSettings = MutableStateFlow(NotificationSettings())
    val notificationSettings: StateFlow<NotificationSettings> = _notificationSettings.asStateFlow()

    private val _watchedMatches = MutableStateFlow<Map<String, WatchedMatch>>(emptyMap())
    val watchedMatches: StateFlow<Map<String, WatchedMatch>> = _watchedMatches.asStateFlow()

    private val _news = MutableStateFlow(NewsUiState())
    val news: StateFlow<NewsUiState> = _news.asStateFlow()

    private val _storyState = MutableStateFlow(StoryUiState())
    val storyState: StateFlow<StoryUiState> = _storyState.asStateFlow()

    private val _favoriteTeams = MutableStateFlow<List<FavoriteTeam>>(emptyList())
    val favoriteTeams: StateFlow<List<FavoriteTeam>> = _favoriteTeams.asStateFlow()

    private val _teamSearch = MutableStateFlow(TeamSearchUiState())
    val teamSearch: StateFlow<TeamSearchUiState> = _teamSearch.asStateFlow()

    private val _selectedTeamProfile = MutableStateFlow<TeamProfileData?>(null)
    val selectedTeamProfile: StateFlow<TeamProfileData?> = _selectedTeamProfile.asStateFlow()

    private val _selectedPlayerProfile = MutableStateFlow<PlayerProfileData?>(null)
    val selectedPlayerProfile: StateFlow<PlayerProfileData?> = _selectedPlayerProfile.asStateFlow()

    private val _startupState = MutableStateFlow(AppStartupState())
    val startupState: StateFlow<AppStartupState> = _startupState.asStateFlow()

    private val _authOnboardingCompleted = MutableStateFlow<Boolean?>(null)
    val authOnboardingCompleted: StateFlow<Boolean?> = _authOnboardingCompleted.asStateFlow()

    private val _chatNickname = MutableStateFlow("")
    val chatNickname: StateFlow<String> = _chatNickname.asStateFlow()

    private val _chatAvatarId = MutableStateFlow("striker")
    val chatAvatarId: StateFlow<String> = _chatAvatarId.asStateFlow()

    private val _profilePhotoPath = MutableStateFlow("")
    val profilePhotoPath: StateFlow<String> = _profilePhotoPath.asStateFlow()

    private val _subscriptionProxy = MutableStateFlow(SubscriptionProxyConfig())
    val subscriptionProxy: StateFlow<SubscriptionProxyConfig> = _subscriptionProxy.asStateFlow()

    private val _proxyTestState = MutableStateFlow(ProxyConnectionTestState())
    val proxyTestState: StateFlow<ProxyConnectionTestState> = _proxyTestState.asStateFlow()

    private var pendingDeepLinkMatchId: String? = null
    private var hasLoadedLocalConfig = false
    private var hasStartedSecondaryTasks = false

    private var startupJob: Job? = null
    private var programsJob: Job? = null
    private var prefetchVisualsJob: Job? = null
    private var enrichJob: Job? = null
    private var highlightsJob: Job? = null
    private var playbackJob: Job? = null
    private val multiViewJobs = mutableMapOf<String, Job>()
    private var broadcastTelemetryJob: Job? = null
    private var broadcastTelemetryRefreshJob: Job? = null
    private var detailJob: Job? = null
    private var highlightJob: Job? = null
    private var newsJob: Job? = null
    private var storyFeedJob: Job? = null
    private var storyMoreJob: Job? = null
    private var storyChipsJob: Job? = null
    private var articleBodyJob: Job? = null
    private var pollingJob: Job? = null
    private var teamSearchJob: Job? = null
    private var proxyTestJob: Job? = null

    init {
        runStartupInitialization()
    }

    fun completeAuthOnboarding() {
        _authOnboardingCompleted.value = true
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { settingsStore.setAuthOnboardingCompleted(true) }
        }
    }

    fun updateChatNickname(nickname: String) {
        val cleaned = nickname.trim().take(40)
        _chatNickname.value = cleaned
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { settingsStore.setChatNickname(cleaned) }
        }
    }

    fun updateChatAvatar(avatarId: String) {
        val cleaned = avatarId.trim().take(32).ifBlank { "striker" }
        _chatAvatarId.value = cleaned
        _profilePhotoPath.value = ""
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                deleteStoredProfilePhotos()
                settingsStore.setProfilePhotoPath("")
                settingsStore.setChatAvatarId(cleaned)
            }
        }
    }

    fun saveProfilePhotoFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val appContext = getApplication<Application>().applicationContext
            val savedPath = runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val rawWidth = bounds.outWidth
                val rawHeight = bounds.outHeight
                if (rawWidth <= 0 || rawHeight <= 0) return@runCatching null

                var sampleSize = 1
                while (rawWidth / sampleSize > 1024 || rawHeight / sampleSize > 1024) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@runCatching null

                val side = minOf(decoded.width, decoded.height)
                val xOffset = (decoded.width - side) / 2
                val yOffset = (decoded.height - side) / 2
                val cropped = Bitmap.createBitmap(decoded, xOffset, yOffset, side, side)
                if (cropped !== decoded) decoded.recycle()

                val targetSize = minOf(side, 320)
                val finalBitmap = if (side > targetSize) {
                    Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true).also {
                        if (it !== cropped) cropped.recycle()
                    }
                } else {
                    cropped
                }

                deleteStoredProfilePhotos()
                val outFile = File(appContext.filesDir, "profile_avatar_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                }
                finalBitmap.recycle()
                outFile.absolutePath
            }.getOrNull()

            if (!savedPath.isNullOrBlank()) {
                _profilePhotoPath.value = savedPath
                runCatching { settingsStore.setProfilePhotoPath(savedPath) }
                showToast("عکس پروفایل ذخیره شد.")
            } else {
                showToast("امکان بارگذاری این تصویر وجود نداشت.")
            }
        }
    }

    fun clearProfilePhoto() {
        _profilePhotoPath.value = ""
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                deleteStoredProfilePhotos()
                settingsStore.setProfilePhotoPath("")
            }
        }
        showToast("عکس پروفایل حذف شد.")
    }

    private fun deleteStoredProfilePhotos() {
        val dir = getApplication<Application>().applicationContext.filesDir
        dir.listFiles()?.forEach { file ->
            if (file.name.startsWith("profile_avatar_") && file.name.endsWith(".jpg")) {
                file.delete()
            }
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val appContext = getApplication<Application>().applicationContext
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        return runCatching {
            val activeNetwork = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))
        }.getOrDefault(true)
    }

    private fun runStartupInitialization() {
        startupJob?.cancel()
        val app = getApplication<Application>()
        _startupState.update {
            it.copy(
                phase = StartupPhase.READY,
                completedSteps = it.totalSteps,
                errorTitle = null,
                errorMessage = null,
                isOfflineError = false
            )
        }

        // Start fetching Live Broadcast programs & live scores immediately without waiting for DataStore
        loadPrograms()
        refreshLiveScores()

        startupJob = viewModelScope.launch {
            if (!hasLoadedLocalConfig) {
                val defaultSettings = _settings.value
                val (saved, notif, savedWatched, savedFavs) = withContext(Dispatchers.IO) {
                    MatchNotificationManager.ensureChannels(app.applicationContext)
                    val s = async { runCatching { settingsStore.settingsFlow.first() }.getOrDefault(ConnectionSettings()) }
                    val n = async { runCatching { settingsStore.notificationSettingsFlow.first() }.getOrDefault(NotificationSettings()) }
                    val w = async { runCatching { settingsStore.watchedMatchesFlow.first() }.getOrDefault(emptyMap()) }
                    val f = async { runCatching { settingsStore.favoriteTeamsFlow.first() }.getOrDefault(emptyList()) }
                    val authDone = async { runCatching { settingsStore.authOnboardingCompletedFlow.first() }.getOrDefault(false) }
                    val nickname = async { runCatching { settingsStore.chatNicknameFlow.first() }.getOrDefault("") }
                    val avatarId = async { runCatching { settingsStore.chatAvatarIdFlow.first() }.getOrDefault("striker") }
                    val photoPath = async { runCatching { settingsStore.profilePhotoPathFlow.first() }.getOrDefault("") }
                    val subProxy = async { runCatching { settingsStore.subscriptionProxyFlow.first() }.getOrDefault(SubscriptionProxyConfig()) }
                    _authOnboardingCompleted.value = authDone.await()
                    _chatNickname.value = nickname.await()
                    _chatAvatarId.value = avatarId.await()
                    val loadedPhoto = photoPath.await()
                    _profilePhotoPath.value = if (loadedPhoto.isNotBlank() && File(loadedPhoto).exists()) loadedPhoto else ""
                    val loadedSubProxy = subProxy.await()
                    _subscriptionProxy.value = loadedSubProxy
                    repository.updateBroadcastProxyConfig(loadedSubProxy)
                    Quadruple(s.await(), n.await(), w.await(), f.await())
                }
                _settings.value = saved
                _notificationSettings.value = notif
                _watchedMatches.value = savedWatched
                _favoriteTeams.value = savedFavs
                syncWatchedRemindersAndMonitor(savedWatched, notif)
                hasLoadedLocalConfig = true

                // Reload broadcast programs if user had a custom endpoint/token or active broadcast proxy
                val activeProxy = _subscriptionProxy.value
                val customChanged = saved.customAntenUrl.trim() != defaultSettings.customAntenUrl.trim() ||
                    saved.antenBearerToken.trim() != defaultSettings.antenBearerToken.trim() ||
                    (activeProxy.isBroadcastProxyActive && activeProxy.proxyApiRequests)
                if (customChanged) {
                    loadPrograms()
                }
            }

            // Let Live Broadcast finish first (bounded wait) so secondary tabs don't compete for sockets
            withTimeoutOrNull(3_500L) {
                programsJob?.join()
            }

            if (!hasStartedSecondaryTasks) {
                hasStartedSecondaryTasks = true
                startOrRestartScorePolling()
                loadMatchHighlights()
                loadNews()
            }
        }
    }

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )

    fun retryStartupInitialization() {
        runStartupInitialization()
    }

    fun continueOfflineFromStartup() {
        startupJob?.cancel()
        _startupState.update {
            it.copy(
                phase = StartupPhase.READY,
                splashVisible = false,
                completedSteps = it.totalSteps,
                errorTitle = null,
                errorMessage = null,
                isOfflineError = false
            )
        }
        if (!hasStartedSecondaryTasks) {
            hasStartedSecondaryTasks = true
            startOrRestartScorePolling()
        }
    }

    fun markSplashTransitionCompleted() {
        _startupState.update { state ->
            if (state.splashVisible) state.copy(splashVisible = false) else state
        }
    }

    private fun currentPollIntervalMs(): Long {
        return if (_currentTab.value == AppTab.SCORES || _detail.value.isOpen) {
            15_000L
        } else {
            45_000L
        }
    }

    private fun startOrRestartScorePolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive) {
                val intervalMs = currentPollIntervalMs()
                val intervalSec = (intervalMs / 1000L).toInt()
                if (_scores.value.pollIntervalSeconds != intervalSec) {
                    _scores.update { it.copy(pollIntervalSeconds = intervalSec) }
                }
                delay(intervalMs)
                refreshLiveScores(silent = true)
            }
        }
    }

    fun selectTab(tab: AppTab) {
        val previous = _currentTab.value
        _currentTab.value = tab
        if (tab != previous) {
            startOrRestartScorePolling()
            if (tab == AppTab.SCORES) {
                val ageMs = System.currentTimeMillis() - _scores.value.lastUpdatedEpochMs
                if (ageMs > 10_000L) {
                    refreshLiveScores(silent = true)
                }
            } else if (tab == AppTab.HIGHLIGHTS &&
                _broadcast.value.highlights.isEmpty() &&
                !_broadcast.value.isLoadingHighlights
            ) {
                loadMatchHighlights()
            } else if (tab == AppTab.NEWS) {
                ensureStoriesLoaded()
            }
        }
    }

    fun toggleTheme() {
        setDarkTheme(!_settings.value.isDarkTheme)
    }

    fun setDarkTheme(isDark: Boolean) {
        if (_settings.value.isDarkTheme == isDark) return
        _settings.update { it.copy(isDarkTheme = isDark) }
        viewModelScope.launch { settingsStore.setDarkTheme(isDark) }
    }

    fun saveSubscriptionProxyConfig(config: SubscriptionProxyConfig, showFeedbackToast: Boolean = true) {
        val previous = _subscriptionProxy.value
        val sanitizedHost = BroadcastProxyNetwork.sanitizeHost(config.host)
        val sanitizedPort = config.port.coerceIn(1, 65535)
        val resolvedActivatedAt = when {
            config.isSubscriptionActive && config.activatedAtMs > 0L -> config.activatedAtMs
            config.isSubscriptionActive && previous.activatedAtMs > 0L -> previous.activatedAtMs
            config.isSubscriptionActive -> System.currentTimeMillis()
            else -> 0L
        }
        val cleaned = config.copy(
            activatedAtMs = resolvedActivatedAt,
            host = sanitizedHost,
            port = sanitizedPort,
            username = config.username.trim()
        )
        _subscriptionProxy.value = cleaned
        repository.updateBroadcastProxyConfig(cleaned)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { settingsStore.saveSubscriptionProxyConfig(cleaned) }
        }

        val apiRoutingChanged = previous.routingKey != cleaned.routingKey ||
            previous.proxyApiRequests != cleaned.proxyApiRequests
        if (apiRoutingChanged) {
            loadPrograms()
        }

        if (showFeedbackToast) {
            val message = when {
                cleaned.isBroadcastProxyActive ->
                    "اشتراک فعال شد · پخش زنده از پروکسی ${cleaned.protocol.shortLabel} (${cleaned.endpointDisplay}) عبور می‌کند."
                cleaned.isSubscriptionActive ->
                    "اشتراک ویژه فعال شد؛ آدرس و پورت پروکسی را برای پخش زنده وارد کن."
                else ->
                    "اشتراک غیرفعال شد · پخش زنده به حالت مستقیم برگشت."
            }
            showToast(message)
        }
    }

    fun testBroadcastProxyConnection(
        protocol: ProxyProtocol,
        host: String,
        port: Int,
        username: String,
        password: String
    ) {
        proxyTestJob?.cancel()
        _proxyTestState.value = ProxyConnectionTestState(
            isTesting = true,
            isSuccess = null,
            message = "در حال بررسی اتصال به سرور پروکسی…"
        )
        val restoreConfig = _subscriptionProxy.value
        proxyTestJob = viewModelScope.launch {
            val result = BroadcastProxyNetwork.testProxyConnection(
                protocol = protocol,
                host = host,
                port = port,
                username = username,
                password = password,
                restoreConfigAfterTest = restoreConfig
            )
            _proxyTestState.value = result
        }
    }

    fun clearProxyTestState() {
        proxyTestJob?.cancel()
        _proxyTestState.value = ProxyConnectionTestState()
    }

    fun setBroadcastFilter(filter: BroadcastFilter) {
        _broadcast.update { it.copy(filter = filter) }
    }

    fun updateBroadcastSearch(query: String) {
        _broadcast.update { it.copy(searchQuery = query) }
    }

    fun updateScoreSearch(query: String) {
        _scores.update { it.copy(searchQuery = query) }
    }

    fun setScoreFilter(filter: ScoreFilter) {
        _scores.update { it.copy(filter = filter, filterTouched = true) }
    }

    fun setSportCategory(category: SportCategory) {
        _scores.update { it.copy(sportCategory = category) }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun toggleWatchMatch(match: MatchSummary, leagueTitle: String) {
        if (match.id.isBlank()) {
            showToast("شناسهٔ این مسابقه برای اعلان موجود نیست.")
            return
        }
        val appContext = getApplication<Application>().applicationContext
        val currentMap = _watchedMatches.value.toMutableMap()
        if (currentMap.containsKey(match.id)) {
            currentMap.remove(match.id)
            _watchedMatches.value = currentMap
            MatchNotificationManager.cancelKickoffReminder(appContext, match.id)
            MatchNotificationManager.syncBackgroundScoreMonitor(
                appContext,
                _notificationSettings.value.enabled && currentMap.isNotEmpty()
            )
            viewModelScope.launch { settingsStore.saveWatchedMatches(currentMap) }
            showToast("اعلان مسابقهٔ ${match.host.name} و ${match.guest.name} غیرفعال شد.")
        } else {
            val isAlreadyFinished = !match.isLive && match.goals != null && match.statusTitle.contains("پایان")
            val watched = WatchedMatch(
                id = match.id,
                hostName = match.host.name,
                guestName = match.guest.name,
                leagueTitle = leagueTitle.ifBlank { "مسابقه" },
                startOnUtc = match.startOnUtc,
                lastHostGoals = match.goals?.host,
                lastGuestGoals = match.goals?.guest,
                wasLive = match.isLive,
                wasFinished = isAlreadyFinished
            )
            currentMap[match.id] = watched
            _watchedMatches.value = currentMap
            val notifSettings = _notificationSettings.value
            if (notifSettings.enabled && notifSettings.notifyOnKickoff && !match.isLive && !isAlreadyFinished) {
                MatchNotificationManager.scheduleKickoffReminder(
                    context = appContext,
                    match = watched,
                    leadMinutes = notifSettings.kickoffLeadMinutes
                )
            }
            MatchNotificationManager.syncBackgroundScoreMonitor(
                appContext,
                notifSettings.enabled && currentMap.isNotEmpty()
            )
            viewModelScope.launch { settingsStore.saveWatchedMatches(currentMap) }
            showToast("یادآور و اعلان نتیجه برای ${match.host.name} ـ ${match.guest.name} فعال شد.")
        }
    }

    fun unwatchMatch(matchId: String) {
        val appContext = getApplication<Application>().applicationContext
        val currentMap = _watchedMatches.value.toMutableMap()
        val removed = currentMap.remove(matchId) ?: return
        _watchedMatches.value = currentMap
        MatchNotificationManager.cancelKickoffReminder(appContext, matchId)
        MatchNotificationManager.syncBackgroundScoreMonitor(
            appContext,
            _notificationSettings.value.enabled && currentMap.isNotEmpty()
        )
        viewModelScope.launch { settingsStore.saveWatchedMatches(currentMap) }
        showToast("اعلان ${removed.hostName} ـ ${removed.guestName} حذف شد.")
    }

    fun updateNotificationSettings(newSettings: NotificationSettings) {
        val appContext = getApplication<Application>().applicationContext
        _notificationSettings.value = newSettings
        syncWatchedRemindersAndMonitor(_watchedMatches.value, newSettings)
        viewModelScope.launch {
            settingsStore.updateNotificationSettings(newSettings)
        }
        val msg = if (newSettings.enabled) "تنظیمات اعلان ذخیره شد." else "اعلان‌های مسابقات خاموش شدند."
        showToast(msg)
    }

    fun sendTestNotification() {
        val appContext = getApplication<Application>().applicationContext
        if (!MatchNotificationManager.hasNotificationPermission(appContext)) {
            showToast("دسترسی اعلان در تنظیمات گوشی فعال نیست.")
            return
        }
        MatchNotificationManager.showTestNotification(appContext)
        showToast("اعلان آزمایشی ارسال شد.")
    }

    fun openMatchDetailById(matchId: String) {
        if (matchId.isBlank()) return
        val found = findMatchEntryById(_scores.value.leagues, matchId)
        if (found != null) {
            pendingDeepLinkMatchId = null
            _currentTab.value = AppTab.SCORES
            openMatchDetail(found.match, found.leagueTitle, found.sport)
        } else {
            pendingDeepLinkMatchId = matchId
            refreshLiveScores(silent = false)
        }
    }

    private fun findMatchEntryById(leagues: List<LeagueGroup>, matchId: String): MatchEntry? {
        leagues.forEach { league ->
            league.matches.firstOrNull { it.id == matchId }?.let { m ->
                return MatchEntry(
                    match = m,
                    leagueTitle = league.title,
                    sport = league.sport,
                    leagueLogoUrl = league.logoUrl
                )
            }
        }
        return null
    }

    private fun syncWatchedRemindersAndMonitor(
        watchedMap: Map<String, WatchedMatch>,
        notifSettings: NotificationSettings
    ) {
        val appContext = getApplication<Application>().applicationContext
        watchedMap.values.forEach { watched ->
            if (notifSettings.enabled && notifSettings.notifyOnKickoff && !watched.wasLive && !watched.wasFinished) {
                MatchNotificationManager.scheduleKickoffReminder(
                    context = appContext,
                    match = watched,
                    leadMinutes = notifSettings.kickoffLeadMinutes
                )
            } else {
                MatchNotificationManager.cancelKickoffReminder(appContext, watched.id)
            }
        }
        MatchNotificationManager.syncBackgroundScoreMonitor(
            context = appContext,
            active = notifSettings.enabled && watchedMap.isNotEmpty()
        )
    }

    private fun processWatchedMatchesDiff(leagues: List<LeagueGroup>) {
        val currentMap = _watchedMatches.value
        if (currentMap.isEmpty()) return

        val appContext = getApplication<Application>().applicationContext
        val notifSettings = _notificationSettings.value
        val updatedMap = currentMap.toMutableMap()
        var changed = false

        leagues.forEach { league ->
            league.matches.forEach { match ->
                val prev = updatedMap[match.id] ?: return@forEach
                val newHost = match.goals?.host
                val newGuest = match.goals?.guest
                val isFinished = !match.isLive && match.goals != null &&
                    (match.statusTitle.contains("پایان") || prev.wasLive)

                if (notifSettings.enabled && notifSettings.notifyOnKickoff && !prev.wasLive && match.isLive) {
                    MatchNotificationManager.showMatchStartedNotification(
                        context = appContext,
                        matchId = match.id,
                        leagueTitle = league.title,
                        hostName = match.host.name,
                        guestName = match.guest.name
                    )
                }

                val scoreChanged = newHost != null && newGuest != null && (
                    (prev.lastHostGoals != null && prev.lastGuestGoals != null &&
                        (newHost != prev.lastHostGoals || newGuest != prev.lastGuestGoals)) ||
                        (prev.lastHostGoals == null && (newHost > 0 || newGuest > 0))
                    )
                if (notifSettings.enabled && notifSettings.notifyOnScoreChange && scoreChanged && newHost != null && newGuest != null) {
                    MatchNotificationManager.showScoreChangeNotification(
                        context = appContext,
                        matchId = match.id,
                        leagueTitle = league.title,
                        hostName = match.host.name,
                        guestName = match.guest.name,
                        hostGoals = newHost,
                        guestGoals = newGuest
                    )
                }

                if (notifSettings.enabled && notifSettings.notifyOnScoreChange && !prev.wasFinished && isFinished) {
                    MatchNotificationManager.showMatchFinishedNotification(
                        context = appContext,
                        matchId = match.id,
                        leagueTitle = league.title,
                        hostName = match.host.name,
                        guestName = match.guest.name,
                        hostGoals = newHost,
                        guestGoals = newGuest
                    )
                }

                val updated = prev.copy(
                    lastHostGoals = newHost ?: prev.lastHostGoals,
                    lastGuestGoals = newGuest ?: prev.lastGuestGoals,
                    wasLive = match.isLive,
                    wasFinished = prev.wasFinished || isFinished
                )
                if (updated != prev) {
                    updatedMap[match.id] = updated
                    changed = true
                }
            }
        }

        if (changed) {
            _watchedMatches.value = updatedMap
            viewModelScope.launch { settingsStore.saveWatchedMatches(updatedMap) }
        }
    }

    fun setFullscreen(fullscreen: Boolean) {
        if (!fullscreen) {
            clearMultiViewSlots()
        }
        _broadcast.update { it.copy(isFullscreen = fullscreen) }
    }

    fun loadNews() {
        if (_news.value.isLoading) return
        newsJob?.cancel()
        newsJob = viewModelScope.launch {
            _news.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                repository.fetchSportsNewsFeed()
            }.onSuccess { feed ->
                _news.update {
                    it.copy(
                        sliderArticles = feed.sliderArticles,
                        articles = feed.articles,
                        isLoading = false,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _news.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "خطا در دریافت اخبار: ${err.message ?: "اتصال برقرار نشد"}"
                    )
                }
            }
        }
    }

    fun setNewsCategory(category: NewsCategory) {
        _news.update { it.copy(selectedCategory = category) }
    }

    fun updateNewsSearch(query: String) {
        _news.update { it.copy(searchQuery = query) }
    }

    fun openNewsArticle(article: NewsArticle) {
        articleBodyJob?.cancel()
        _news.update {
            it.copy(
                selectedArticle = article,
                articleBody = "",
                isLoadingArticleBody = true
            )
        }
        articleBodyJob = viewModelScope.launch {
            val (body, ogImage) = runCatching {
                repository.fetchNewsArticleDetail(article.link)
            }.getOrDefault("" to "")
            _news.update { state ->
                val resolvedImg = if (article.imageUrl.isBlank() && ogImage.isNotBlank()) ogImage else article.imageUrl
                val updatedSelected = state.selectedArticle?.let { sel ->
                    if (sel.id == article.id) sel.copy(imageUrl = resolvedImg) else sel
                }
                val updatedList = if (ogImage.isNotBlank() && article.imageUrl.isBlank()) {
                    state.articles.map { item ->
                        if (item.id == article.id && item.imageUrl.isBlank()) item.copy(imageUrl = ogImage) else item
                    }
                } else {
                    state.articles
                }
                val updatedSlider = if (ogImage.isNotBlank() && article.imageUrl.isBlank()) {
                    state.sliderArticles.map { item ->
                        if (item.id == article.id && item.imageUrl.isBlank()) item.copy(imageUrl = ogImage) else item
                    }
                } else {
                    state.sliderArticles
                }
                state.copy(
                    sliderArticles = updatedSlider,
                    articles = updatedList,
                    selectedArticle = updatedSelected,
                    articleBody = body,
                    isLoadingArticleBody = false
                )
            }
        }
    }

    fun closeNewsArticle() {
        articleBodyJob?.cancel()
        _news.update {
            it.copy(
                selectedArticle = null,
                articleBody = "",
                isLoadingArticleBody = false
            )
        }
    }

    fun ensureStoriesLoaded() {
        val current = _storyState.value
        if (current.chips.isEmpty() && !current.isLoadingChips) {
            loadStoryChips()
        }
        if (!current.hasLoadedOnce && !current.isLoading && !current.isRefreshing) {
            loadStoryFeed(isRefresh = false)
        }
    }

    fun loadStoryChips(force: Boolean = false) {
        val current = _storyState.value
        if (!force && (current.isLoadingChips || current.chips.isNotEmpty())) return
        storyChipsJob?.cancel()
        storyChipsJob = viewModelScope.launch {
            _storyState.update { it.copy(isLoadingChips = true, chipsErrorMessage = null) }
            runCatching {
                storyRepository.fetchStoryChips()
            }.onSuccess { chips ->
                val selectedStillValid = _storyState.value.selectedChipId?.let { sel ->
                    chips.any { it.id == sel }
                } ?: true
                _storyState.update {
                    it.copy(
                        chips = chips,
                        selectedChipId = if (selectedStillValid) it.selectedChipId else null,
                        isLoadingChips = false,
                        chipsErrorMessage = null
                    )
                }
                // If user is on «همه» and chips just arrived, merge all visible chips into «همه»
                if (_storyState.value.selectedChipId == null && chips.any { it.queryParams.isNotEmpty() }) {
                    loadStoryFeed(isRefresh = _storyState.value.items.isNotEmpty())
                }
            }.onFailure { err ->
                _storyState.update {
                    it.copy(
                        isLoadingChips = false,
                        chipsErrorMessage = err.message ?: "خطا در دریافت فیلترهای استوری."
                    )
                }
            }
        }
    }

    fun loadStoryFeed(isRefresh: Boolean = false) {
        storyFeedJob?.cancel()
        storyMoreJob?.cancel()

        val current = _storyState.value
        val activeChipId = current.selectedChipId
        val activeChip = activeChipId?.let { id ->
            current.chips.firstOrNull { it.id == id }
        }
        val chipsSnapshot = current.chips

        storyFeedJob = viewModelScope.launch {
            _storyState.update {
                it.copy(
                    isLoading = !isRefresh,
                    isRefreshing = isRefresh,
                    isLoadingMore = false,
                    errorMessage = if (isRefresh && it.items.isNotEmpty()) it.errorMessage else null,
                    paginationErrorMessage = null
                )
            }

            if (activeChipId == null) {
                // «همه»: combine base feed + all active non-excluded chip feeds in parallel
                val filteredChips = chipsSnapshot
                    .filter { it.queryParams.isNotEmpty() }
                    .distinctBy { it.queryParams }
                    .take(8)

                val (baseResult, chipPages) = kotlinx.coroutines.coroutineScope {
                    val baseDeferred = async {
                        runCatching {
                            storyRepository.fetchStoryFeed(StoryRepository.STORY_FEED_BASE_URL)
                        }
                    }
                    val chipDeferreds = filteredChips.map { chip ->
                        async {
                            val chipUrl = StoryRepository.buildStoryFeedUrl(chip.queryParams)
                            runCatching {
                                storyRepository.fetchStoryFeed(chipUrl)
                            }.getOrNull()
                        }
                    }
                    baseDeferred.await() to chipDeferreds.awaitAll().filterNotNull()
                }

                val basePage = baseResult.getOrNull()
                if (basePage == null && chipPages.isEmpty()) {
                    val exactError = baseResult.exceptionOrNull()?.message ?: "خطا در دریافت استوری‌ها."
                    _storyState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            hasLoadedOnce = true,
                            errorMessage = exactError
                        )
                    }
                    if (isRefresh && _storyState.value.items.isNotEmpty()) {
                        showToast(exactError)
                    }
                    return@launch
                }

                val mergedItems = interleaveAndDeduplicateStories(
                    buildList {
                        if (basePage != null && basePage.items.isNotEmpty()) add(basePage.items)
                        chipPages.forEach { page ->
                            if (page.items.isNotEmpty()) add(page.items)
                        }
                    }
                )
                val resolvedNextPage = basePage?.nextPage ?: chipPages.firstOrNull { it.nextPage != null }?.nextPage
                val resolvedLiteMode = basePage?.liteMode ?: chipPages.firstOrNull { it.liteMode != null }?.liteMode

                _storyState.update { state ->
                    if (state.selectedChipId != null) return@update state
                    state.copy(
                        items = mergedItems,
                        nextPageUrl = resolvedNextPage,
                        liteMode = resolvedLiteMode,
                        isLoading = false,
                        isRefreshing = false,
                        hasLoadedOnce = true,
                        errorMessage = null,
                        paginationErrorMessage = null
                    )
                }
            } else {
                val initialUrl = StoryRepository.buildStoryFeedUrl(activeChip?.queryParams.orEmpty())
                runCatching {
                    storyRepository.fetchStoryFeed(initialUrl)
                }.onSuccess { page ->
                    _storyState.update { state ->
                        if (state.selectedChipId != activeChipId) return@update state
                        state.copy(
                            items = page.items,
                            nextPageUrl = page.nextPage,
                            liteMode = page.liteMode,
                            isLoading = false,
                            isRefreshing = false,
                            hasLoadedOnce = true,
                            errorMessage = null,
                            paginationErrorMessage = null
                        )
                    }
                }.onFailure { err ->
                    val exactError = err.message ?: "خطا در دریافت استوری‌ها."
                    _storyState.update { state ->
                        if (state.selectedChipId != activeChipId) return@update state
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            hasLoadedOnce = true,
                            errorMessage = exactError
                        )
                    }
                    if (isRefresh && _storyState.value.items.isNotEmpty()) {
                        showToast(exactError)
                    }
                }
            }
        }
    }

    private fun interleaveAndDeduplicateStories(
        buckets: List<List<com.example.data.model.StoryItem>>
    ): List<com.example.data.model.StoryItem> {
        if (buckets.isEmpty()) return emptyList()
        val result = mutableListOf<com.example.data.model.StoryItem>()
        val seenIds = mutableSetOf<String>()
        val maxLen = buckets.maxOf { it.size }
        for (idx in 0 until maxLen) {
            for (bucket in buckets) {
                val item = bucket.getOrNull(idx) ?: continue
                if (seenIds.add(item.id)) {
                    result.add(item)
                }
            }
        }
        return result
    }

    fun refreshStories() {
        if (_storyState.value.chips.isEmpty() && !_storyState.value.isLoadingChips) {
            loadStoryChips(force = true)
        }
        loadStoryFeed(isRefresh = true)
    }

    fun selectStoryChip(chipId: String?) {
        val current = _storyState.value
        if (current.selectedChipId == chipId && current.items.isNotEmpty() && !current.isLoading && current.errorMessage == null) {
            return
        }
        storyFeedJob?.cancel()
        storyMoreJob?.cancel()
        _storyState.update {
            it.copy(
                selectedChipId = chipId,
                items = emptyList(),
                nextPageUrl = null,
                errorMessage = null,
                paginationErrorMessage = null,
                hasLoadedOnce = false,
                focusedStoryId = null
            )
        }
        loadStoryFeed(isRefresh = false)
    }

    fun loadMoreStories() {
        val current = _storyState.value
        val nextUrl = current.nextPageUrl ?: return
        if (current.isLoading || current.isRefreshing || current.isLoadingMore) return

        val validatedUrl = StoryRepository.validateStoryNextPageUrl(nextUrl)
        if (validatedUrl == null) {
            _storyState.update {
                it.copy(
                    nextPageUrl = null,
                    paginationErrorMessage = "آدرس صفحهٔ بعد نامعتبر بود و بارگذاری متوقف شد."
                )
            }
            return
        }

        val activeChipSnapshot = current.selectedChipId
        storyMoreJob?.cancel()
        storyMoreJob = viewModelScope.launch {
            _storyState.update { it.copy(isLoadingMore = true, paginationErrorMessage = null) }
            runCatching {
                storyRepository.fetchStoryFeed(validatedUrl)
            }.onSuccess { page ->
                _storyState.update { state ->
                    if (state.selectedChipId != activeChipSnapshot) return@update state
                    val existingIds = state.items.mapTo(mutableSetOf()) { it.id }
                    val uniqueNew = page.items.filter { existingIds.add(it.id) }
                    val resolvedNextPage = page.nextPage?.takeIf { it != validatedUrl }
                    state.copy(
                        items = state.items + uniqueNew,
                        nextPageUrl = resolvedNextPage,
                        liteMode = page.liteMode ?: state.liteMode,
                        isLoadingMore = false,
                        paginationErrorMessage = null
                    )
                }
            }.onFailure { err ->
                _storyState.update { state ->
                    if (state.selectedChipId != activeChipSnapshot) return@update state
                    state.copy(
                        isLoadingMore = false,
                        paginationErrorMessage = err.message ?: "خطا در دریافت صفحهٔ بعد استوری‌ها."
                    )
                }
            }
        }
    }

    fun openSarzarbScreen(focusedStoryId: String? = null) {
        _storyState.update { state ->
            state.copy(
                isScreenOpen = true,
                focusedStoryId = focusedStoryId,
                seenStoryIds = if (focusedStoryId != null) {
                    state.seenStoryIds + focusedStoryId
                } else {
                    state.seenStoryIds
                }
            )
        }
        ensureStoriesLoaded()
    }

    fun markStorySeen(storyId: String) {
        if (storyId.isBlank()) return
        _storyState.update { state ->
            if (storyId in state.seenStoryIds) state else state.copy(seenStoryIds = state.seenStoryIds + storyId)
        }
    }

    fun closeSarzarbScreen() {
        _storyState.update {
            it.copy(
                isScreenOpen = false,
                focusedStoryId = null
            )
        }
    }

    fun loadPrograms() {
        programsJob?.cancel()
        val currentSettings = _settings.value
        programsJob = viewModelScope.launch {
            executeEssentialProgramsLoad()
            val merged = _broadcast.value.mergedGames
            if (merged.isNotEmpty()) {
                launchAntenVisualPrefetch(merged, currentSettings)
            }
        }
    }

    private suspend fun executeEssentialProgramsLoad(): Boolean {
        val currentSettings = _settings.value
        _broadcast.update {
            it.copy(
                isLoadingPrograms = true,
                programsStatus = "در حال دریافت برنامهٔ مسابقات…"
            )
        }

        try {
            val (antenRes, aparatRes) = kotlinx.coroutines.coroutineScope {
                val antenDeferred = async {
                    runCatching {
                        repository.fetchProgramsForSource(
                            source = BroadcastSource.ANTEN,
                            customAntenUrl = currentSettings.customAntenUrl,
                            antenToken = currentSettings.antenBearerToken
                        )
                    }
                }
                val aparatDeferred = async {
                    runCatching {
                        repository.fetchProgramsForSource(
                            source = BroadcastSource.APARAT,
                            customAntenUrl = currentSettings.customAntenUrl,
                            antenToken = currentSettings.antenBearerToken
                        )
                    }
                }
                antenDeferred.await() to aparatDeferred.await()
            }

            val antenList = antenRes.getOrDefault(emptyList())
            val aparatList = aparatRes.getOrDefault(emptyList())
            val hasFailure = antenRes.isFailure || aparatRes.isFailure

            val merged = withContext(Dispatchers.Default) {
                repository.mergeBroadcastPrograms(
                    antenItems = antenList,
                    aparatItems = aparatList,
                    nowMs = repository.effectiveNowMs()
                )
            }
            val countFa = SportsRepository.toPersianDigits(merged.size)
            val statusMsg = buildString {
                if (merged.isNotEmpty()) {
                    append("$countFa مسابقه آمادهٔ پخش")
                } else {
                    append("مسابقه‌ای برای پخش پیدا نشد")
                }
                if (hasFailure) {
                    append(" · خطا در دریافت بخشی از برنامه")
                }
            }
            _broadcast.update {
                it.copy(
                    mergedGames = merged,
                    rawPrograms = antenList + aparatList,
                    isLoadingPrograms = false,
                    programsStatus = statusMsg
                )
            }
            enrichMergedGamesVisuals()
            return merged.isNotEmpty() || antenRes.isSuccess || aparatRes.isSuccess
        } finally {
            _broadcast.update { state ->
                if (state.isLoadingPrograms) state.copy(isLoadingPrograms = false) else state
            }
        }
    }

    private fun launchAntenVisualPrefetch(
        merged: List<MergedBroadcastGame>,
        currentSettings: ConnectionSettings
    ) {
        val antenCandidates = merged
            .filter { game ->
                game.sources.containsKey(BroadcastSource.ANTEN) &&
                    (game.posterUrl.isBlank() || game.time.isBlank() || game.hostLogoUrl.isBlank() || game.guestLogoUrl.isBlank())
            }
            .sortedWith(
                compareByDescending<MergedBroadcastGame> { it.posterUrl.isBlank() }
                    .thenByDescending { it.time.isBlank() }
                    .thenByDescending { it.isLive }
            )
            .take(16)
        if (antenCandidates.isEmpty()) return

        prefetchVisualsJob?.cancel()
        prefetchVisualsJob = viewModelScope.launch {
            val enrichedByKey = antenCandidates.map { game ->
                async {
                    val antenProgram = game.sources[BroadcastSource.ANTEN] ?: return@async null
                    runCatching {
                        val detailed = repository.fetchProgramVisualDetails(
                            program = antenProgram,
                            customAntenUrl = currentSettings.customAntenUrl,
                            antenToken = currentSettings.antenBearerToken
                        )
                        game.key to detailed
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull().toMap()

            if (enrichedByKey.isNotEmpty()) {
                val detailNowMs = repository.effectiveNowMs()
                _broadcast.update { state ->
                    state.copy(
                        mergedGames = state.mergedGames.map { game ->
                            val detailed = enrichedByKey[game.key] ?: return@map game
                            val resolvedTime = SportsRepository.resolveBestDisplayClockTime(game.time, detailed.time)
                                .ifBlank { game.time }
                            val mergedLive = !game.isTomorrow &&
                                (game.isLive || detailed.isLive) &&
                                !SportsRepository.isTehranKickoffTooFarInFutureToBeLive(
                                    clockTime = resolvedTime,
                                    isTomorrow = game.isTomorrow,
                                    nowMs = detailNowMs
                                )
                            game.copy(
                                time = resolvedTime,
                                isLive = mergedLive,
                                isTomorrow = !mergedLive && game.isTomorrow,
                                posterUrl = if (detailed.source == BroadcastSource.ANTEN) {
                                    game.posterUrl.ifBlank { detailed.posterUrl }
                                } else {
                                    game.posterUrl
                                },
                                hostLogoUrl = game.hostLogoUrl.ifBlank { detailed.hostLogoUrl },
                                guestLogoUrl = game.guestLogoUrl.ifBlank { detailed.guestLogoUrl },
                                leagueTitle = game.leagueTitle.ifBlank { detailed.leagueTitle }
                            )
                        }
                    )
                }
                enrichMergedGamesVisuals()
            }
        }
    }

    private fun enrichMergedGamesVisuals() {
        val leagues = _scores.value.leagues
        val currentGames = _broadcast.value.mergedGames
        if (currentGames.isEmpty() || leagues.isEmpty()) return

        enrichJob?.cancel()
        enrichJob = viewModelScope.launch(Dispatchers.Default) {
            fun normalizeFa(value: String): String =
                value.replace('ي', 'ی').replace('ك', 'ک').replace('\u200C', ' ').trim()

            val allMatches = leagues.flatMap { league ->
                league.matches.map { match ->
                    Triple(league, match, normalizeFa(match.host.name) to normalizeFa(match.guest.name))
                }
            }
            val leagueByNormalizedTitle = leagues.associateBy { normalizeFa(it.title) }

            fun inferSportId(title: String, leagueTitle: String): Int {
                val combined = normalizeFa("$leagueTitle $title").lowercase()
                return when {
                    combined.contains("والیبال") || combined.contains("volleyball") -> 2
                    combined.contains("بسکتبال") || combined.contains("nba") || combined.contains("یورولیگ") || combined.contains("basketball") -> 3
                    combined.contains("فوتسال") || combined.contains("futsal") -> 4
                    else -> 1
                }
            }

            val nowMs = repository.effectiveNowMs()
            val updated = currentGames.map { game ->
                val normTitle = normalizeFa(game.title)
                var hLogo = game.hostLogoUrl
                var gLogo = game.guestLogoUrl
                var hName = game.hostName
                var gName = game.guestName
                var leagueName = game.leagueTitle
                var leagueLogo = game.leagueLogoUrl
                var sportId = game.sportId
                var kickoffTime = game.time
                var isLive = if (game.isTomorrow) false else game.isLive

                val strictMatch = allMatches.firstOrNull { (_, m, normPair) ->
                    val (h, g) = normPair
                    (h.length >= 3 && g.length >= 3 && normTitle.contains(h) && normTitle.contains(g)) ||
                        SportsRepository.areProgramsSameMatch(game.title, "${m.host.name} - ${m.guest.name}")
                }

                if (strictMatch != null) {
                    val (matchedLeague, strictScoreMatch, _) = strictMatch
                    if (leagueName.isBlank()) leagueName = matchedLeague.title
                    if (leagueLogo.isBlank() && matchedLeague.logoUrl.isNotBlank()) leagueLogo = matchedLeague.logoUrl
                    sportId = matchedLeague.sport
                    if (hName.isBlank()) hName = strictScoreMatch.host.name
                    if (gName.isBlank()) gName = strictScoreMatch.guest.name
                    if (hLogo.isBlank()) hLogo = strictScoreMatch.host.logoUrl
                    if (gLogo.isBlank()) gLogo = strictScoreMatch.guest.logoUrl

                    // Scoreboard feed represents today's matches; never let today's scoreboard overwrite a tomorrow match's time or live state
                    if (!game.isTomorrow) {
                        val refinedTime = SportsRepository.resolveBestDisplayClockTime(
                            kickoffTime,
                            strictScoreMatch.time,
                            strictScoreMatch.startOnUtc
                        )
                        if (refinedTime.isNotBlank()) {
                            kickoffTime = refinedTime
                        }

                        val isExplicitlyFinishedInScores = !strictScoreMatch.isLive &&
                            strictScoreMatch.goals != null &&
                            (strictScoreMatch.statusTitle.contains("پایان") || strictScoreMatch.statusTitle.contains("تمام"))
                        val isExplicitlyNotStartedInScores = !strictScoreMatch.isLive &&
                            strictScoreMatch.goals == null &&
                            SportsRepository.isTehranKickoffTooFarInFutureToBeLive(
                                clockTime = kickoffTime,
                                isTomorrow = false,
                                nowMs = nowMs,
                                preKickoffGraceMinutes = 5
                            )

                        if (strictScoreMatch.isLive) {
                            isLive = true
                        } else if (isExplicitlyFinishedInScores || isExplicitlyNotStartedInScores) {
                            isLive = false
                        }
                    }
                } else if (leagueLogo.isBlank() && leagueName.isNotBlank()) {
                    val normLeague = normalizeFa(leagueName)
                    val matchedLeague = leagueByNormalizedTitle[normLeague]
                        ?: leagues.firstOrNull { lg ->
                            val candidate = normalizeFa(lg.title)
                            candidate.isNotBlank() && (candidate.contains(normLeague) || normLeague.contains(candidate))
                        }
                    if (matchedLeague != null) {
                        if (matchedLeague.logoUrl.isNotBlank()) leagueLogo = matchedLeague.logoUrl
                        sportId = matchedLeague.sport
                    } else {
                        sportId = inferSportId(game.title, leagueName)
                    }
                } else if (sportId == 1) {
                    sportId = inferSportId(game.title, leagueName)
                }

                if (isLive && SportsRepository.isTehranKickoffTooFarInFutureToBeLive(
                        clockTime = kickoffTime,
                        isTomorrow = game.isTomorrow,
                        nowMs = nowMs
                    )
                ) {
                    isLive = false
                }

                game.copy(
                    time = kickoffTime,
                    isLive = isLive,
                    isTomorrow = !isLive && game.isTomorrow,
                    hostLogoUrl = hLogo,
                    guestLogoUrl = gLogo,
                    hostName = hName,
                    guestName = gName,
                    leagueTitle = leagueName,
                    leagueLogoUrl = leagueLogo,
                    sportId = sportId,
                    newsPhotoUrl = ""
                )
            }

            if (updated != currentGames) {
                _broadcast.update { state ->
                    if (state.mergedGames === currentGames) state.copy(mergedGames = updated) else state
                }
            }
        }
    }

    private fun panelHighlights(f: JSONObject): List<MatchHighlightItem> =
        f.rows("highlights").filter { it.s("url").isNotBlank() }.map {
            MatchHighlightItem(it.key, it.s("title"), it.s("image"), it.s("duration"), videoPageUrl = it.s("url"))
        }

    fun enforceCrm(f: JSONObject) {
        // Panel (beIN) highlights first, then Varzesh3 items; refresh on every feed update.
        val panel = panelHighlights(f)
        _broadcast.update { state ->
            val rest = state.highlights.filterNot { item -> item.id.startsWith("crm-") || panel.any { it.id == item.id } }
            state.copy(highlights = panel + rest)
        }
        val disabled = Crm.today(f).filterNot { it.optBoolean("enabled",true) }
        val state = _broadcast.value
        val blocked = state.mergedGames.filter { game -> disabled.any { Crm.same(it,game) } }
            .flatMap { it.sources.values }.map { it.id }.toSet()
        val current = state.activeProgramId
        val blockedRaw = state.rawPrograms.filter { p ->
            !p.isTomorrow && disabled.any { SportsRepository.areProgramsSameMatch(it.fixture,p.title) }
        }.map { it.id }.toSet()
        if (current != null && (current in blocked || current in blockedRaw || (current.startsWith("crm-") &&
            listOf("servers","channels","videos","highlights").none { kind ->
                f.rows(kind).any { it.key==current && it.s("url")==state.streamUrl }
            }))) clearMedia()
        state.multiViewSlots.filter { it.programId in blocked || it.programId in blockedRaw }.forEach { removeMultiViewSlot(it.slotKey) }
        state.watchChooserGame?.let { game -> if(disabled.any { Crm.same(it,game) }) dismissWatchChooser() }
    }

    fun playCrm(item: JSONObject, title: String) {
        val link=item.s("url")
        if (!link.startsWith("https://") && !link.startsWith("http://")) return
        clearMedia()
        _broadcast.update { it.copy(activeProgramId=item.key,activeProgramTitle=title,
            activeSourceLabel=item.s("title")+" "+item.s("quality"),streamUrl=link,
            playerStatus="آماده پخش",watchChooserGame=null) }
        if(item.has("matchId")) resolveAndLoadBroadcastTelemetry(title,scores.value.leagues)
    }

    fun onMergedGameClicked(game: MergedBroadcastGame) {
        when {
            _broadcast.value.filter == BroadcastFilter.ANTEN && game.sources.containsKey(BroadcastSource.ANTEN) -> {
                val prog = game.sources.getValue(BroadcastSource.ANTEN)
                playProgramFromSource(game.title, BroadcastSource.ANTEN, prog)
            }
            _broadcast.value.filter == BroadcastFilter.APARAT && game.sources.containsKey(BroadcastSource.APARAT) -> {
                val prog = game.sources.getValue(BroadcastSource.APARAT)
                playProgramFromSource(game.title, BroadcastSource.APARAT, prog)
            }
            game.sources.size == 1 -> {
                val (source, program) = game.sources.entries.first()
                playProgramFromSource(game.title, source, program)
            }
            else -> {
                _broadcast.update { it.copy(watchChooserGame = game) }
            }
        }
    }

    fun dismissWatchChooser() {
        _broadcast.update { it.copy(watchChooserGame = null) }
    }

    fun loadMatchHighlights() {
        highlightsJob?.cancel()
        highlightsJob = viewModelScope.launch {
            _broadcast.update { it.copy(isLoadingHighlights = true) }
            runCatching {
                repository.fetchMatchHighlights()
            }.onSuccess { items ->
                _broadcast.update { state ->
                    val panel = panelHighlights(Crm.feed.value)
                    val merged = if (items.isNotEmpty()) {
                        panel + items.filterNot { item -> panel.any { it.id == item.id } }
                    } else {
                        panel + state.highlights.filterNot { it.id.startsWith("crm-") }
                    }
                    state.copy(
                        highlights = merged,
                        isLoadingHighlights = false
                    )
                }
            }.onFailure {
                _broadcast.update { it.copy(isLoadingHighlights = false) }
            }
        }
    }

    fun playMatchHighlight(item: MatchHighlightItem) {
        clearMedia()
        // Panel highlights carry a direct HLS URL; play it without a Varzesh3 fetch.
        if (item.id.startsWith("crm-") && item.videoPageUrl.isNotBlank()) {
            _broadcast.update {
                it.copy(
                    activeProgramId = "highlight_${item.id}",
                    activeProgramTitle = item.title,
                    activeSourceLabel = "خلاصه بازی",
                    streamUrl = item.videoPageUrl,
                    qualities = emptyList(),
                    activeQualityIndex = 0,
                    playerStatus = "خلاصه بازی آمادهٔ پخش است."
                )
            }
            return
        }
        _broadcast.update {
            it.copy(
                activeProgramId = "highlight_${item.id}",
                activeProgramTitle = item.title,
                activeSourceLabel = "خلاصه بازی",
                playerStatus = "در حال دریافت ویدیوی خلاصه بازی…"
            )
        }
        playbackJob = viewModelScope.launch {
            runCatching {
                repository.fetchVarzesh3HighlightVideo(item.id)
            }.onSuccess { video ->
                _broadcast.update {
                    it.copy(
                        activeProgramTitle = video.title.ifBlank { item.title },
                        streamUrl = video.mp4Url,
                        qualities = emptyList(),
                        activeQualityIndex = 0,
                        playerStatus = "خلاصه بازی آمادهٔ پخش است."
                    )
                }
            }.onFailure { err ->
                _broadcast.update {
                    it.copy(
                        playerStatus = "خطا در دریافت ویدیو: ${err.message ?: "نامشخص"}"
                    )
                }
            }
        }
    }

    fun selectProgramFromChooser(game: MergedBroadcastGame, source: BroadcastSource) {
        val program = game.sources[source] ?: return
        dismissWatchChooser()
        playProgramFromSource(game.title, source, program)
    }

    private fun playProgramFromSource(
        displayTitle: String,
        source: BroadcastSource,
        program: BroadcastProgram
    ) {
        clearMedia()
        _broadcast.update {
            it.copy(
                activeProgramId = program.id,
                activeProgramTitle = displayTitle,
                activeSourceLabel = "پخش از ${source.titleFa}",
                playerStatus = "در حال بررسی دسترسی پخش…"
            )
        }
        resolveAndLoadBroadcastTelemetry(displayTitle = displayTitle, leagues = _scores.value.leagues)

        val currentSettings = _settings.value
        playbackJob = viewModelScope.launch {
            runCatching {
                repository.fetchQualitiesForProgram(
                    program = program,
                    customAntenUrl = currentSettings.customAntenUrl,
                    antenToken = currentSettings.antenBearerToken
                )
            }.onSuccess { qualities ->
                if (qualities.isEmpty()) {
                    _broadcast.update {
                        it.copy(playerStatus = "کیفیتی برای این پخش پیدا نشد.")
                    }
                } else {
                    _broadcast.update {
                        it.copy(qualities = qualities, activeQualityIndex = 0)
                    }
                    activateStreamQuality(0)
                }
            }.onFailure { err ->
                val msg = if (err is HttpStatusException && err.code == 404) {
                    "این پخش فعلاً در دسترس نیست."
                } else {
                    "خطا: ${err.message ?: "عدم دریافت پخش"}"
                }
                _broadcast.update { it.copy(playerStatus = msg) }
            }
        }
    }

    fun selectStreamQuality(index: Int) {
        if (index !in _broadcast.value.qualities.indices) return
        activateStreamQuality(index)
    }

    private fun activateStreamQuality(index: Int) {
        val quality = _broadcast.value.qualities.getOrNull(index) ?: return
        val token = _settings.value.antenBearerToken
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            _broadcast.update {
                it.copy(
                    activeQualityIndex = index,
                    playerStatus = "در حال آماده‌سازی پخش…"
                )
            }
            runCatching {
                repository.resolveStreamUrl(quality, token)
            }.onSuccess { url ->
                _broadcast.update {
                    it.copy(
                        streamUrl = url,
                        playerStatus = "${quality.label} آمادهٔ پخش است."
                    )
                }
            }.onFailure { err ->
                _broadcast.update {
                    it.copy(playerStatus = "خطا در پخش: ${err.message ?: "نامشخص"}")
                }
            }
        }
    }

    fun clearMedia() {
        playbackJob?.cancel()
        clearMultiViewSlots()
        broadcastTelemetryJob?.cancel()
        broadcastTelemetryRefreshJob?.cancel()
        _broadcastTelemetry.value = BroadcastMatchTelemetry()
        _broadcast.update {
            it.copy(
                streamUrl = null,
                qualities = emptyList(),
                activeQualityIndex = 0,
                isFullscreen = false,
                activeProgramId = null,
                activeProgramTitle = "پخش موردنظرت را انتخاب کن",
                activeSourceLabel = "پخش زنده",
                playerStatus = "یک بازی را انتخاب کن تا پخش زنده شروع شود."
            )
        }
    }

    private fun findMatchEntryForBroadcastTitle(
        displayTitle: String,
        leagues: List<LeagueGroup>
    ): MatchEntry? {
        if (displayTitle.isBlank() || leagues.isEmpty()) return null
        fun norm(value: String): String =
            value.replace('ي', 'ی').replace('ك', 'ک').replace('\u200C', ' ').trim()
        val normTitle = norm(displayTitle)
        for (league in leagues) {
            for (match in league.matches) {
                val h = norm(match.host.name)
                val g = norm(match.guest.name)
                if ((h.length >= 3 && g.length >= 3 && normTitle.contains(h) && normTitle.contains(g)) ||
                    SportsRepository.areProgramsSameMatch(displayTitle, "${match.host.name} - ${match.guest.name}")
                ) {
                    return MatchEntry(
                        match = match,
                        leagueTitle = league.title,
                        sport = league.sport,
                        leagueLogoUrl = league.logoUrl
                    )
                }
            }
        }
        return null
    }

    private fun resolveAndLoadBroadcastTelemetry(
        displayTitle: String,
        leagues: List<LeagueGroup>
    ) {
        broadcastTelemetryJob?.cancel()
        broadcastTelemetryRefreshJob?.cancel()
        val matched = findMatchEntryForBroadcastTitle(displayTitle, leagues)
        if (matched == null) {
            _broadcastTelemetry.value = BroadcastMatchTelemetry()
            return
        }
        val canFetchDetails = matched.sport == 1 &&
            matched.match.id.isNotBlank() &&
            matched.match.id.all(Char::isDigit)
        _broadcastTelemetry.value = BroadcastMatchTelemetry(
            match = matched.match,
            leagueTitle = matched.leagueTitle,
            leagueLogoUrl = matched.leagueLogoUrl,
            sport = matched.sport,
            isLoadingDetails = canFetchDetails
        )
        if (!canFetchDetails) return

        val matchId = matched.match.id
        broadcastTelemetryJob = viewModelScope.launch {
            val eventsDeferred = async { runCatching { repository.fetchVarzesh3Events(matchId) }.getOrNull() }
            val detailsDeferred = async { runCatching { repository.fetchVarzesh3MatchDetails(matchId) }.getOrNull() }
            val events = eventsDeferred.await()
            val detailInfo = detailsDeferred.await()
            _broadcastTelemetry.update { current ->
                if (current.match?.id != matchId) current
                else current.copy(
                    events = events ?: current.events,
                    detailInfo = detailInfo ?: current.detailInfo,
                    isLoadingDetails = false
                )
            }
        }
    }

    private fun syncBroadcastTelemetryFromLeagues(leagues: List<LeagueGroup>) {
        syncMultiViewTelemetryFromLeagues(leagues)
        val activeProgramId = _broadcast.value.activeProgramId
        if (activeProgramId == null || activeProgramId.startsWith("highlight_")) return
        val current = _broadcastTelemetry.value
        val existingMatchId = current.match?.id
        val updatedEntry = if (!existingMatchId.isNullOrBlank()) {
            findMatchEntryById(leagues, existingMatchId)
        } else {
            findMatchEntryForBroadcastTitle(_broadcast.value.activeProgramTitle, leagues)
        } ?: return

        if (existingMatchId.isNullOrBlank()) {
            resolveAndLoadBroadcastTelemetry(_broadcast.value.activeProgramTitle, leagues)
            return
        }

        val prevHostGoals = current.match?.goals?.host
        val prevGuestGoals = current.match?.goals?.guest
        val nextHostGoals = updatedEntry.match.goals?.host
        val nextGuestGoals = updatedEntry.match.goals?.guest
        val scoreIncreased = prevHostGoals != null && prevGuestGoals != null &&
            nextHostGoals != null && nextGuestGoals != null &&
            (nextHostGoals > prevHostGoals || nextGuestGoals > prevGuestGoals)

        val canFetchLiveDetails = updatedEntry.sport == 1 &&
            updatedEntry.match.isLive &&
            updatedEntry.match.id.all(Char::isDigit)

        if (!canFetchLiveDetails) {
            _broadcastTelemetry.update { state ->
                state.copy(
                    match = updatedEntry.match,
                    leagueTitle = updatedEntry.leagueTitle.ifBlank { state.leagueTitle },
                    leagueLogoUrl = updatedEntry.leagueLogoUrl.ifBlank { state.leagueLogoUrl },
                    sport = updatedEntry.sport
                )
            }
            return
        }

        val matchId = updatedEntry.match.id
        broadcastTelemetryRefreshJob?.cancel()
        broadcastTelemetryRefreshJob = viewModelScope.launch {
            if (scoreIncreased && nextHostGoals != null && nextGuestGoals != null) {
                // Fetch fresh events BEFORE publishing the incremented score so the real new scorer is ready atomically
                val freshEvents = withTimeoutOrNull(2_000L) {
                    runCatching { repository.fetchVarzesh3Events(matchId) }.getOrNull()
                }
                if (_broadcastTelemetry.value.match?.id == matchId) {
                    _broadcastTelemetry.update { state ->
                        state.copy(
                            match = updatedEntry.match,
                            leagueTitle = updatedEntry.leagueTitle.ifBlank { state.leagueTitle },
                            leagueLogoUrl = updatedEntry.leagueLogoUrl.ifBlank { state.leagueLogoUrl },
                            sport = updatedEntry.sport,
                            events = freshEvents ?: state.events
                        )
                    }
                }

                // Refresh detailed stats/lineups concurrently
                val detailDeferred = async {
                    runCatching { repository.fetchVarzesh3MatchDetails(matchId) }.getOrNull()
                }

                // If the events API hasn't registered the new goalscorer yet, poll briefly so the real scorer pops in fast
                val expectedTotal = nextHostGoals + nextGuestGoals
                var latestEvents = freshEvents ?: _broadcastTelemetry.value.events
                fun hasEventForNewScore(list: List<MatchEvent>): Boolean {
                    val goals = list.filter { it.eventType == 1 }
                    return goals.any { it.hostScore == nextHostGoals && it.guestScore == nextGuestGoals } ||
                        goals.size >= expectedTotal
                }
                if (!hasEventForNewScore(latestEvents)) {
                    for (retryDelayMs in longArrayOf(3_000L, 4_000L)) {
                        delay(retryDelayMs)
                        if (_broadcastTelemetry.value.match?.id != matchId) break
                        val retryEvents = runCatching { repository.fetchVarzesh3Events(matchId) }.getOrNull()
                        if (retryEvents != null) {
                            latestEvents = retryEvents
                            _broadcastTelemetry.update { state ->
                                if (state.match?.id != matchId) state else state.copy(events = retryEvents)
                            }
                            if (hasEventForNewScore(retryEvents)) break
                        }
                    }
                }

                val detailInfo = detailDeferred.await()
                if (detailInfo != null && _broadcastTelemetry.value.match?.id == matchId) {
                    _broadcastTelemetry.update { state ->
                        if (state.match?.id != matchId) state else state.copy(detailInfo = detailInfo)
                    }
                }
            } else {
                _broadcastTelemetry.update { state ->
                    state.copy(
                        match = updatedEntry.match,
                        leagueTitle = updatedEntry.leagueTitle.ifBlank { state.leagueTitle },
                        leagueLogoUrl = updatedEntry.leagueLogoUrl.ifBlank { state.leagueLogoUrl },
                        sport = updatedEntry.sport
                    )
                }
                val eventsDeferred = async { runCatching { repository.fetchVarzesh3Events(matchId) }.getOrNull() }
                val detailsDeferred = async { runCatching { repository.fetchVarzesh3MatchDetails(matchId) }.getOrNull() }
                val events = eventsDeferred.await()
                val detailInfo = detailsDeferred.await()
                if (_broadcastTelemetry.value.match?.id == matchId) {
                    _broadcastTelemetry.update { state ->
                        state.copy(
                            events = events ?: state.events,
                            detailInfo = detailInfo ?: state.detailInfo
                        )
                    }
                }
            }
        }
    }

    fun onPlayerError(message: String) {
        _broadcast.update {
            it.copy(playerStatus = "خطا در پخش: $message")
        }
    }

    fun refreshLiveScores(silent: Boolean = false, isUserInitiated: Boolean = false) {
        if (_scores.value.isLoading) {
            if (isUserInitiated) {
                _scores.update { it.copy(isManualScoreSyncing = true) }
            }
            return
        }
        viewModelScope.launch {
            executeLiveScoresFetch(silent = silent, isUserInitiated = isUserInitiated)
        }
    }

    private suspend fun executeLiveScoresFetch(
        silent: Boolean = false,
        isUserInitiated: Boolean = false
    ): Boolean {
        if (_scores.value.isLoading) {
            if (isUserInitiated) {
                _scores.update { it.copy(isManualScoreSyncing = true) }
            }
            return _scores.value.leagues.isNotEmpty()
        }
        _scores.update {
            it.copy(
                isLoading = true,
                isManualScoreSyncing = isUserInitiated,
                statusText = if (it.leagues.isEmpty() && !silent) "در حال دریافت نتایج…" else it.statusText
            )
        }
        try {
            val result = runCatching {
                repository.fetchVarzesh3LiveScores()
            }
            return result.fold(
                onSuccess = { leagues ->
                    val computed = withContext(Dispatchers.Default) {
                        val allEntries = leagues.flatMap { league ->
                            league.matches.map { match ->
                                MatchEntry(match = match, leagueTitle = league.title, sport = league.sport)
                            }
                        }
                        val liveEntries = allEntries.filter { it.match.isLive }
                        val upcomingEntries = allEntries
                            .filter { !it.match.isLive && it.match.goals == null }
                            .sortedBy { it.match.startOnUtc }
                        val finishedEntries = allEntries.filter { !it.match.isLive && it.match.goals != null }
                        val featured = (liveEntries + upcomingEntries + finishedEntries).take(7)
                        Triple(allEntries.size, liveEntries.size, featured)
                    }
                    val (totalCount, liveCount, featured) = computed

                    val nowMs = System.currentTimeMillis()
                    val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date(nowMs))
                    val autoFilter = if (!_scores.value.filterTouched) {
                        if (liveCount > 0) ScoreFilter.LIVE else ScoreFilter.ALL
                    } else {
                        _scores.value.filter
                    }

                    val shownCount = if (autoFilter == ScoreFilter.LIVE) liveCount else totalCount
                    val label = if (autoFilter == ScoreFilter.LIVE) "بازی در جریان" else "بازی در فهرست"
                    _scores.update {
                        it.copy(
                            leagues = leagues,
                            featuredMatches = featured,
                            liveCount = liveCount,
                            filter = autoFilter,
                            isLoading = false,
                            isManualScoreSyncing = false,
                            lastUpdatedTime = SportsRepository.toPersianDigits(timeStr),
                            lastUpdatedEpochMs = nowMs,
                            statusText = "${SportsRepository.toPersianDigits(shownCount)} $label · ${SportsRepository.toPersianDigits(timeStr)}"
                        )
                    }

                    processWatchedMatchesDiff(leagues)
                    enrichMergedGamesVisuals()
                    syncOpenMatchDetailFromLeagues(leagues)
                    syncBroadcastTelemetryFromLeagues(leagues)

                    pendingDeepLinkMatchId?.let { targetId ->
                        pendingDeepLinkMatchId = null
                        findMatchEntryById(leagues, targetId)?.let { entry ->
                            _currentTab.value = AppTab.SCORES
                            openMatchDetail(entry.match, entry.leagueTitle, entry.sport)
                        }
                    }
                    true
                },
                onFailure = { err ->
                    _scores.update {
                        it.copy(
                            isLoading = false,
                            isManualScoreSyncing = false,
                            statusText = "خطا در دریافت: ${err.message ?: "اتصال برقرار نشد"}"
                        )
                    }
                    false
                }
            )
        } finally {
            _scores.update { state ->
                if (state.isLoading || state.isManualScoreSyncing) {
                    state.copy(isLoading = false, isManualScoreSyncing = false)
                } else {
                    state
                }
            }
        }
    }

    fun openMatchDetail(match: MatchSummary, leagueTitle: String, sport: Int) {
        if (match.id.isBlank() || !match.id.all(Char::isDigit)) {
            showToast("شناسهٔ این مسابقه برای نمایش جزئیات موجود نیست.")
            return
        }
        detailJob?.cancel()
        highlightJob?.cancel()

        val resolvedLeagueLogo = _scores.value.leagues
            .firstOrNull { it.title == leagueTitle && it.sport == sport }?.logoUrl
            ?.ifBlank { null }
            ?: _scores.value.leagues.firstOrNull { it.title == leagueTitle }?.logoUrl.orEmpty()

        _detail.value = MatchDetailUiState(
            isOpen = true,
            match = match,
            leagueTitle = leagueTitle,
            leagueLogoUrl = resolvedLeagueLogo,
            sport = sport,
            activeTab = DetailTab.TIMELINE,
            isLoadingEvents = sport == 1,
            isLoadingDetails = sport == 1,
            eventsMessage = if (sport != 1) "رویدادهای این رشته در API فعلی موجود نیست؛ صفحهٔ کامل مسابقه را باز کن." else null,
            detailsMessage = if (sport != 1) "آمار و ترکیب این رشته در API فعلی موجود نیست." else null
        )

        startOrRestartScorePolling()
        if (sport != 1) return

        detailJob = viewModelScope.launch {
            val eventsDeferred = async { runCatching { repository.fetchVarzesh3Events(match.id) } }
            val detailsDeferred = async { runCatching { repository.fetchVarzesh3MatchDetails(match.id) } }

            val eventsResult = eventsDeferred.await()
            _detail.update { state ->
                eventsResult.fold(
                    onSuccess = { list ->
                        state.copy(
                            events = list,
                            isLoadingEvents = false,
                            eventsMessage = if (list.isEmpty()) "هنوز رخدادی برای این بازی ثبت نشده است." else null
                        )
                    },
                    onFailure = {
                        state.copy(
                            isLoadingEvents = false,
                            eventsMessage = "دریافت رخدادها در حال حاضر ممکن نیست."
                        )
                    }
                )
            }

            val detailsResult = detailsDeferred.await()
            _detail.update { state ->
                detailsResult.fold(
                    onSuccess = { info ->
                        state.copy(
                            detailInfo = info,
                            isLoadingDetails = false,
                            detailsMessage = null
                        )
                    },
                    onFailure = {
                        state.copy(
                            isLoadingDetails = false,
                            detailsMessage = "آمار و ترکیب فعلاً در دسترس نیست؛ تایم‌لاین و صفحهٔ کامل بازی قابل مشاهده‌اند."
                        )
                    }
                )
            }
        }
    }

    fun selectDetailTab(tab: DetailTab) {
        if (tab != DetailTab.TIMELINE) {
            closeHighlightVideo()
        }
        _detail.update { it.copy(activeTab = tab) }
    }

    fun toggleHighlightVideo(event: MatchEvent) {
        if (event.videoId.isBlank()) return
        if (_detail.value.activeHighlightEventId == event.id) {
            closeHighlightVideo()
            return
        }
        highlightJob?.cancel()
        _detail.update {
            it.copy(
                activeHighlightEventId = event.id,
                highlightVideo = null,
                isLoadingHighlight = true,
                highlightStatus = "در حال آماده‌سازی ویدئوی صحنه…"
            )
        }
        highlightJob = viewModelScope.launch {
            runCatching {
                repository.fetchVarzesh3HighlightVideo(event.videoId)
            }.onSuccess { video ->
                _detail.update {
                    it.copy(
                        highlightVideo = video,
                        isLoadingHighlight = false,
                        highlightStatus = ""
                    )
                }
            }.onFailure { err ->
                _detail.update {
                    it.copy(
                        isLoadingHighlight = false,
                        highlightStatus = "پخش این صحنه ممکن نیست: ${err.message ?: "خطا"}"
                    )
                }
            }
        }
    }

    fun closeHighlightVideo() {
        highlightJob?.cancel()
        _detail.update {
            it.copy(
                activeHighlightEventId = null,
                highlightVideo = null,
                isLoadingHighlight = false,
                highlightStatus = ""
            )
        }
    }

    private fun syncOpenMatchDetailFromLeagues(leagues: List<LeagueGroup>) {
        val currentDetail = _detail.value
        val activeMatch = currentDetail.match
        if (!currentDetail.isOpen || activeMatch == null) return

        val updatedEntry = findMatchEntryById(leagues, activeMatch.id) ?: return
        _detail.update {
            it.copy(
                match = updatedEntry.match,
                leagueLogoUrl = updatedEntry.leagueLogoUrl.ifBlank { it.leagueLogoUrl }
            )
        }

        if (updatedEntry.sport == 1 && updatedEntry.match.isLive) {
            viewModelScope.launch {
                runCatching { repository.fetchVarzesh3Events(updatedEntry.match.id) }
                    .onSuccess { list ->
                        if (_detail.value.isOpen && _detail.value.match?.id == updatedEntry.match.id) {
                            _detail.update { state ->
                                state.copy(
                                    events = list,
                                    eventsMessage = if (list.isEmpty()) "هنوز رخدادی برای این بازی ثبت نشده است." else null
                                )
                            }
                        }
                    }
            }
        }
    }

    fun closeMatchDetail() {
        detailJob?.cancel()
        highlightJob?.cancel()
        _detail.value = MatchDetailUiState(isOpen = false)
        startOrRestartScorePolling()
    }

    fun toggleFavoriteTeam(team: TeamInfo, leagueTitle: String, sport: Int) {
        val cleanName = team.name.trim()
        if (cleanName.isBlank()) return
        val current = _favoriteTeams.value
        val exists = current.any { WorldTeamDirectory.areTeamNamesEquivalent(it.name, cleanName) }
        val updated = if (exists) {
            current.filterNot { WorldTeamDirectory.areTeamNamesEquivalent(it.name, cleanName) }
        } else {
            val directoryFallback = WorldTeamDirectory.findEntryByName(cleanName)
            current + FavoriteTeam(
                name = cleanName,
                logoUrl = team.logoUrl.ifBlank { directoryFallback?.logoUrl.orEmpty() },
                leagueTitle = leagueTitle.ifBlank { directoryFallback?.leagueTitle.orEmpty() },
                sport = sport
            )
        }
        _favoriteTeams.value = updated
        viewModelScope.launch { settingsStore.saveFavoriteTeams(updated) }
        showToast(if (exists) "$cleanName از علاقه‌مندی‌ها حذف شد." else "$cleanName به تیم‌های محبوب اضافه شد.")
    }

    fun updateTeamSearchQuery(query: String) {
        teamSearchJob?.cancel()
        val clean = query.trim()
        if (clean.isBlank()) {
            _teamSearch.value = TeamSearchUiState(query = "", results = emptyList(), isSearching = false)
            return
        }

        // Instant zero-latency matches from loaded leagues + WorldTeamDirectory (Persian & English)
        val currentLeagues = _scores.value.leagues
        val normClean = WorldTeamDirectory.normalize(clean)
        val instantMerged = linkedMapOf<String, TeamSearchResult>()

        currentLeagues.forEach { league ->
            league.matches.forEach { match ->
                listOf(match.host, match.guest).forEach { team ->
                    val normTeam = WorldTeamDirectory.normalize(team.name)
                    val normLeague = WorldTeamDirectory.normalize(league.title)
                    if (normTeam.isNotBlank() &&
                        (normTeam.contains(normClean) ||
                            normLeague.contains(normClean) ||
                            WorldTeamDirectory.areTeamNamesEquivalent(team.name, clean))
                    ) {
                        val key = WorldTeamDirectory.canonicalKey(team.name)
                        if (!instantMerged.containsKey(key)) {
                            instantMerged[key] = TeamSearchResult(team, league.title, league.sport)
                        }
                    }
                }
            }
        }

        WorldTeamDirectory.search(clean, limit = 18).forEach { item ->
            val key = WorldTeamDirectory.canonicalKey(item.team.name)
            val existing = instantMerged[key]
            if (existing == null) {
                instantMerged[key] = item
            } else if (existing.team.logoUrl.isBlank() && item.team.logoUrl.isNotBlank()) {
                instantMerged[key] = existing.copy(
                    team = existing.team.copy(logoUrl = item.team.logoUrl),
                    leagueTitle = existing.leagueTitle.ifBlank { item.leagueTitle }
                )
            }
        }

        val instantList = instantMerged.values.take(18)

        if (clean.length < 2) {
            _teamSearch.value = TeamSearchUiState(
                query = query,
                results = instantList,
                isSearching = false
            )
            return
        }

        _teamSearch.value = TeamSearchUiState(
            query = query,
            results = instantList,
            isSearching = true
        )

        teamSearchJob = viewModelScope.launch {
            delay(240L)
            val remoteResults = runCatching {
                repository.searchTeams(clean, currentLeagues)
            }.getOrDefault(instantList)
            val finalResults = if (remoteResults.isNotEmpty()) remoteResults else instantList
            if (WorldTeamDirectory.normalize(_teamSearch.value.query) == normClean) {
                _teamSearch.value = TeamSearchUiState(
                    query = query,
                    results = finalResults,
                    isSearching = false
                )
            }
        }
    }

    fun openTeamProfile(team: TeamInfo, leagueTitle: String = "", sport: Int = 1) {
        val cleanName = team.name.trim()
        if (cleanName.isBlank()) return

        val teamMatches = _scores.value.leagues.flatMap { league ->
            league.matches.filter { m ->
                m.host.name.equals(cleanName, ignoreCase = true) ||
                    m.guest.name.equals(cleanName, ignoreCase = true)
            }.map { m ->
                MatchEntry(match = m, leagueTitle = league.title, sport = league.sport)
            }
        }
        val resolvedLeague = leagueTitle.ifBlank { teamMatches.firstOrNull()?.leagueTitle.orEmpty() }
        val resolvedLogo = team.logoUrl.ifBlank {
            teamMatches.firstOrNull()?.let { entry ->
                if (entry.match.host.name.equals(cleanName, ignoreCase = true)) entry.match.host.logoUrl
                else entry.match.guest.logoUrl
            }.orEmpty()
        }
        val broadcastMatches = _broadcast.value.mergedGames.filter { game ->
            game.title.contains(cleanName, ignoreCase = true)
        }
        val detailState = _detail.value
        val matchingLineup = when {
            detailState.match?.host?.name.equals(cleanName, ignoreCase = true) -> detailState.detailInfo?.hostLineup
            detailState.match?.guest?.name.equals(cleanName, ignoreCase = true) -> detailState.detailInfo?.guestLineup
            else -> null
        }
        val relatedNews = _news.value.articles.filter { article ->
            article.title.contains(cleanName, ignoreCase = true) ||
                article.summary.contains(cleanName, ignoreCase = true)
        }.take(6)

        _selectedTeamProfile.value = TeamProfileData(
            teamName = cleanName,
            logoUrl = resolvedLogo,
            leagueTitle = resolvedLeague,
            sport = teamMatches.firstOrNull()?.sport ?: sport,
            matches = teamMatches,
            broadcastGames = broadcastMatches,
            squadPlayers = matchingLineup?.let { it.starters + it.bench }.orEmpty(),
            formation = matchingLineup?.formation.orEmpty(),
            coach = matchingLineup?.coach.orEmpty(),
            relatedNews = relatedNews
        )
    }

    fun closeTeamProfile() {
        _selectedTeamProfile.value = null
    }

    fun openPlayerProfile(player: LineupPlayer, teamName: String, teamLogoUrl: String) {
        val detailState = _detail.value
        val playerName = player.name.trim()
        val matchLabel = detailState.match?.let { "${it.host.name} - ${it.guest.name}" }.orEmpty()
        val matchingEvents = detailState.events.filter { ev ->
            playerName.isNotBlank() && (
                ev.strikerName.contains(playerName, ignoreCase = true) ||
                    ev.assisterName.contains(playerName, ignoreCase = true) ||
                    ev.description.contains(playerName, ignoreCase = true)
                )
        }
        var goals = 0
        var assists = 0
        var cards = 0
        val contributions = matchingEvents.map { ev ->
            if (ev.eventType == 1 && ev.strikerName.contains(playerName, ignoreCase = true)) goals += 1
            if (ev.assisterName.contains(playerName, ignoreCase = true)) assists += 1
            if (ev.description.contains("کارت")) cards += 1
            PlayerMatchContribution(
                minute = ev.time,
                title = ev.titleLabel,
                detail = ev.description,
                eventType = ev.eventType
            )
        }

        _selectedPlayerProfile.value = PlayerProfileData(
            player = player,
            teamName = teamName,
            teamLogoUrl = teamLogoUrl,
            leagueTitle = detailState.leagueTitle,
            matchLabel = matchLabel,
            contributions = contributions,
            goalsCount = goals,
            assistsCount = assists,
            cardsCount = cards
        )
    }

    fun openPlayerProfileByName(playerName: String, teamName: String, teamLogoUrl: String) {
        val cleanName = playerName.trim()
        if (cleanName.isBlank()) return
        val detailInfo = _detail.value.detailInfo
        val allPlayers = buildList {
            detailInfo?.hostLineup?.let { addAll(it.starters); addAll(it.bench) }
            detailInfo?.guestLineup?.let { addAll(it.starters); addAll(it.bench) }
        }
        val matched = allPlayers.firstOrNull { it.name.contains(cleanName, ignoreCase = true) }
            ?: LineupPlayer(name = cleanName)
        openPlayerProfile(matched, teamName, teamLogoUrl)
    }

    fun closePlayerProfile() {
        _selectedPlayerProfile.value = null
    }

    // -------------------------------------------------------------------------
    // Landscape Multi-View Simultaneous Playback
    // -------------------------------------------------------------------------

    fun setMultiViewPickerOpen(open: Boolean) {
        _broadcast.update { it.copy(isMultiViewPickerOpen = open) }
    }

    fun toggleMultiViewLayoutMode() {
        _broadcast.update { state ->
            val next = if (state.multiViewLayoutMode == MultiViewLayoutMode.GRID) {
                MultiViewLayoutMode.FOCUS
            } else {
                MultiViewLayoutMode.GRID
            }
            state.copy(multiViewLayoutMode = next)
        }
    }

    fun selectMultiViewAudioSlot(slotKey: String) {
        _broadcast.update { state ->
            val next = if (state.multiViewAudioSlotKey == slotKey) "" else slotKey
            state.copy(multiViewAudioSlotKey = next)
        }
    }

    fun addGameToMultiView(
        game: MergedBroadcastGame,
        preferredSource: BroadcastSource? = null
    ) {
        val state = _broadcast.value
        val sourceIds = game.sources.values.map { it.id }.toSet()
        if (state.activeProgramId != null && state.activeProgramId in sourceIds) {
            showToast("این بازی در حال حاضر پخش اصلی است.")
            return
        }
        val existingSlot = state.multiViewSlots.firstOrNull { slot ->
            slot.slotKey == game.key || slot.programId in sourceIds
        }
        if (existingSlot != null) {
            removeMultiViewSlot(existingSlot.slotKey)
            return
        }
        if (state.multiViewSlots.size >= MAX_MULTI_VIEW_EXTRA_SLOTS) {
            showToast("حداکثر ۴ بازی به‌صورت همزمان قابل پخش است.")
            return
        }

        val orderedSources = buildList {
            preferredSource?.let { src ->
                game.sources[src]?.let { add(src to it) }
            }
            if (state.filter == BroadcastFilter.ANTEN) {
                game.sources[BroadcastSource.ANTEN]?.let { add(BroadcastSource.ANTEN to it) }
            } else if (state.filter == BroadcastFilter.APARAT) {
                game.sources[BroadcastSource.APARAT]?.let { add(BroadcastSource.APARAT to it) }
            }
            game.sources[BroadcastSource.APARAT]?.let { add(BroadcastSource.APARAT to it) }
            game.sources[BroadcastSource.ANTEN]?.let { add(BroadcastSource.ANTEN to it) }
            game.sources.entries.forEach { add(it.key to it.value) }
        }.distinctBy { it.first }

        val primaryChoice = orderedSources.firstOrNull() ?: return
        val (source, program) = primaryChoice
        val matched = findMatchEntryForBroadcastTitle(game.title, _scores.value.leagues)
        val initialTelemetry = if (matched != null) {
            BroadcastMatchTelemetry(
                match = matched.match,
                leagueTitle = matched.leagueTitle,
                leagueLogoUrl = matched.leagueLogoUrl,
                sport = matched.sport
            )
        } else {
            BroadcastMatchTelemetry()
        }

        val slot = MultiViewSlot(
            slotKey = game.key,
            programId = program.id,
            title = game.title,
            sourceLabel = "پخش از ${source.titleFa}",
            source = source,
            statusText = "در حال دریافت پخش…",
            isLoading = true,
            leagueTitle = game.leagueTitle.ifBlank { matched?.leagueTitle.orEmpty() },
            hostLogoUrl = game.hostLogoUrl,
            guestLogoUrl = game.guestLogoUrl,
            telemetry = initialTelemetry
        )

        _broadcast.update { current ->
            if (current.multiViewSlots.size >= MAX_MULTI_VIEW_EXTRA_SLOTS ||
                current.multiViewSlots.any { it.slotKey == game.key }
            ) {
                current
            } else {
                val updatedSlots = current.multiViewSlots + slot
                current.copy(
                    multiViewSlots = updatedSlots,
                    isMultiViewPickerOpen = if (updatedSlots.size >= MAX_MULTI_VIEW_EXTRA_SLOTS) {
                        false
                    } else {
                        current.isMultiViewPickerOpen
                    }
                )
            }
        }

        resolveMultiViewSlotStream(
            slotKey = game.key,
            candidateSources = orderedSources
        )
    }

    fun retryMultiViewSlot(slotKey: String) {
        val state = _broadcast.value
        val slot = state.multiViewSlots.firstOrNull { it.slotKey == slotKey } ?: return
        val game = state.mergedGames.firstOrNull {
            it.key == slotKey || it.sources.values.any { prog -> prog.id == slot.programId }
        }
        val candidates = if (game != null) {
            buildList {
                game.sources[slot.source]?.let { add(slot.source to it) }
                game.sources.entries.forEach { if (it.key != slot.source) add(it.key to it.value) }
            }
        } else {
            listOf(
                slot.source to BroadcastProgram(
                    id = slot.programId,
                    title = slot.title,
                    time = "",
                    isLive = true,
                    source = slot.source
                )
            )
        }
        _broadcast.update { current ->
            current.copy(
                multiViewSlots = current.multiViewSlots.map { item ->
                    if (item.slotKey == slotKey) {
                        item.copy(
                            isLoading = true,
                            errorMessage = null,
                            statusText = "در حال تلاش مجدد…"
                        )
                    } else {
                        item
                    }
                }
            )
        }
        resolveMultiViewSlotStream(slotKey = slotKey, candidateSources = candidates)
    }

    fun removeMultiViewSlot(slotKey: String) {
        multiViewJobs.remove(slotKey)?.cancel()
        _broadcast.update { current ->
            val remaining = current.multiViewSlots.filterNot { it.slotKey == slotKey }
            val nextAudio = if (current.multiViewAudioSlotKey == slotKey) {
                MULTI_VIEW_PRIMARY_KEY
            } else {
                current.multiViewAudioSlotKey
            }
            current.copy(
                multiViewSlots = remaining,
                multiViewAudioSlotKey = nextAudio
            )
        }
    }

    fun swapMultiViewSlotToPrimary(slotKey: String) {
        val current = _broadcast.value
        val target = current.multiViewSlots.firstOrNull { it.slotKey == slotKey } ?: return
        val targetUrl = target.streamUrl ?: return

        val prevPrimaryProgramId = current.activeProgramId
        val prevPrimaryUrl = current.streamUrl
        val prevPrimaryTelemetry = _broadcastTelemetry.value

        val demotedPrimary = if (!prevPrimaryProgramId.isNullOrBlank() && !prevPrimaryUrl.isNullOrBlank()) {
            val prevGame = current.mergedGames.firstOrNull { g ->
                g.sources.values.any { it.id == prevPrimaryProgramId }
            }
            val prevSource = prevGame?.sources?.entries?.firstOrNull { it.value.id == prevPrimaryProgramId }?.key
                ?: if (current.activeSourceLabel.contains(BroadcastSource.APARAT.titleFa)) {
                    BroadcastSource.APARAT
                } else {
                    BroadcastSource.ANTEN
                }
            MultiViewSlot(
                slotKey = prevGame?.key ?: prevPrimaryProgramId,
                programId = prevPrimaryProgramId,
                title = current.activeProgramTitle,
                sourceLabel = current.activeSourceLabel,
                source = prevSource,
                streamUrl = prevPrimaryUrl,
                qualities = current.qualities,
                activeQualityIndex = current.activeQualityIndex,
                statusText = current.playerStatus,
                errorMessage = null,
                isLoading = false,
                leagueTitle = prevGame?.leagueTitle ?: prevPrimaryTelemetry.leagueTitle,
                hostLogoUrl = prevGame?.hostLogoUrl.orEmpty(),
                guestLogoUrl = prevGame?.guestLogoUrl.orEmpty(),
                telemetry = prevPrimaryTelemetry
            )
        } else {
            null
        }

        val updatedSlots = current.multiViewSlots.mapNotNull { slot ->
            if (slot.slotKey == slotKey) demotedPrimary else slot
        }

        val nextAudioKey = when (current.multiViewAudioSlotKey) {
            slotKey -> MULTI_VIEW_PRIMARY_KEY
            MULTI_VIEW_PRIMARY_KEY -> demotedPrimary?.slotKey ?: MULTI_VIEW_PRIMARY_KEY
            else -> current.multiViewAudioSlotKey
        }

        playbackJob?.cancel()
        _broadcastTelemetry.value = target.telemetry
        resolveAndLoadBroadcastTelemetry(displayTitle = target.title, leagues = _scores.value.leagues)

        _broadcast.update { state ->
            state.copy(
                activeProgramId = target.programId,
                activeProgramTitle = target.title,
                activeSourceLabel = target.sourceLabel,
                qualities = target.qualities,
                activeQualityIndex = target.activeQualityIndex,
                streamUrl = targetUrl,
                playerStatus = "${target.title} در پخش اصلی فعال شد.",
                multiViewSlots = updatedSlots,
                multiViewAudioSlotKey = nextAudioKey
            )
        }
    }

    fun clearMultiViewSlots() {
        multiViewJobs.values.forEach { it.cancel() }
        multiViewJobs.clear()
        _broadcast.update { current ->
            if (current.multiViewSlots.isEmpty() && !current.isMultiViewPickerOpen && current.multiViewAudioSlotKey == MULTI_VIEW_PRIMARY_KEY) {
                current
            } else {
                current.copy(
                    multiViewSlots = emptyList(),
                    isMultiViewPickerOpen = false,
                    multiViewAudioSlotKey = MULTI_VIEW_PRIMARY_KEY
                )
            }
        }
    }

    private fun resolveMultiViewSlotStream(
        slotKey: String,
        candidateSources: List<Pair<BroadcastSource, BroadcastProgram>>
    ) {
        multiViewJobs.remove(slotKey)?.cancel()
        val currentSettings = _settings.value
        val job = viewModelScope.launch {
            var resolvedUrl: String? = null
            var resolvedQualities: List<StreamQuality> = emptyList()
            var resolvedIndex = 0
            var resolvedSource: BroadcastSource = candidateSources.first().first
            var resolvedProgramId: String = candidateSources.first().second.id
            var lastError: String? = null

            for ((source, program) in candidateSources) {
                runCatching {
                    val qualities = repository.fetchQualitiesForProgram(
                        program = program,
                        customAntenUrl = currentSettings.customAntenUrl,
                        antenToken = currentSettings.antenBearerToken
                    )
                    if (qualities.isEmpty()) {
                        error("کیفیتی برای این پخش پیدا نشد.")
                    }
                    // Prefer a mid/standard quality index for secondary streams when multiple discrete streams exist
                    val preferredIdx = qualities.indexOfFirst {
                        it.label.contains("معمولی") || it.label.contains("۴۸۰") || it.label.contains("480")
                    }.takeIf { it >= 0 } ?: 0
                    val url = repository.resolveStreamUrl(qualities[preferredIdx], currentSettings.antenBearerToken)
                    Triple(qualities, preferredIdx, url)
                }.onSuccess { (qualities, idx, url) ->
                    resolvedQualities = qualities
                    resolvedIndex = idx
                    resolvedUrl = url
                    resolvedSource = source
                    resolvedProgramId = program.id
                }.onFailure { err ->
                    lastError = if (err is HttpStatusException && err.code == 404) {
                        "این پخش فعلاً در دسترس نیست."
                    } else {
                        err.message ?: "خطا در دریافت پخش"
                    }
                }
                if (!resolvedUrl.isNullOrBlank()) break
            }

            _broadcast.update { current ->
                current.copy(
                    multiViewSlots = current.multiViewSlots.map { slot ->
                        if (slot.slotKey != slotKey) {
                            slot
                        } else if (!resolvedUrl.isNullOrBlank()) {
                            slot.copy(
                                programId = resolvedProgramId,
                                source = resolvedSource,
                                sourceLabel = "پخش از ${resolvedSource.titleFa}",
                                qualities = resolvedQualities,
                                activeQualityIndex = resolvedIndex,
                                streamUrl = resolvedUrl,
                                isLoading = false,
                                errorMessage = null,
                                statusText = "آمادهٔ پخش"
                            )
                        } else {
                            slot.copy(
                                isLoading = false,
                                errorMessage = lastError ?: "خطا در دریافت پخش",
                                statusText = lastError ?: "خطا در دریافت پخش"
                            )
                        }
                    }
                )
            }
        }
        multiViewJobs[slotKey] = job
    }

    private fun syncMultiViewTelemetryFromLeagues(leagues: List<LeagueGroup>) {
        val currentSlots = _broadcast.value.multiViewSlots
        if (currentSlots.isEmpty()) return
        var changed = false
        val updatedSlots = currentSlots.map { slot ->
            val matched = slot.telemetry.match?.id?.takeIf { it.isNotBlank() }?.let { id ->
                findMatchEntryById(leagues, id)
            } ?: findMatchEntryForBroadcastTitle(slot.title, leagues)
            if (matched != null) {
                val updatedTelemetry = slot.telemetry.copy(
                    match = matched.match,
                    leagueTitle = matched.leagueTitle.ifBlank { slot.telemetry.leagueTitle },
                    leagueLogoUrl = matched.leagueLogoUrl.ifBlank { slot.telemetry.leagueLogoUrl },
                    sport = matched.sport
                )
                if (updatedTelemetry != slot.telemetry) {
                    changed = true
                    slot.copy(telemetry = updatedTelemetry)
                } else {
                    slot
                }
            } else {
                slot
            }
        }
        if (changed) {
            _broadcast.update { it.copy(multiViewSlots = updatedSlots) }
        }
    }
}
