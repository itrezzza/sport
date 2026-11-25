package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppTab
import com.example.data.model.BroadcastFilter
import com.example.data.model.BroadcastProgram
import com.example.data.model.BroadcastSource
import com.example.data.model.ConnectionSettings
import com.example.data.model.FavoriteTeam
import com.example.data.model.HighlightVideo
import com.example.data.model.LeagueGroup
import com.example.data.model.LineupPlayer
import com.example.data.model.MatchDetailInfo
import com.example.data.model.MatchEntry
import com.example.data.model.MatchEvent
import com.example.data.model.MatchHighlightItem
import com.example.data.model.MatchSummary
import com.example.data.model.MergedBroadcastGame
import com.example.data.model.NewsArticle
import com.example.data.model.NewsCategory
import com.example.data.model.NotificationSettings
import com.example.data.model.PlayerMatchContribution
import com.example.data.model.PlayerProfileData
import com.example.data.model.ScoreFilter
import com.example.data.model.SportCategory
import com.example.data.model.StreamQuality
import com.example.data.model.TeamInfo
import com.example.data.model.TeamProfileData
import com.example.data.model.WatchedMatch
import com.example.data.network.HttpStatusException
import com.example.data.network.SportsRepository
import com.example.data.preferences.SettingsStore
import com.example.notifications.MatchNotificationManager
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DetailTab(val labelFa: String) {
    TIMELINE("لحظه‌به‌لحظه"),
    STATS("آمار بازی"),
    LINEUP("ترکیب تیم‌ها")
}

data class BroadcastUiState(
    val filter: BroadcastFilter = BroadcastFilter.ALL,
    val mergedGames: List<MergedBroadcastGame> = emptyList(),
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
    val isLoadingHighlights: Boolean = false
)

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

class SportsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SportsRepository()
    private val settingsStore = SettingsStore(application.applicationContext)

    private val _currentTab = MutableStateFlow(AppTab.BROADCAST)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _settings = MutableStateFlow(ConnectionSettings())
    val settings: StateFlow<ConnectionSettings> = _settings.asStateFlow()

    private val _broadcast = MutableStateFlow(BroadcastUiState())
    val broadcast: StateFlow<BroadcastUiState> = _broadcast.asStateFlow()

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

    private val _favoriteTeams = MutableStateFlow<List<FavoriteTeam>>(emptyList())
    val favoriteTeams: StateFlow<List<FavoriteTeam>> = _favoriteTeams.asStateFlow()

    private val _selectedTeamProfile = MutableStateFlow<TeamProfileData?>(null)
    val selectedTeamProfile: StateFlow<TeamProfileData?> = _selectedTeamProfile.asStateFlow()

    private val _selectedPlayerProfile = MutableStateFlow<PlayerProfileData?>(null)
    val selectedPlayerProfile: StateFlow<PlayerProfileData?> = _selectedPlayerProfile.asStateFlow()

    private var pendingDeepLinkMatchId: String? = null

    private var programsJob: Job? = null
    private var enrichJob: Job? = null
    private var highlightsJob: Job? = null
    private var playbackJob: Job? = null
    private var detailJob: Job? = null
    private var highlightJob: Job? = null
    private var newsJob: Job? = null
    private var articleBodyJob: Job? = null
    private var pollingJob: Job? = null

    init {
        MatchNotificationManager.ensureChannels(application.applicationContext)
        viewModelScope.launch {
            val saved = settingsStore.settingsFlow.first()
            _settings.value = saved
            _notificationSettings.value = settingsStore.notificationSettingsFlow.first()
            val savedWatched = settingsStore.watchedMatchesFlow.first()
            _watchedMatches.value = savedWatched
            _favoriteTeams.value = settingsStore.favoriteTeamsFlow.first()
            syncWatchedRemindersAndMonitor(savedWatched, _notificationSettings.value)
            // Prioritize primary screens first so cold start renders smoothly without CPU/IO contention
            loadPrograms()
            refreshLiveScores()
            delay(450L)
            loadMatchHighlights()
            loadNews()
        }
        startOrRestartScorePolling()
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

    fun loadPrograms() {
        programsJob?.cancel()
        val currentSettings = _settings.value

        programsJob = viewModelScope.launch {
            _broadcast.update {
                it.copy(
                    isLoadingPrograms = true,
                    programsStatus = "در حال دریافت برنامهٔ مسابقات…"
                )
            }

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
            val antenRes = antenDeferred.await()
            val aparatRes = aparatDeferred.await()
            val antenList = antenRes.getOrDefault(emptyList())
            val aparatList = aparatRes.getOrDefault(emptyList())
            val merged = withContext(Dispatchers.Default) {
                repository.mergeBroadcastPrograms(
                    antenItems = antenList,
                    aparatItems = aparatList,
                    nowMs = repository.effectiveNowMs()
                )
            }
            val countFa = SportsRepository.toPersianDigits(merged.size)
            val hasFailure = antenRes.isFailure || aparatRes.isFailure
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
                    isLoadingPrograms = false,
                    programsStatus = statusMsg
                )
            }
            enrichMergedGamesVisuals()

            // Concurrently prefetch real posters, kickoff times & team crests from Anten match detail endpoints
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
            if (antenCandidates.isNotEmpty()) {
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
                    Triple(league.title, match, normalizeFa(match.host.name) to normalizeFa(match.guest.name))
                }
            }

            val nowMs = repository.effectiveNowMs()
            val updated = currentGames.map { game ->
                val normTitle = normalizeFa(game.title)
                var hLogo = game.hostLogoUrl
                var gLogo = game.guestLogoUrl
                var leagueName = game.leagueTitle
                var kickoffTime = game.time
                var isLive = if (game.isTomorrow) false else game.isLive

                val strictMatch = allMatches.firstOrNull { (_, m, normPair) ->
                    val (h, g) = normPair
                    (h.length >= 3 && g.length >= 3 && normTitle.contains(h) && normTitle.contains(g)) ||
                        SportsRepository.areProgramsSameMatch(game.title, "${m.host.name} - ${m.guest.name}")
                }

                if (strictMatch != null) {
                    val (matchedLeague, strictScoreMatch, _) = strictMatch
                    if (leagueName.isBlank()) leagueName = matchedLeague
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
                    leagueTitle = leagueName,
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
                    state.copy(
                        highlights = if (items.isNotEmpty()) items else state.highlights,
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
            _scores.update {
                it.copy(
                    isLoading = true,
                    isManualScoreSyncing = isUserInitiated,
                    statusText = if (it.leagues.isEmpty() && !silent) "در حال دریافت نتایج…" else it.statusText
                )
            }
            runCatching {
                repository.fetchVarzesh3LiveScores()
            }.onSuccess { leagues ->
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

                pendingDeepLinkMatchId?.let { targetId ->
                    pendingDeepLinkMatchId = null
                    findMatchEntryById(leagues, targetId)?.let { entry ->
                        _currentTab.value = AppTab.SCORES
                        openMatchDetail(entry.match, entry.leagueTitle, entry.sport)
                    }
                }
            }.onFailure { err ->
                _scores.update {
                    it.copy(
                        isLoading = false,
                        isManualScoreSyncing = false,
                        statusText = "خطا در دریافت: ${err.message ?: "اتصال برقرار نشد"}"
                    )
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
        val exists = current.any { it.name.equals(cleanName, ignoreCase = true) }
        val updated = if (exists) {
            current.filterNot { it.name.equals(cleanName, ignoreCase = true) }
        } else {
            current + FavoriteTeam(
                name = cleanName,
                logoUrl = team.logoUrl,
                leagueTitle = leagueTitle,
                sport = sport
            )
        }
        _favoriteTeams.value = updated
        viewModelScope.launch { settingsStore.saveFavoriteTeams(updated) }
        showToast(if (exists) "$cleanName از علاقه‌مندی‌ها حذف شد." else "$cleanName به تیم‌های محبوب اضافه شد.")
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
}
