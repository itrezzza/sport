package com.example

import android.content.Context
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppTab
import com.example.data.model.BroadcastProgram
import com.example.data.model.BroadcastSource
import com.example.data.model.LeagueGroup
import com.example.data.model.MULTI_VIEW_PRIMARY_KEY
import com.example.data.model.MatchGoals
import com.example.data.model.MatchHighlightItem
import com.example.data.model.MatchSummary
import com.example.data.model.MergedBroadcastGame
import com.example.data.model.MultiViewLayoutMode
import com.example.data.model.MultiViewSlot
import com.example.data.model.NewsArticle
import com.example.data.model.NewsCategory
import com.example.data.model.TeamInfo
import com.example.data.network.SportsRepository
import com.example.ui.components.BroadcastPlayerStage
import com.example.ui.components.FullscreenBroadcastPlayerOverlay
import com.example.ui.components.KeepActivityScreenOnEffect
import com.example.ui.components.KhateBaziBottomBar
import com.example.ui.components.KhateBaziTopBar
import com.example.ui.components.LiveScoreTicker
import com.example.ui.components.LiveScoresPullRefreshIndicator
import com.example.ui.components.StartupSplashOverlay
import com.example.ui.components.rememberBroadcastPlayerController
import com.example.ui.screens.BroadcastScreen
import com.example.ui.screens.HighlightsScreen
import com.example.ui.screens.NewsScreen
import com.example.ui.screens.ScoresScreen
import com.example.ui.theme.KhateBaziTheme
import com.example.ui.viewmodel.BroadcastUiState
import com.example.ui.viewmodel.NewsUiState
import com.example.ui.viewmodel.ScoresUiState
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("beIN", appName)
    }

    @Test
    fun `extractPosterUrl and team logos handle nested and relative formats`() {
        val obj = JSONObject().apply {
            put("posters", JSONArray().put(JSONObject().put("mobile", "uploads/big.jpg")))
            put("mobilePoster", "uploads/match_poster.webp")
            put("team1", JSONObject().put("logo", "http://match-cdn.varzesh3.ir/t1.png"))
            put("team2_logo", "/logos/t2.png")
        }

        val poster = SportsRepository.extractPosterUrl(obj, "https://www.anten.ir")
        val (hLogo, gLogo) = SportsRepository.extractTeamLogos(obj, "https://www.aparatsport.com")

        assertEquals("https://www.anten.ir/uploads/match_poster.webp", poster)
        assertEquals("https://match-cdn.varzesh3.ir/t1.png", hLogo)
        assertEquals("https://www.aparatsport.com/logos/t2.png", gLogo)
    }

    @Test
    fun `parseVarzesh3RssFeed extracts enclosure and media thumbnail images`() {
        val rss = """
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
              <channel>
                <item>
                  <title>پیروزی حساس در هفته پایانی لیگ برتر</title>
                  <link>http://www.varzesh3.ir/news/2105001/match-win</link>
                  <description><![CDATA[<p>خلاصه مسابقه و حواشی</p>]]></description>
                  <media:thumbnail url="http://news-cdn.varzesh3.ir/pictures/2025/thumb.jpg" />
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val items = SportsRepository.parseVarzesh3RssFeed(rss)
        assertEquals(1, items.size)
        assertEquals("https://news-cdn.varzesh3.ir/pictures/2025/thumb.jpg", items[0].imageUrl)
        assertEquals("https://www.varzesh3.ir/news/2105001/match-win", items[0].link)
    }

    @Test
    fun `persistent bottom bar shows dedicated Live Scores tab with live badge and navigates on click`() {
        var selectedTab = AppTab.BROADCAST
        composeTestRule.setContent {
            KhateBaziTheme(darkTheme = true) {
                KhateBaziBottomBar(
                    currentTab = selectedTab,
                    liveCount = 4,
                    onSelectTab = { selectedTab = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("persistent_bottom_nav_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_highlights").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_scores").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_scores_live_badge", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_scores").performClick()
        assertEquals(AppTab.SCORES, selectedTab)
        composeTestRule.onNodeWithTag("nav_tab_highlights").performClick()
        assertEquals(AppTab.HIGHLIGHTS, selectedTab)
    }

    @Test
    fun `live score ticker renders ongoing matches horizontally and handles match and scores clicks`() {
        val liveMatch = MatchSummary(
            id = "m_live_1",
            host = TeamInfo(name = "پرسپولیس"),
            guest = TeamInfo(name = "استقلال"),
            goals = MatchGoals(host = 2, guest = 1),
            isLive = true,
            liveTime = "۶۷'"
        )
        val finishedMatch = MatchSummary(
            id = "m_done_2",
            host = TeamInfo(name = "سپاهان"),
            guest = TeamInfo(name = "تراکتور"),
            goals = MatchGoals(host = 0, guest = 0),
            isLive = false,
            statusTitle = "پایان بازی"
        )
        var clickedMatchId: String? = null
        var openedScoresTab = false

        composeTestRule.setContent {
            KhateBaziTheme(darkTheme = true) {
                LiveScoreTicker(
                    leagues = listOf(
                        LeagueGroup(
                            title = "لیگ برتر ایران",
                            sport = 1,
                            matches = listOf(liveMatch, finishedMatch)
                        )
                    ),
                    isLoading = false,
                    lastUpdatedTime = "۱۸:۴۵:۰۰",
                    onMatchClick = { match, _, _ -> clickedMatchId = match.id },
                    onOpenScoresTab = { openedScoresTab = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("live_score_ticker").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_score_ticker_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ticker_match_m_live_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ticker_match_m_done_2").assertDoesNotExist()

        composeTestRule.onNodeWithTag("ticker_match_m_live_1").performClick()
        assertEquals("m_live_1", clickedMatchId)

        composeTestRule.onNodeWithTag("ticker_view_all_scores").performClick()
        assertTrue(openedScoresTab)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `live score ticker supports pull to refresh and manual rotating sync button`() {
        val liveMatch = MatchSummary(
            id = "m_sync_1",
            host = TeamInfo(name = "تیم میزبان"),
            guest = TeamInfo(name = "تیم میهمان"),
            goals = MatchGoals(host = 1, guest = 0),
            isLive = true,
            liveTime = "۳۲'"
        )
        var refreshCount = 0
        var isSyncing by mutableStateOf(false)

        composeTestRule.setContent {
            KhateBaziTheme(darkTheme = true) {
                val pullState = rememberPullToRefreshState()
                PullToRefreshBox(
                    isRefreshing = isSyncing,
                    onRefresh = {
                        refreshCount += 1
                        isSyncing = true
                    },
                    state = pullState,
                    indicator = {
                        LiveScoresPullRefreshIndicator(
                            state = pullState,
                            isRefreshing = isSyncing,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("test_ticker_pull_container")
                ) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            LiveScoreTicker(
                                leagues = listOf(
                                    LeagueGroup(
                                        title = "لیگ نمونه",
                                        sport = 1,
                                        matches = listOf(liveMatch)
                                    )
                                ),
                                isLoading = isSyncing,
                                lastUpdatedTime = "۱۹:۰۰:۰۰",
                                onMatchClick = { _, _, _ -> },
                                onOpenScoresTab = {},
                                onRefreshScores = {
                                    refreshCount += 1
                                    isSyncing = true
                                }
                            )
                        }
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("live_score_ticker_sync_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_score_ticker_sync_icon", useUnmergedTree = true).assertIsDisplayed()

        // Pull down gesture triggers manual refresh and displays rotating pull indicator
        composeTestRule.onNodeWithTag("test_ticker_pull_container").performTouchInput {
            swipeDown(startY = 120f, endY = 900f, durationMillis = 350)
        }
        composeTestRule.waitForIdle()
        assertEquals(1, refreshCount)
        composeTestRule.onNodeWithTag("live_scores_pull_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_scores_pull_refresh_icon", useUnmergedTree = true).assertIsDisplayed()

        // Reset refreshing and test direct sync button tap
        isSyncing = false
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("live_score_ticker_sync_button").performClick()
        assertEquals(2, refreshCount)
    }

    @Test
    fun `broadcast player keeps screen awake with FLAG_KEEP_SCREEN_ON and exposes pro controls`() {
        var activeUrl by mutableStateOf<String?>("https://example.com/live/stream.m3u8")

        composeTestRule.setContent {
            KhateBaziTheme(darkTheme = true) {
                BroadcastPlayerStage(
                    activeProgramId = if (activeUrl != null) "prog_1" else null,
                    programTitle = "پخش زنده لیگ قهرمانان",
                    sourceLabel = "آنتن",
                    playerStatus = "پخش مستقیم",
                    streamUrl = activeUrl,
                    qualities = emptyList(),
                    activeQualityIndex = 0,
                    isFullscreen = false,
                    onSelectQuality = {},
                    onToggleFullscreen = {},
                    onClosePlayer = { activeUrl = null },
                    onPlayerError = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        val windowFlagsWhilePlaying = composeTestRule.activity.window.attributes.flags
        assertTrue((windowFlagsWhilePlaying and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0)

        composeTestRule.onNodeWithTag("player_keep_screen_on_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("player_resize_mode_button").assertDoesNotExist()
        composeTestRule.onNodeWithText("بزرگ‌نمایی").assertDoesNotExist()

        // Closing the player releases FLAG_KEEP_SCREEN_ON cleanly
        composeTestRule.onNodeWithTag("player_close_button").performClick()
        composeTestRule.waitForIdle()
        val windowFlagsAfterClose = composeTestRule.activity.window.attributes.flags
        assertEquals(0, windowFlagsAfterClose and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    @Test
    fun `hoisted player controller preserves ExoPlayer across layout switches and fullscreen overlay`() {
        var isFullscreen by mutableStateOf(false)
        var simulateWideSwitch by mutableStateOf(false)
        val observedPlayers = mutableListOf<ExoPlayer>()

        composeTestRule.setContent {
            KhateBaziTheme(darkTheme = true) {
                val controller = rememberBroadcastPlayerController(
                    streamUrl = "https://example.com/live/derby.m3u8",
                    onPlayerError = {}
                )
                observedPlayers.add(controller.exoPlayer)
                KeepActivityScreenOnEffect(enabled = true)

                Box(modifier = Modifier.fillMaxSize()) {
                    if (simulateWideSwitch) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            BroadcastPlayerStage(
                                activeProgramId = "prog_derby",
                                programTitle = "دربی پایتخت",
                                sourceLabel = "آپارات اسپرت",
                                playerStatus = "در حال پخش",
                                streamUrl = "https://example.com/live/derby.m3u8",
                                qualities = emptyList(),
                                activeQualityIndex = 0,
                                isFullscreen = isFullscreen,
                                onSelectQuality = {},
                                onToggleFullscreen = { isFullscreen = it },
                                onClosePlayer = {},
                                onPlayerError = {},
                                controller = controller
                            )
                        }
                    } else {
                        BroadcastPlayerStage(
                            activeProgramId = "prog_derby",
                            programTitle = "دربی پایتخت",
                            sourceLabel = "آپارات اسپرت",
                            playerStatus = "در حال پخش",
                            streamUrl = "https://example.com/live/derby.m3u8",
                            qualities = emptyList(),
                            activeQualityIndex = 0,
                            isFullscreen = isFullscreen,
                            onSelectQuality = {},
                            onToggleFullscreen = { isFullscreen = it },
                            onClosePlayer = {},
                            onPlayerError = {},
                            controller = controller
                        )
                    }

                    if (isFullscreen) {
                        FullscreenBroadcastPlayerOverlay(
                            controller = controller,
                            programTitle = "دربی پایتخت",
                            onExitFullscreen = { isFullscreen = false }
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        val initialPlayer = observedPlayers.first()
        composeTestRule.onNodeWithTag("player_fullscreen_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertTrue(isFullscreen)
        composeTestRule.onNodeWithTag("fullscreen_player_container").assertIsDisplayed()
        composeTestRule.onNodeWithTag("exit_fullscreen_button").assertIsDisplayed()

        // Simulate horizontal/wide branch re-composition while fullscreen overlay is active
        simulateWideSwitch = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fullscreen_player_container").assertIsDisplayed()
        assertTrue(observedPlayers.all { it === initialPlayer })

        // Exiting fullscreen restores inline player and keeps FLAG_KEEP_SCREEN_ON intact
        composeTestRule.onNodeWithTag("exit_fullscreen_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(!isFullscreen)
        composeTestRule.onNodeWithTag("fullscreen_player_container").assertDoesNotExist()
        composeTestRule.onNodeWithTag("player_fullscreen_button").assertIsDisplayed()
        assertTrue(observedPlayers.all { it === initialPlayer })
        val flagsAfterExit = composeTestRule.activity.window.attributes.flags
        assertTrue((flagsAfterExit and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0)
    }

    @Test
    fun `mergeBroadcastPrograms keeps only games shared by both Anten and Aparat with Anten posters and Persian clock time`() {
        val repo = SportsRepository()
        val antenOnly = BroadcastProgram(
            id = "a1",
            title = "رئال مادرید - بارسلونا",
            time = "22:30",
            isLive = true,
            source = BroadcastSource.ANTEN,
            posterUrl = "https://www.anten.ir/posters/clasico.jpg"
        )
        val sharedAnten = BroadcastProgram(
            id = "a2",
            title = "فوتبال: پرسپولیس - استقلال (هفته بیستم)",
            time = "",
            isLive = true,
            source = BroadcastSource.ANTEN,
            posterUrl = "https://www.anten.ir/posters/derby_anten.jpg"
        )
        val sharedAntenFuzzy = BroadcastProgram(
            id = "a3",
            title = "بایرن مونیخ - بروسیا دورتموند",
            time = "2026-05-15T17:30:00Z", // 21:00 Tehran
            isLive = false,
            source = BroadcastSource.ANTEN,
            posterUrl = "https://www.anten.ir/posters/klassiker.jpg"
        )
        val sharedAparat = BroadcastProgram(
            id = "ap2",
            title = "استقلال - پرسپولیس",
            time = "19:30",
            isLive = true,
            source = BroadcastSource.APARAT,
            posterUrl = "https://www.aparatsport.com/posters/derby_aparat.jpg"
        )
        val sharedAparatFuzzy = BroadcastProgram(
            id = "ap3",
            title = "دورتموند مقابل بایرن مونیخ",
            time = "21:00",
            isLive = false,
            source = BroadcastSource.APARAT,
            posterUrl = "https://www.aparatsport.com/posters/klassiker_ap.jpg"
        )
        val aparatOnly = BroadcastProgram(
            id = "ap4",
            title = "آرسنال - چلسی",
            time = "20:00",
            isLive = false,
            source = BroadcastSource.APARAT,
            posterUrl = "https://www.aparatsport.com/posters/london.jpg"
        )

        val merged = repo.mergeBroadcastPrograms(
            antenItems = listOf(antenOnly, sharedAnten, sharedAntenFuzzy),
            aparatItems = listOf(sharedAparat, sharedAparatFuzzy, aparatOnly)
        )

        // Strict intersection: antenOnly and aparatOnly MUST NOT appear
        assertEquals(2, merged.size)
        assertTrue(merged.none { it.title.contains("رئال") })
        assertTrue(merged.none { it.title.contains("آرسنال") })

        val derby = merged.first { it.title.contains("پرسپولیس") }
        val klassiker = merged.first { it.title.contains("بایرن") }

        assertEquals("https://www.anten.ir/posters/derby_anten.jpg", derby.posterUrl)
        assertEquals("۱۹:۳۰", derby.time)
        assertEquals(2, derby.sources.size)

        assertEquals("https://www.anten.ir/posters/klassiker.jpg", klassiker.posterUrl)
        assertEquals("۲۱:۰۰", klassiker.time)
        assertEquals(2, klassiker.sources.size)
    }

    @Test
    fun `broadcast screen shows kickoff times Anten posters when idle and swaps poster for player on click`() {
        val antenProgram = BroadcastProgram(
            id = "ant_1",
            title = "سپاهان - تراکتور",
            time = "۱۸:۰۰",
            isLive = true,
            source = BroadcastSource.ANTEN,
            posterUrl = "https://www.anten.ir/posters/sep_tra.jpg"
        )
        val aparatProgram = BroadcastProgram(
            id = "apa_1",
            title = "سپاهان - تراکتور",
            time = "18:00",
            isLive = true,
            source = BroadcastSource.APARAT,
            posterUrl = ""
        )
        val sharedGame1 = MergedBroadcastGame(
            key = "sepahan_tractor",
            title = "سپاهان - تراکتور",
            time = "۱۸:۰۰",
            isLive = true,
            posterUrl = "https://www.anten.ir/posters/sep_tra.jpg",
            sources = mapOf(
                BroadcastSource.ANTEN to antenProgram,
                BroadcastSource.APARAT to aparatProgram
            )
        )
        val sharedGame2 = MergedBroadcastGame(
            key = "arsenal_liverpool",
            title = "آرسنال - لیورپول",
            time = "۲۱:۰۰",
            isLive = false,
            posterUrl = "https://www.anten.ir/posters/ars_liv.jpg",
            sources = mapOf(
                BroadcastSource.ANTEN to antenProgram.copy(id = "ant_2", title = "آرسنال - لیورپول", time = "۲۱:۰۰", isLive = false),
                BroadcastSource.APARAT to aparatProgram.copy(id = "apa_2", title = "آرسنال - لیورپول", time = "21:00", isLive = false)
            )
        )

        var uiState by mutableStateOf(
            BroadcastUiState(
                mergedGames = listOf(sharedGame1, sharedGame2)
            )
        )

        composeTestRule.setContent {
            KhateBaziTheme(darkTheme = true) {
                BroadcastScreen(
                    broadcastState = uiState,
                    onFilterChange = {},
                    onMergedGameClick = { clicked ->
                        val firstSrc = clicked.sources.entries.first()
                        uiState = uiState.copy(
                            activeProgramId = firstSrc.value.id,
                            activeProgramTitle = clicked.title,
                            activeSourceLabel = "پخش از ${firstSrc.key.titleFa}",
                            streamUrl = "https://example.com/live/test.m3u8"
                        )
                    },
                    onSelectQuality = {},
                    onToggleFullscreen = {},
                    onClosePlayer = {
                        uiState = uiState.copy(
                            activeProgramId = null,
                            streamUrl = null
                        )
                    },
                    onPlayerError = {},
                    onSearchChange = {},
                    onRefreshPrograms = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        // No live score ticker, no news, no poster title heading
        composeTestRule.onNodeWithTag("live_score_ticker").assertDoesNotExist()
        composeTestRule.onNodeWithText("نتایج لحظه‌ای").assertDoesNotExist()
        composeTestRule.onNodeWithText("اخبار ورزشی").assertDoesNotExist()
        composeTestRule.onNodeWithText("پوستر بازی‌های روز").assertDoesNotExist()

        // Idle state: Anten poster slider is shown, player is not shown
        composeTestRule.onNodeWithTag("todays_poster_pager").assertIsDisplayed()
        composeTestRule.onNodeWithTag("poster_slide_sepahan_tractor").assertIsDisplayed()
        composeTestRule.onNodeWithTag("broadcast_player_stage").assertDoesNotExist()

        // Shared games and their Persian kickoff time badges are displayed
        composeTestRule.onNodeWithTag("merged_game_sepahan_tractor").assertIsDisplayed()
        composeTestRule.onNodeWithTag("game_time_sepahan_tractor", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("broadcast_lazy_column")
            .performScrollToNode(hasTestTag("merged_game_arsenal_liverpool"))
        composeTestRule.onNodeWithTag("merged_game_arsenal_liverpool").assertIsDisplayed()
        composeTestRule.onNodeWithTag("game_time_arsenal_liverpool", useUnmergedTree = true).assertIsDisplayed()

        // Clicking a game replaces the poster slider with the player stage in place and scrolls to top
        composeTestRule.onNodeWithTag("merged_game_arsenal_liverpool").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("broadcast_player_stage").assertIsDisplayed()
        composeTestRule.onNodeWithTag("todays_poster_pager").assertDoesNotExist()

        // Closing the player restores the Anten poster slider
        composeTestRule.onNodeWithTag("player_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("broadcast_player_stage").assertDoesNotExist()
        composeTestRule.onNodeWithTag("todays_poster_pager").assertIsDisplayed()
    }

    @Test
    fun `parseAntenProgramsFeed keeps today and tomorrow from multi-day calendar and excludes other days`() {
        assertEquals(Triple(1404, 1, 1), SportsRepository.gregorianToJalali(2025, 3, 21))
        assertEquals(Triple(1405, 2, 25), SportsRepository.gregorianToJalali(2026, 5, 15))

        val antenCalendarJson = """
            {
              "calendar": [
                {
                  "date": "2026-05-14",
                  "title": "دیروز",
                  "items": [
                    {
                      "program": {
                        "programId": "old_1",
                        "titleProgram": "بازی دیروز",
                        "time": "17:00",
                        "poster": "/uploads/old.jpg"
                      }
                    }
                  ]
                },
                {
                  "date": "2026-05-15",
                  "title": "امروز ۲۵ اردیبهشت",
                  "items": [
                    {
                      "program": {
                        "programId": "today_1",
                        "titleProgram": "پرسپولیس - سپاهان",
                        "time": "19:30",
                        "live": true,
                        "poster": "/uploads/today_poster.jpg"
                      }
                    }
                  ]
                },
                {
                  "date": "2026-05-16",
                  "title": "فردا ۲۶ اردیبهشت",
                  "items": [
                    {
                      "program": {
                        "programId": "tmrw_1",
                        "titleProgram": "بازی فردا",
                        "time": "21:00",
                        "poster": "/uploads/tmrw.jpg"
                      }
                    }
                  ]
                },
                {
                  "date": "2026-05-17",
                  "title": "پس فردا ۲۷ اردیبهشت",
                  "items": [
                    {
                      "program": {
                        "programId": "day3_1",
                        "titleProgram": "بازی پس فردا",
                        "time": "22:00",
                        "poster": "/uploads/day3.jpg"
                      }
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val programs = SportsRepository.parseAntenProgramsFeed(
            raw = antenCalendarJson,
            todayIsoDate = "2026-05-15",
            todayJalaliDate = "1405/02/25"
        )
        assertEquals(2, programs.size)
        val todayProg = programs.first { it.id == "today_1" }
        val tmrwProg = programs.first { it.id == "tmrw_1" }
        assertEquals("پرسپولیس - سپاهان", todayProg.title)
        assertEquals("https://www.anten.ir/uploads/today_poster.jpg", todayProg.posterUrl)
        assertTrue(!todayProg.isTomorrow)
        assertEquals("بازی فردا", tmrwProg.title)
        assertEquals("https://www.anten.ir/uploads/tmrw.jpg", tmrwProg.posterUrl)
        assertTrue(tmrwProg.isTomorrow)
        assertTrue(programs.none { it.id == "old_1" || it.id == "day3_1" })
    }

    @Test
    fun `parseAparatHomeData keeps today and tomorrow matches and excludes day-after-tomorrow`() {
        val sampleV2Json = """
            {
              "data": {
                "type": "HomeData",
                "id": null,
                "attributes": [
                  {
                    "type": "slider",
                    "data": [
                      {
                        "id": "101",
                        "title": "رئال مادرید - بارسلونا",
                        "sub_title": "لالیگا اسپانیا",
                        "date_label": "امروز ۲۲:۳۰",
                        "link": "/m/elclasico99",
                        "web_pic": "https://static.cdn.asset.aparatsport.ir/agf/slider_web_101.jpg?width=1200&secret=abc",
                        "mobile_pic": "https://static.cdn.asset.aparatsport.ir/agf/slider_mob_101.jpg"
                      }
                    ]
                  },
                  {
                    "type": "match",
                    "data": [
                      {
                        "match_detail": [
                          {
                            "uuid": "arsliv88",
                            "title": "آرسنال - لیورپول",
                            "is_live": true,
                            "start_time_date": "22:30",
                            "thumb_website": "static.cdn.asset.aparatsport.ir/avt/ars_liv_web.jpg?secret=xyz",
                            "thumb_mobile": "https://static.cdn.asset.aparatsport.ir/avt/ars_liv_mob.jpg",
                            "other_info": {
                              "home_team_logo": "https://static.cdn.asset.aparatsport.ir/agf/arsenal.png",
                              "away_team_logo": "https://static.cdn.asset.aparatsport.ir/agf/liverpool.png"
                            }
                          },
                          {
                            "uuid": "tmrw99",
                            "title": "بایرن مونیخ - دورتموند",
                            "is_live": false,
                            "start_time_date": "2026-05-16 20:00",
                            "date_label": "فردا ۲۰:۰۰"
                          },
                          {
                            "uuid": "day3_99",
                            "title": "میلان - ناپولی",
                            "is_live": false,
                            "start_time_date": "2026-05-17 20:00",
                            "date_label": "پس فردا ۲۰:۰۰"
                          }
                        ]
                      }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val result = SportsRepository.parseAparatHomeData(
            raw = sampleV2Json,
            todayIsoDate = "2026-05-15",
            todayJalaliDate = "1405/02/25"
        )
        assertEquals(3, result.programs.size)
        assertTrue(result.programs.any { it.id == "tmrw99" && it.isTomorrow })
        assertTrue(result.programs.none { it.id == "day3_99" })
        assertEquals(
            "https://static.cdn.asset.aparatsport.ir/agf/slider_web_101.jpg?width=1200&secret=abc",
            result.posterIndex.findPosterFor("elclasico99", "رئال مادرید - بارسلونا")
        )
        val arsMatch = result.programs.first { it.id == "arsliv88" }
        assertEquals(
            "https://static.cdn.asset.aparatsport.ir/avt/ars_liv_web.jpg?secret=xyz",
            arsMatch.posterUrl
        )
        assertEquals("https://static.cdn.asset.aparatsport.ir/agf/arsenal.png", arsMatch.hostLogoUrl)
        assertEquals("https://static.cdn.asset.aparatsport.ir/agf/liverpool.png", arsMatch.guestLogoUrl)
        assertTrue(
            !SportsRepository.isLikelyPosterImageUrl(
                "https://static.cdn.asset.aparatsport.ir/agf/tagIcon-1771678147-b.png"
            )
        )
    }

    @Test
    fun `mergeBroadcastPrograms matches Persian variants aliases edit distance and kickoff tie-breaker`() {
        val repo = SportsRepository()
        val antenItems = listOf(
            BroadcastProgram(
                id = "a1",
                title = "بازی پرسپولیس و استقلال",
                time = "۱۹:۳۰",
                isLive = false,
                source = BroadcastSource.ANTEN,
                posterUrl = "https://www.anten.ir/p/1.jpg"
            ),
            BroadcastProgram(
                id = "a2",
                title = "لیگ برتر انگلیس | لیورپول - فولهام",
                time = "۲۰:۰۰",
                isLive = false,
                source = BroadcastSource.ANTEN,
                posterUrl = "https://www.anten.ir/p/2.jpg"
            ),
            BroadcastProgram(
                id = "a3",
                title = "پی اس جی - لایپزیگ",
                time = "۲۲:۳۰",
                isLive = false,
                source = BroadcastSource.ANTEN,
                posterUrl = "https://www.anten.ir/p/3.jpg"
            ),
            BroadcastProgram(
                id = "a4",
                title = "هفته ۲۸ لیگ برتر: آرسنال ـ چلسی",
                time = "۲۱:۱۵",
                isLive = true,
                source = BroadcastSource.ANTEN,
                posterUrl = "https://www.anten.ir/p/4.jpg"
            ),
            BroadcastProgram(
                id = "a5",
                title = "منچستر سیتی - تیم حریف الف",
                time = "۲۳:۰۰",
                isLive = false,
                source = BroadcastSource.ANTEN,
                posterUrl = "https://www.anten.ir/p/5.jpg"
            ),
            BroadcastProgram(
                id = "a_only",
                title = "یوونتوس - فیورنتینا",
                time = "۱۷:۰۰",
                isLive = false,
                source = BroadcastSource.ANTEN,
                posterUrl = "https://www.anten.ir/p/only.jpg"
            )
        )
        val aparatItems = listOf(
            BroadcastProgram(
                id = "p1",
                title = "پرسپولیس - استقلال",
                time = "19:30",
                isLive = false,
                source = BroadcastSource.APARAT
            ),
            BroadcastProgram(
                id = "p2",
                title = "لیورپول - فولام",
                time = "20:00",
                isLive = false,
                source = BroadcastSource.APARAT
            ),
            BroadcastProgram(
                id = "p3",
                title = "پاری سن ژرمن - لایپزیش",
                time = "22:30",
                isLive = false,
                source = BroadcastSource.APARAT
            ),
            BroadcastProgram(
                id = "p4",
                title = "چلسی مقابل آرسنال",
                time = "21:15",
                isLive = true,
                source = BroadcastSource.APARAT
            ),
            BroadcastProgram(
                id = "p5",
                title = "من سیتی - حریف متفاوت ب",
                time = "23:00",
                isLive = false,
                source = BroadcastSource.APARAT
            ),
            BroadcastProgram(
                id = "p_only",
                title = "ناپولی - رم",
                time = "18:00",
                isLive = false,
                source = BroadcastSource.APARAT
            )
        )

        val merged = repo.mergeBroadcastPrograms(antenItems, aparatItems)
        assertEquals(5, merged.size)
        assertTrue(merged.none { it.title.contains("یوونتوس") })
        assertTrue(merged.none { it.title.contains("ناپولی") })
        assertTrue(merged.all { it.posterUrl.startsWith("https://www.anten.ir/") })
        assertTrue(merged.all { it.time.isNotBlank() })
    }

    @Test
    fun `parseAntenProgramsFeed merges livePrograms with calendar supports late-night and ignores Dey inside Didar`() {
        val combinedJson = """
            {
              "data": {
                "livePrograms": [
                  {
                    "programId": "live_1",
                    "titleProgram": "پرسپولیس - سپاهان",
                    "time": "18:00",
                    "live": true,
                    "poster": "/p/live1.jpg"
                  }
                ],
                "calendar": [
                  {
                    "date": "2026-05-15",
                    "title": "امروز",
                    "items": [
                      {
                        "program": {
                          "programId": "live_1",
                          "titleProgram": "پرسپولیس - سپاهان",
                          "time": "18:00",
                          "live": true,
                          "poster": "/p/live1.jpg"
                        }
                      },
                      {
                        "program": {
                          "programId": "sched_2",
                          "titleProgram": "آرسنال - لیورپول",
                          "time": "21:00",
                          "live": false,
                          "poster": "/p/s2.jpg"
                        }
                      },
                      {
                        "program": {
                          "programId": "sched_3",
                          "titleProgram": "رئال مادرید - بارسلونا",
                          "time": "22:30",
                          "live": false,
                          "poster": "/p/s3.jpg"
                        }
                      }
                    ]
                  },
                  {
                    "date": "2026-05-16",
                    "title": "فردا",
                    "items": [
                      {
                        "program": {
                          "programId": "tmrw_9",
                          "titleProgram": "میلان - اینتر",
                          "time": "20:00",
                          "live": false
                        }
                      }
                    ]
                  },
                  {
                    "date": "2026-05-17",
                    "title": "پس فردا",
                    "items": [
                      {
                        "program": {
                          "programId": "day3_10",
                          "titleProgram": "رم - لاتزیو",
                          "time": "21:30",
                          "live": false
                        }
                      }
                    ]
                  }
                ],
                "programs": [
                  {
                    "programId": "late_4",
                    "titleProgram": "منچستر سیتی - چلسی",
                    "startDate": "2026-05-16 00:30",
                    "live": false,
                    "poster": "/p/late4.jpg"
                  },
                  {
                    "programId": "didar_5",
                    "titleProgram": "بایرن مونیخ - دورتموند",
                    "sub_title": "18 دیدار حساس اروپا",
                    "time": "20:30",
                    "live": false,
                    "poster": "/p/didar5.jpg"
                  }
                ]
              }
            }
        """.trimIndent()

        val programs = SportsRepository.parseAntenProgramsFeed(
            raw = combinedJson,
            todayIsoDate = "2026-05-15",
            todayJalaliDate = "1405/02/25"
        )
        assertEquals(6, programs.size)
        assertTrue(programs.any { it.id == "live_1" && !it.isTomorrow })
        assertTrue(programs.any { it.id == "sched_2" && !it.isTomorrow })
        assertTrue(programs.any { it.id == "sched_3" && !it.isTomorrow })
        assertTrue(programs.any { it.id == "late_4" && it.time == "۰۰:۳۰" && !it.isTomorrow })
        assertTrue(programs.any { it.id == "didar_5" && !it.isTomorrow })
        assertTrue(programs.any { it.id == "tmrw_9" && it.isTomorrow })
        assertTrue(programs.none { it.id == "day3_10" })

        val parsedServerMs = SportsRepository.parseHttpDateHeaderMs("Fri, 15 May 2026 14:30:00 GMT")
        assertTrue(parsedServerMs != null)
        assertEquals("2026-05-15", SportsRepository.currentTehranIsoDate(parsedServerMs!!))
        assertEquals("1405/02/25", SportsRepository.currentTehranJalaliDate(parsedServerMs))
    }

    @Test
    fun `mergeBroadcastPrograms handles hyphenated league prefixes RTL marks distinctive club names and 20min kickoff offset without false Manchester collisions`() {
        val repo = SportsRepository()
        val antenItems = listOf(
            BroadcastProgram(
                id = "a1",
                title = "لیگ برتر انگلیس - آرسنال - لیورپول",
                time = "۲۰:۰۰",
                isLive = false,
                source = BroadcastSource.ANTEN,
                posterUrl = "https://www.anten.ir/p/a1.jpg"
            ),
            BroadcastProgram(
                id = "a2",
                title = "لیگ برتر فوتبال ایران - استقلال و پرسپولیس",
                time = "۱۸:۳۰",
                isLive = false,
                source = BroadcastSource.ANTEN,
                posterUrl = "https://www.anten.ir/p/a2.jpg"
            ),
            BroadcastProgram(
                id = "a3",
                title = "الهلال عربستان - اسپورتینگ لیسبون",
                time = "۲۱:۰۰",
                isLive = false,
                source = BroadcastSource.ANTEN,
                posterUrl = "https://www.anten.ir/p/a3.jpg"
            ),
            BroadcastProgram(
                id = "a4",
                title = "رئال مادرید\u200F - \u200Fبارسلونا",
                time = "۲۲:۳۰",
                isLive = false,
                source = BroadcastSource.ANTEN,
                posterUrl = "https://www.anten.ir/p/a4.jpg"
            ),
            BroadcastProgram(
                id = "a5",
                title = "تاتنهام - تیم ناشناخته اول",
                time = "۲۲:۱۵", // 15-min pre-show offset before 22:30 kickoff
                isLive = false,
                source = BroadcastSource.ANTEN,
                posterUrl = "https://www.anten.ir/p/a5.jpg"
            ),
            BroadcastProgram(
                id = "a_city",
                title = "منچستر سیتی - فولام",
                time = "۱۷:۰۰",
                isLive = false,
                source = BroadcastSource.ANTEN,
                posterUrl = "https://www.anten.ir/p/city.jpg"
            )
        )
        val aparatItems = listOf(
            BroadcastProgram(id = "p1", title = "آرسنال - لیورپول", time = "20:00", isLive = false, source = BroadcastSource.APARAT),
            BroadcastProgram(id = "p2", title = "استقلال - پرسپولیس", time = "18:30", isLive = false, source = BroadcastSource.APARAT),
            BroadcastProgram(id = "p3", title = "الهلال ریاض - اسپورتینگ پرتغال", time = "21:00", isLive = false, source = BroadcastSource.APARAT),
            BroadcastProgram(id = "p4", title = "رئال مادرید - بارسلونا", time = "22:30", isLive = false, source = BroadcastSource.APARAT),
            BroadcastProgram(id = "p5", title = "تاتنهام - تیم حریف دوم", time = "22:30", isLive = false, source = BroadcastSource.APARAT),
            BroadcastProgram(id = "p_utd", title = "منچستر یونایتد - برنتفورد", time = "17:00", isLive = false, source = BroadcastSource.APARAT)
        )

        val merged = repo.mergeBroadcastPrograms(antenItems, aparatItems)
        assertEquals(5, merged.size)
        assertTrue(merged.any { it.title.contains("آرسنال") })
        assertTrue(merged.any { it.title.contains("استقلال") })
        assertTrue(merged.any { it.title.contains("الهلال") })
        assertTrue(merged.any { it.title.contains("بارسلونا") })
        assertTrue(merged.any { it.title.contains("تاتنهام") })
        // Generic "منچستر" word must NOT cause Manchester City to falsely match Manchester United
        assertTrue(merged.none { it.title.contains("منچستر سیتی") })
    }

    @Test
    fun `parseAntenProgramsFeed recovers today and tomorrow under device clock skew and weekday-only tomorrow labels`() {
        val skewedCalendarJson = """
            {
              "calendar": [
                {
                  "date": "2026-05-15",
                  "title": "جمعه",
                  "items": [
                    { "program": { "programId": "c1", "titleProgram": "بازی روز اول", "time": "19:00" } }
                  ]
                },
                {
                  "date": "2026-05-16",
                  "title": "شنبه",
                  "items": [
                    { "program": { "programId": "c2", "titleProgram": "بازی روز دوم", "time": "20:00" } }
                  ]
                },
                {
                  "date": "2026-05-17",
                  "title": "یکشنبه",
                  "items": [
                    { "program": { "programId": "c3", "titleProgram": "بازی روز سوم", "time": "21:00" } }
                  ]
                }
              ]
            }
        """.trimIndent()

        // Device clock skewed by months -> fallback keeps first 2 days (today + tomorrow) and excludes day 3
        val skewedRes = SportsRepository.parseAntenProgramsFeed(
            raw = skewedCalendarJson,
            todayIsoDate = "2026-11-19",
            todayJalaliDate = "1405/08/28"
        )
        assertEquals(2, skewedRes.size)
        assertTrue(skewedRes.any { it.id == "c1" && !it.isTomorrow })
        assertTrue(skewedRes.any { it.id == "c2" && it.isTomorrow })
        assertTrue(skewedRes.none { it.id == "c3" })

        // Weekday-only tomorrow bucket right after "امروز" is also included
        val weekdayTomorrowJson = """
            {
              "calendar": [
                {
                  "title": "امروز",
                  "items": [
                    { "program": { "programId": "w1", "titleProgram": "پرسپولیس - تراکتور", "time": "18:00" } }
                  ]
                },
                {
                  "title": "شنبه",
                  "items": [
                    { "program": { "programId": "w2", "titleProgram": "سپاهان - استقلال", "time": "19:30" } }
                  ]
                }
              ]
            }
        """.trimIndent()

        val weekdayRes = SportsRepository.parseAntenProgramsFeed(
            raw = weekdayTomorrowJson,
            todayIsoDate = "2026-05-15",
            todayJalaliDate = "1405/02/25"
        )
        assertEquals(2, weekdayRes.size)
        assertTrue(weekdayRes.any { it.id == "w1" && !it.isTomorrow })
        assertTrue(weekdayRes.any { it.id == "w2" && it.isTomorrow })
    }

    @Test
    fun `parseAparatProgramsFeed extracts all multi-bucket match arrays and parseAparatHomeData handles clock skew`() {
        val multiBucketAparatJson = """
            {
              "data": {
                "live": [
                  { "uuid": "ap_live_1", "title": "پرسپولیس - سپاهان", "is_live": true, "start_time": "18:00" }
                ],
                "upcoming": [
                  { "uuid": "ap_up_2", "title": "آرسنال - لیورپول", "is_live": false, "start_time": "20:00" }
                ],
                "not_started": [
                  { "uuid": "ap_ns_3", "title": "رئال مادرید - بارسلونا", "is_live": false, "start_time": "22:30" }
                ]
              }
            }
        """.trimIndent()

        val parsedAll = SportsRepository.parseAparatProgramsFeed(
            raw = multiBucketAparatJson,
            todayIsoDate = "2026-05-15",
            todayJalaliDate = "1405/02/25",
            trustTodayEndpoint = true
        )
        assertEquals(3, parsedAll.size)
        assertTrue(parsedAll.any { it.id == "ap_live_1" && it.isLive })
        assertTrue(parsedAll.any { it.id == "ap_up_2" && !it.isLive })
        assertTrue(parsedAll.any { it.id == "ap_ns_3" && !it.isLive })

        val homeSkewJson = """
            {
              "data": {
                "attributes": [
                  {
                    "type": "match",
                    "data": [
                      {
                        "match_detail": [
                          { "uuid": "h1", "title": "تیم الف - تیم ب", "is_live": false, "start_time_date": "2026-05-15 19:00" },
                          { "uuid": "h2", "title": "تیم ج - تیم د", "is_live": false, "start_time_date": "2026-05-16 20:30" },
                          { "uuid": "h3", "title": "تیم ه - تیم و", "is_live": false, "start_time_date": "2026-05-17 21:00" }
                        ]
                      }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val homeRes = SportsRepository.parseAparatHomeData(
            raw = homeSkewJson,
            todayIsoDate = "2026-11-19",
            todayJalaliDate = "1405/08/28"
        )
        assertEquals(2, homeRes.programs.size)
        assertTrue(homeRes.programs.any { it.id == "h1" && !it.isTomorrow })
        assertTrue(homeRes.programs.any { it.id == "h2" && it.isTomorrow })
        assertTrue(homeRes.programs.none { it.id == "h3" })
    }

    @Test
    fun `mergeAntenFeedPages extracts startAt layoutData upperTitle across pages and stops at day after tomorrow`() {
        val page1 = """
            {
              "nextPageUrl": "https://mapi.antenapi.com/v4.3/programs&offset=50&count=50",
              "calendar": [
                {
                  "date": "2026/11/20",
                  "persianDate": "جمعه ۱۴۰۵/۰۸/۲۹",
                  "items": [
                    {
                      "program": {
                        "id": 187601,
                        "isLive": false,
                        "cover": "https://static.r1-edge-v2.s3mer.net/images/clippers.jpg",
                        "title": "بسکتبال لس آنجلس کلیپرز - سن آنتونیو اسپرز",
                        "upperTitle": "بسکتبال NBA",
                        "startAt": "2026-11-20T04:40:00",
                        "layoutData": {
                          "hostName": "لس آنجلس کلیپرز",
                          "hostLogo": "https://static.r1-edge-v2.s3mer.net/images/h1.png",
                          "guestName": "سن آنتونیو اسپرز",
                          "guestLogo": "https://static.r1-edge-v2.s3mer.net/images/g1.png"
                        }
                      }
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val page2 = """
            {
              "nextPageUrl": "https://mapi.antenapi.com/v4.3/programs?offset=100&count=50",
              "calendar": [
                {
                  "date": "2026/11/21",
                  "persianDate": "شنبه ۱۴۰۵/۰۸/۳۰",
                  "items": [
                    {
                      "program": {
                        "id": 187770,
                        "isLive": false,
                        "cover": "https://static.r1-edge-v2.s3mer.net/images/arsenal.jpg",
                        "title": "فوتبال آرسنال - لیورپول",
                        "upperTitle": "لیگ برتر انگلیس",
                        "startAt": "2026-11-21T20:00:00",
                        "layoutData": {
                          "hostName": "آرسنال",
                          "guestName": "لیورپول"
                        }
                      }
                    }
                  ]
                },
                {
                  "date": "2026/11/22",
                  "persianDate": "یکشنبه ۱۴۰۵/۰۹/۰۱",
                  "items": [
                    {
                      "program": {
                        "id": 187999,
                        "isLive": false,
                        "title": "بازی پس فردا",
                        "startAt": "2026-11-22T21:00:00"
                      }
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val page3FutureOnly = """
            {
              "nextPageUrl": "",
              "calendar": [
                {
                  "date": "2026/11/22",
                  "items": [
                    { "program": { "id": 188001, "title": "بازی آینده ۱", "startAt": "2026-11-22T22:00:00" } }
                  ]
                },
                {
                  "date": "2026/11/23",
                  "items": [
                    { "program": { "id": 188002, "title": "بازی آینده ۲", "startAt": "2026-11-23T22:00:00" } }
                  ]
                }
              ]
            }
        """.trimIndent()

        assertEquals(
            "https://mapi.antenapi.com/v4.3/programs?offset=50&count=50",
            SportsRepository.normalizeAntenNextPageUrl(SportsRepository.extractAntenNextPageUrl(page1), 50, 50)
        )
        assertTrue(SportsRepository.shouldFetchNextAntenPage(page1, "2026-11-20", "2026-11-21"))
        assertTrue(!SportsRepository.shouldFetchNextAntenPage(page2, "2026-11-20", "2026-11-21"))

        val merged = SportsRepository.mergeAntenFeedPages(
            rawPages = listOf(page1, page2, page3FutureOnly),
            todayIsoDate = "2026-11-20",
            todayJalaliDate = "1405/08/29"
        )
        assertEquals(2, merged.size)

        val todayProg = merged.first { it.id == "187601" }
        assertEquals("لس آنجلس کلیپرز - سن آنتونیو اسپرز", todayProg.title)
        assertEquals("۰۴:۴۰", todayProg.time)
        assertEquals("بسکتبال NBA", todayProg.leagueTitle)
        assertEquals("https://static.r1-edge-v2.s3mer.net/images/clippers.jpg", todayProg.posterUrl)
        assertEquals("https://static.r1-edge-v2.s3mer.net/images/h1.png", todayProg.hostLogoUrl)
        assertEquals("https://static.r1-edge-v2.s3mer.net/images/g1.png", todayProg.guestLogoUrl)
        assertTrue(!todayProg.isTomorrow)

        val tmrwProg = merged.first { it.id == "187770" }
        assertEquals("آرسنال - لیورپول", tmrwProg.title)
        assertEquals("۲۰:۰۰", tmrwProg.time)
        assertEquals("لیگ برتر انگلیس", tmrwProg.leagueTitle)
        assertTrue(tmrwProg.isTomorrow)

        // Day+2 and Day+3 pages must NEVER leak into the 2-day window
        assertTrue(merged.none { it.id == "187999" || it.id == "188001" || it.id == "188002" })
    }

    @Test
    fun `parseVarzesh3MainSlider extracts Next RSC sliderNews items and strips source branding`() {
        val sampleHomepageHtml = """
            <html><body>
            <script>self.__next_f.push([1,"c:[\"$\",\"${'$'}L27\",null,{\"sliderNewsWidget\":{\"sliderNews\":[{\"id\":28358,\"title\":\"ترکیب احتمالی پرسپولیس برای بازی پیکان\",\"subtitle\":\"همه در انتظار بازگشت\",\"shortDescription\":\"به گزارش ورزش سه، پرسپولیس در دیداری حساس به مصاف پیکان خواهد رفت.\",\"link\":\"https://www.varzesh3.ir/news/2445568/ترکیب-احتمالی-پرسپولیس\",\"picturePath\":\"https://news-cdn.varzesh3.ir/pictures/2026/11/20/B/0yas4kl47.webp\",\"isLive\":false},{\"id\":28362,\"title\":\"واکنش تند وحید شمسایی به جوایز سال آسیا\",\"subtitle\":\"حق بچه‌ها را پایمال کردند\",\"shortDescription\":\"\",\"link\":\"https://www.varzesh3.ir/news/2445582/واکنش-تند\",\"picturePath\":\"https://news-cdn.varzesh3.ir/pictures/2026/11/20/C/5qto41u53.webp\",\"isLive\":false}]}}]\n"])</script>
            </body></html>
        """.trimIndent()

        val items = SportsRepository.parseVarzesh3MainSlider(sampleHomepageHtml)
        assertEquals(2, items.size)

        val first = items[0]
        assertEquals("2445568", first.id)
        assertEquals("ترکیب احتمالی پرسپولیس برای بازی پیکان", first.title)
        assertEquals("پرسپولیس در دیداری حساس به مصاف پیکان خواهد رفت.", first.summary)
        assertEquals("https://news-cdn.varzesh3.ir/pictures/2026/11/20/B/0yas4kl47.webp", first.imageUrl)
        assertEquals("", first.sourceName)
        assertEquals("", first.publishedAtFa)
        assertTrue(!first.summary.contains("ورزش سه"))

        val second = items[1]
        assertEquals("2445582", second.id)
        assertEquals("حق بچه‌ها را پایمال کردند", second.summary)
        assertEquals("https://news-cdn.varzesh3.ir/pictures/2026/11/20/C/5qto41u53.webp", second.imageUrl)
    }

    @Test
    fun `news screen hides search controls strips tazeh and source branding and uses main slider articles`() {
        val sliderItems = listOf(
            NewsArticle(
                id = "slider_1",
                title = "تیتر اصلی اسلایدر شماره ۱",
                summary = "توضیح کوتاه اسلایدر اول",
                link = "https://www.varzesh3.ir/news/9001/slider-1",
                imageUrl = "https://news-cdn.varzesh3.ir/slider_1.webp",
                publishedAtFa = "",
                sourceName = "ورزش سه",
                category = NewsCategory.IRAN_FOOTBALL
            ),
            NewsArticle(
                id = "slider_2",
                title = "تیتر اصلی اسلایدر شماره ۲",
                summary = "توضیح کوتاه اسلایدر دوم",
                link = "https://www.varzesh3.ir/news/9002/slider-2",
                imageUrl = "https://news-cdn.varzesh3.ir/slider_2.webp",
                publishedAtFa = "",
                sourceName = "ورزش سه",
                category = NewsCategory.WORLD_FOOTBALL
            )
        )
        val sampleArticles = (1..12).map { idx ->
            NewsArticle(
                id = "art_$idx",
                title = "تیتر مهم ورزشی شماره $idx در لیگ برتر",
                summary = "خلاصه گزارش اختصاصی شماره $idx درباره رقابت‌های روز",
                link = "https://www.varzesh3.ir/news/$idx",
                imageUrl = "https://news-cdn.varzesh3.ir/pic_$idx.jpg",
                publishedAtFa = when (idx % 3) {
                    0 -> "تازه"
                    1 -> "۱۰ دقیقه پیش"
                    else -> ""
                },
                sourceName = "ورزش سه",
                category = if (idx % 2 == 0) NewsCategory.IRAN_FOOTBALL else NewsCategory.WORLD_FOOTBALL
            )
        }
        var clickedArticleId: String? = null

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            KhateBaziTheme(darkTheme = true) {
                NewsScreen(
                    newsState = NewsUiState(
                        sliderArticles = sliderItems,
                        articles = sampleArticles
                    ),
                    onRefreshClick = {},
                    onArticleClick = { clickedArticleId = it.id }
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(600L)

        // Search button, category filter chips, category badges, and visual spotlight must not exist
        composeTestRule.onNodeWithTag("news_toggle_search").assertDoesNotExist()
        composeTestRule.onNodeWithTag("news_search_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("news_category_all").assertDoesNotExist()
        composeTestRule.onNodeWithTag("news_category_iran_football").assertDoesNotExist()
        composeTestRule.onNodeWithTag("news_category_world_football").assertDoesNotExist()
        composeTestRule.onNodeWithTag("news_category_other").assertDoesNotExist()
        composeTestRule.onNodeWithTag("news_spotlight_slider").assertDoesNotExist()

        // Forbidden text labels ("تازه", "ورزش سه", category tags, and "برگزیده‌های تصویری") must never appear
        composeTestRule.onNodeWithText("تازه", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("ورزش سه", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("فوتبال ایران", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("فوتبال جهان", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("سایر ورزش", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("برگزیده‌های تصویری", substring = true).assertDoesNotExist()

        // Classic hero slider renders the dedicated main slider items and handles clicks
        composeTestRule.onNodeWithTag("news_hero_slider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("news_hero_pager").assertIsDisplayed()
        composeTestRule.onNodeWithTag("news_hero_card_slider_1").assertIsDisplayed().performClick()
        composeTestRule.mainClock.advanceTimeBy(200L)
        assertEquals("slider_1", clickedArticleId)

        // Feed header and lead card appear right after hero slider with no spotlight or category tags
        composeTestRule.onNodeWithTag("news_lazy_column")
            .performScrollToIndex(2)
        composeTestRule.mainClock.advanceTimeBy(400L)
        composeTestRule.onNodeWithTag("news_spotlight_slider").assertDoesNotExist()
        composeTestRule.onNodeWithTag("news_card_art_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("فوتبال ایران", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("فوتبال جهان", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("تازه", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("ورزش سه", substring = true).assertDoesNotExist()
    }

    @Test
    fun `scores screen omits featured live broadcast spotlight section while showing live matches`() {
        val liveMatch = MatchSummary(
            id = "m_live_scores_1",
            host = TeamInfo(name = "پرسپولیس"),
            guest = TeamInfo(name = "استقلال"),
            goals = MatchGoals(host = 1, guest = 1),
            isLive = true,
            liveTime = "۵۴'"
        )
        composeTestRule.setContent {
            KhateBaziTheme(darkTheme = true) {
                ScoresScreen(
                    scoresState = ScoresUiState(
                        leagues = listOf(
                            LeagueGroup(
                                title = "لیگ برتر ایران",
                                sport = 1,
                                matches = listOf(liveMatch)
                            )
                        )
                    ),
                    watchedMatchIds = emptySet(),
                    onFilterChange = {},
                    onSportChange = {},
                    onSearchChange = {},
                    onRefreshClick = {},
                    onMatchClick = { _, _, _ -> },
                    onToggleWatchMatch = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("پخش ویژه", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("score_card_m_live_scores_1").assertIsDisplayed()
    }

    @Test
    fun `extractVarzesh3ArticleBody ignores svg path navbar and ld json and extracts clean news-body paragraphs`() {
        val trickyHtml = """
            <html><head>
            <script type="application/ld+json">{"@context":"https://schema.org","@type":"NewsArticle","headline":"رسمی: تمدید قرارداد","publisher":{"name":"ورزش سه | varzesh3"}}</script>
            </head><body>
            <header><nav><svg><path d="M0 0L10 10"/></svg><a href="/">صفحه‌اصلی</a><a href="/table">جدول لیگ برتر</a><span>آدرس: VARZESH3.IR</span></nav></header>
            <main>
              <div class="news-body v378zum5">
                <p style="text-align:justify">به گزارش &quot;ورزش سه&quot;، <strong>تیم سفیدپوش تمدید قرارداد دروازه‌بان بلژیکی را تا سال ۲۰۲۸ اعلام کرد.</strong></p>
                <div class="embed-box"><p>این قرارداد شامل یک فصل تمدید خودکار نیز خواهد بود و هواداران از این خبر استقبال کردند.</p></div>
                <aside><p>تبلیغات مرتبط</p></aside>
                <p>در ادامه تمرینات تیم با حضور کامل بازیکنان پیگیری می‌شود.</p>
              </div>
            </main>
            <script>self.__next_f.push([1,"<p>کد اسکریپت نباید نمایش داده شود</p>"])</script>
            </body></html>
        """.trimIndent()

        val body = SportsRepository.extractVarzesh3ArticleBody(trickyHtml)
        assertTrue(body.contains("تیم سفیدپوش تمدید قرارداد دروازه‌بان بلژیکی را تا سال ۲۰۲۸ اعلام کرد."))
        assertTrue(body.contains("این قرارداد شامل یک فصل تمدید خودکار نیز خواهد بود"))
        assertTrue(body.contains("در ادامه تمرینات تیم با حضور کامل بازیکنان پیگیری می‌شود."))
        assertTrue(!body.contains("@context"))
        assertTrue(!body.contains("schema.org"))
        assertTrue(!body.contains("صفحه‌اصلی"))
        assertTrue(!body.contains("ورزش سه"))
        assertTrue(!body.lowercase().contains("varzesh3"))
        assertTrue(!body.contains("تبلیغات مرتبط"))
        assertTrue(!body.contains("کد اسکریپت"))
    }

    @Test
    fun `classifyNewsCategory accurately separates world football iran football other sports and general articles`() {
        // World football: Nations League national teams
        assertEquals(
            NewsCategory.WORLD_FOOTBALL,
            SportsRepository.classifyNewsCategory(
                title = "اسپانیا-فرانسه: بمب یک‌چهارم نهایی لیگ ملت‌ها",
                link = "https://www.varzesh3.ir/news/2445601/اسپانیا-فرانسه"
            )
        )

        // World football with Arabic yeh + hamza ("رئال") and common Persian words ("امیدوار", "نیازمند", "هواداران")
        assertEquals(
            NewsCategory.WORLD_FOOTBALL,
            SportsRepository.classifyNewsCategory(
                title = "رسمی: کورتوا با رئال مادرید تمدید کرد",
                link = "https://www.varzesh3.ir/news/2445602/کورتوا-با-رئال-مادرید-تمدید-کرد",
                summary = "هواداران امیدوار هستند دروازه‌بان بلژیکی در مسیر قهرمانی بدرخشد و تیم نیازمند خرید جدید نباشد."
            )
        )

        // Iran football must NOT falsely match world/other substrings ("کارشناس"->"شنا", "تحلیل"/"دلیل"->"لیل", "میلیونی"->"لیون", "مسیر"->"مسی", "آوردن"->"اردن", "اینترنتی"->"اینتر")
        assertEquals(
            NewsCategory.IRAN_FOOTBALL,
            SportsRepository.classifyNewsCategory(
                title = "تحلیل کارشناس داوری از دلیل شکست پرسپولیس و خرید میلیونی در مسیر آوردن جام",
                link = "https://www.varzesh3.ir/news/2445603/تحلیل-پرسپولیس",
                summary = "واکنش اینترنتی به دیدار حساس سپاهان و استقلال"
            )
        )

        // Iran title match takes precedence over foreign opponent mentioned only in summary
        assertEquals(
            NewsCategory.IRAN_FOOTBALL,
            SportsRepository.classifyNewsCategory(
                title = "بازگشت سهراب به تمرین استقلال!",
                link = "https://www.varzesh3.ir/news/2445604/تمرین-استقلال",
                summary = "آبی‌پوشان خود را برای دیدار تدارکاتی مقابل العین آماده می‌کنند."
            )
        )

        // Other sports detected via summary/coach
        assertEquals(
            NewsCategory.OTHER,
            SportsRepository.classifyNewsCategory(
                title = "واکنش تند وحید شمسایی به جوایز سال آسیا",
                link = "https://www.varzesh3.ir/news/2445605/واکنش-شمسایی",
                summary = "سرمربی تیم ملی فوتسال نسبت به انتخاب‌ها اعتراض کرد."
            )
        )

        // Ambiguous / general sports article defaults to ALL with generic badge label instead of falsely saying "فوتبال ایران"
        val generalCategory = SportsRepository.classifyNewsCategory(
            title = "گزارش ویژه از تغییر قوانین داوری در فصل جدید",
            link = "https://www.varzesh3.ir/news/2445606/تغییر-قوانین-داوری",
            summary = "تغییرات جدید برای افزایش دقت در تصمیمات داوران بررسی شد."
        )
        assertEquals(NewsCategory.ALL, generalCategory)
        assertEquals("اخبار ورزشی", generalCategory.badgeLabelFa)
        assertEquals("همه", generalCategory.labelFa)
    }

    @Test
    fun `parseMatchHighlightsHtml extracts Next RSC video items and strips source branding`() {
        val sampleTagHtml = """
            <html><body>
            <script>self.__next_f.push([1,"12:{\"nav\":{\"items\":[{\"label\":\"خانه\"}]},\"videos\":{\"items\":[{\"cover\":\"https://video-icdn.varzesh3.ir/covers/2026/11/19/D/1bciqcpd.png\",\"duration\":\"03:05\",\"id\":569031,\"title\":\"خلاصه بازی الوصل 2 - حتا 1 \",\"persianPublishedOn\":\"14 ساعت پیش\",\"link\":\"https://video.varzesh3.ir/video/569031/خلاصه-بازی-الوصل-2-حتا-1\"},{\"cover\":\"https://video-icdn.varzesh3.ir/covers/2026/11/19/D/sqwovryz.jpg\",\"duration\":\"03:37\",\"id\":569014,\"title\":\"به گزارش ورزش سه، خلاصه بازی ملوان 1 - گل گهر 2\",\"persianPublishedOn\":\"21 ساعت پیش\",\"link\":\"https://video.varzesh3.ir/video/569014/خلاصه-بازی-ملوان-1-گل-گهر-2\"}]}}\n"])</script>
            </body></html>
        """.trimIndent()

        val items = SportsRepository.parseMatchHighlightsHtml(sampleTagHtml)
        assertEquals(2, items.size)

        assertEquals("569031", items[0].id)
        assertEquals("خلاصه بازی الوصل ۲ - حتا ۱", items[0].title)
        assertEquals("۰۳:۰۵", items[0].duration)
        assertEquals("۱۴ ساعت پیش", items[0].publishedAtFa)
        assertEquals("https://video-icdn.varzesh3.ir/covers/2026/11/19/D/1bciqcpd.png", items[0].posterUrl)

        assertEquals("569014", items[1].id)
        assertTrue(!items[1].title.contains("ورزش سه"))
        assertEquals("۰۳:۳۷", items[1].duration)
    }

    @Test
    fun `highlights screen renders dedicated highlights page and plays highlight in inline player on click`() {
        val highlights = listOf(
            MatchHighlightItem(
                id = "569031",
                title = "خلاصه بازی الوصل ۲ - حتا ۱",
                posterUrl = "https://video-icdn.varzesh3.ir/covers/1.png",
                duration = "۰۳:۰۵",
                publishedAtFa = "۱۴ ساعت پیش"
            ),
            MatchHighlightItem(
                id = "569014",
                title = "خلاصه بازی ملوان ۱ - گل گهر ۲",
                posterUrl = "https://video-icdn.varzesh3.ir/covers/2.jpg",
                duration = "۰۳:۳۷",
                publishedAtFa = "۲۱ ساعت پیش"
            )
        )

        var clickedHighlightId: String? = null
        var uiState by mutableStateOf(
            BroadcastUiState(
                highlights = highlights
            )
        )

        composeTestRule.setContent {
            KhateBaziTheme(darkTheme = true) {
                HighlightsScreen(
                    broadcastState = uiState,
                    onHighlightClick = { clicked ->
                        clickedHighlightId = clicked.id
                        uiState = uiState.copy(
                            activeProgramId = "highlight_${clicked.id}",
                            activeProgramTitle = clicked.title,
                            activeSourceLabel = "خلاصه بازی",
                            streamUrl = "https://video-vcdn.varzesh3.ir/sample.mp4"
                        )
                    },
                    onToggleFullscreen = {},
                    onClosePlayer = {
                        uiState = uiState.copy(activeProgramId = null, streamUrl = null)
                    },
                    onPlayerError = {},
                    onRefreshHighlights = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("خلاصه بازی‌ها").assertIsDisplayed()
        composeTestRule.onNodeWithTag("match_highlight_card_569031").assertIsDisplayed()
        composeTestRule.onNodeWithTag("highlight_duration_569031", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("ورزش سه", substring = true).assertDoesNotExist()

        // Tapping a highlight card starts playback in the inline player stage on HighlightsScreen
        composeTestRule.onNodeWithTag("match_highlight_card_569031").performClick()
        composeTestRule.waitForIdle()
        assertEquals("569031", clickedHighlightId)
        composeTestRule.onNodeWithTag("broadcast_player_stage").assertIsDisplayed()
    }

    @Test
    fun `broadcast screen separates highlights and shows live mark next to live game logo only`() {
        val liveAnten = BroadcastProgram(
            id = "ant_live_1",
            title = "پرسپولیس - سپاهان",
            time = "۱۸:۳۰",
            isLive = true,
            source = BroadcastSource.ANTEN,
            posterUrl = "https://www.anten.ir/posters/per_sep.jpg"
        )
        val liveAparat = BroadcastProgram(
            id = "apa_live_1",
            title = "پرسپولیس - سپاهان",
            time = "18:30",
            isLive = true,
            source = BroadcastSource.APARAT
        )
        val liveGame = MergedBroadcastGame(
            key = "persepolis_sepahan",
            title = "پرسپولیس - سپاهان",
            time = "۱۸:۳۰",
            isLive = true,
            posterUrl = "https://www.anten.ir/posters/per_sep.jpg",
            sources = mapOf(
                BroadcastSource.ANTEN to liveAnten,
                BroadcastSource.APARAT to liveAparat
            )
        )

        val upcomingAnten = BroadcastProgram(
            id = "ant_up_2",
            title = "آرسنال - لیورپول",
            time = "۲۲:۳۰",
            isLive = false,
            source = BroadcastSource.ANTEN,
            posterUrl = "https://www.anten.ir/posters/ars_liv.jpg"
        )
        val upcomingAparat = BroadcastProgram(
            id = "apa_up_2",
            title = "آرسنال - لیورپول",
            time = "22:30",
            isLive = false,
            source = BroadcastSource.APARAT
        )
        val scheduledGame = MergedBroadcastGame(
            key = "arsenal_liverpool",
            title = "آرسنال - لیورپول",
            time = "۲۲:۳۰",
            isLive = false,
            posterUrl = "https://www.anten.ir/posters/ars_liv.jpg",
            sources = mapOf(
                BroadcastSource.ANTEN to upcomingAnten,
                BroadcastSource.APARAT to upcomingAparat
            )
        )

        val uiState = BroadcastUiState(
            mergedGames = listOf(liveGame, scheduledGame),
            highlights = listOf(
                MatchHighlightItem(
                    id = "569031",
                    title = "خلاصه بازی الوصل ۲ - حتا ۱",
                    posterUrl = "https://video-icdn.varzesh3.ir/covers/1.png",
                    duration = "۰۳:۰۵",
                    publishedAtFa = "۱۴ ساعت پیش"
                )
            )
        )

        composeTestRule.setContent {
            KhateBaziTheme(darkTheme = true) {
                BroadcastScreen(
                    broadcastState = uiState,
                    onFilterChange = {},
                    onMergedGameClick = {},
                    onSelectQuality = {},
                    onToggleFullscreen = {},
                    onClosePlayer = {},
                    onPlayerError = {},
                    onSearchChange = {},
                    onRefreshPrograms = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        // Highlights are completely separated from BroadcastScreen and no Anten/Aparat branding appears
        composeTestRule.onNodeWithTag("match_highlights_section").assertDoesNotExist()
        composeTestRule.onNodeWithText("خلاصه بازی‌ها").assertDoesNotExist()
        composeTestRule.onNodeWithText("آنتن", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("آپارات", substring = true).assertDoesNotExist()

        // Main-page top slider shows blinking live mark BEFORE clicking any game
        composeTestRule.onNodeWithTag("poster_live_mark_persepolis_sepahan", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("poster_live_mark_arsenal_liverpool", useUnmergedTree = true)
            .assertDoesNotExist()

        // Scroll to games list and check live beacon mark next to logo BEFORE clicking any game
        composeTestRule.onNodeWithTag("broadcast_lazy_column")
            .performScrollToNode(hasTestTag("merged_game_persepolis_sepahan"))
        composeTestRule.onNodeWithTag("game_logo_live_mark_persepolis_sepahan", useUnmergedTree = true)
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("broadcast_lazy_column")
            .performScrollToNode(hasTestTag("merged_game_arsenal_liverpool"))
        composeTestRule.onNodeWithTag("game_logo_live_mark_arsenal_liverpool", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `parseAnten and parseAparat detect live games from numeric flags status strings and live buckets`() {
        val antenJson = """
            {
              "livePrograms": [
                {"programId": "ant_bucket_1", "titleProgram": "استقلال - سپاهان", "time": "18:30"}
              ],
              "today": [
                {"programId": "ant_status_2", "titleProgram": "تراکتور - گل گهر", "time": "19:00", "status": "on_air"},
                {"programId": "ant_sched_3", "titleProgram": "آرسنال - چلسی", "time": "22:30", "status": "upcoming"}
              ]
            }
        """.trimIndent()

        val antenPrograms = SportsRepository.parseAntenProgramsFeed(
            raw = antenJson,
            todayIsoDate = "2026-11-20",
            todayJalaliDate = "1405/08/29"
        )
        assertTrue(antenPrograms.first { it.id == "ant_bucket_1" }.isLive)
        assertTrue(antenPrograms.first { it.id == "ant_status_2" }.isLive)
        assertTrue(!antenPrograms.first { it.id == "ant_sched_3" }.isLive)

        val aparatJson = """
            {
              "data": {
                "today_matches": [
                  {"uuid": "ap_num_1", "title": "استقلال - سپاهان", "is_live": 1, "start_time": "18:30"},
                  {"uuid": "ap_str_2", "title": "تراکتور - گل گهر", "status": "live", "start_time": "19:00"},
                  {"uuid": "ap_up_3", "title": "آرسنال - چلسی", "is_live": 0, "status": "not_started", "start_time": "22:30"}
                ]
              }
            }
        """.trimIndent()

        val aparatPrograms = SportsRepository.parseAparatProgramsFeed(
            raw = aparatJson,
            todayIsoDate = "2026-11-20",
            todayJalaliDate = "1405/08/29",
            trustTodayEndpoint = true
        )
        assertTrue(aparatPrograms.first { it.id == "ap_num_1" }.isLive)
        assertTrue(aparatPrograms.first { it.id == "ap_str_2" }.isLive)
        assertTrue(!aparatPrograms.first { it.id == "ap_up_3" }.isLive)
    }

    @Test
    fun `broadcast hides server labels filter chips and status text while top bar hides live count and splash animates logo`() {
        val antenProgram = BroadcastProgram(
            id = "ant_clean_1",
            title = "رئال مادرید - بارسلونا",
            time = "۲۲:۳۰",
            isLive = true,
            source = BroadcastSource.ANTEN,
            posterUrl = "https://www.anten.ir/posters/clasico.jpg"
        )
        val aparatProgram = BroadcastProgram(
            id = "apa_clean_1",
            title = "رئال مادرید - بارسلونا",
            time = "22:30",
            isLive = true,
            source = BroadcastSource.APARAT
        )
        val game = MergedBroadcastGame(
            key = "real_barca",
            title = "رئال مادرید - بارسلونا",
            time = "۲۲:۳۰",
            isLive = true,
            posterUrl = "https://www.anten.ir/posters/clasico.jpg",
            sources = mapOf(
                BroadcastSource.ANTEN to antenProgram,
                BroadcastSource.APARAT to aparatProgram
            )
        )
        val uiState = BroadcastUiState(
            mergedGames = listOf(game),
            programsStatus = "۵ مسابقه آمادهٔ پخش"
        )

        var showSplash by mutableStateOf(false)
        composeTestRule.setContent {
            KhateBaziTheme(darkTheme = true) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        KhateBaziTopBar(
                            liveCount = 7,
                            watchedCount = 0,
                            isDarkTheme = true,
                            isRefreshing = false,
                            onRefreshClick = {},
                            onOpenNotificationSettings = {},
                            onToggleTheme = {}
                        )
                        BroadcastScreen(
                            broadcastState = uiState,
                            onFilterChange = {},
                            onMergedGameClick = {},
                            onSelectQuality = {},
                            onToggleFullscreen = {},
                            onClosePlayer = {},
                            onPlayerError = {},
                            onSearchChange = {},
                            onRefreshPrograms = {}
                        )
                    }
                    StartupSplashOverlay(
                        visible = showSplash,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        // Top bar renders brand logo and hides live count pill
        composeTestRule.onNodeWithTag("topbar_brand_logo").assertIsDisplayed()
        composeTestRule.onNodeWithText("۷ زنده").assertDoesNotExist()

        // Slider, header, and game cards hide server 1/2 badges, filter chips, and status text
        composeTestRule.onNodeWithText("سرور ۱", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("سرور ۲", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("همهٔ بازی‌ها", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("آمادهٔ پخش", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("broadcast_filter_all").assertDoesNotExist()
        composeTestRule.onNodeWithTag("broadcast_programs_status").assertDoesNotExist()

        // Startup splash overlay displays animated beIN logo when visible
        showSplash = true
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.onNodeWithTag("app_startup_loading").assertIsDisplayed()
        composeTestRule.onNodeWithTag("splash_animated_logo").assertIsDisplayed()
    }

    @Test
    fun `tomorrow matches are never marked live even with live label and Anten status 2 marks current live games accurately`() {
        val antenRealFormatJson = """
            {
              "calendar": [
                {
                  "date": "2026/11/21",
                  "items": [
                    {
                      "program": {
                        "id": 187734,
                        "status": 2,
                        "isLive": false,
                        "remainingToStart": 0,
                        "startAt": "2026-11-21T15:53:43",
                        "upperTitle": "هفته ۱۱ لیگ برتر",
                        "title": "منچسترسیتی - فولام"
                      }
                    },
                    {
                      "program": {
                        "id": 187740,
                        "status": 1,
                        "isLive": false,
                        "remainingToStart": 1800,
                        "startAt": "2026-11-21T18:00:00",
                        "upperTitle": "پخش زنده هفته ۱۱ بوندسلیگا",
                        "title": "مونشن گلادباخ - دورتموند"
                      }
                    }
                  ]
                },
                {
                  "date": "2026/11/22",
                  "items": [
                    {
                      "program": {
                        "id": 187780,
                        "status": 1,
                        "isLive": false,
                        "remainingToStart": 85152,
                        "startAt": "2026-11-22T16:30:00",
                        "upperTitle": "پخش زنده لالیگا اسپانیا",
                        "label": "پخش زنده",
                        "title": "بارسلونا - ویارئال"
                      }
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val antenPrograms = SportsRepository.parseAntenProgramsFeed(
            raw = antenRealFormatJson,
            todayIsoDate = "2026-11-21",
            todayJalaliDate = "1405/08/30"
        )
        val cityLive = antenPrograms.first { it.id == "187734" }
        val bvbUpcoming = antenPrograms.first { it.id == "187740" }
        val barcaTomorrow = antenPrograms.first { it.id == "187780" }

        assertTrue(cityLive.isLive && !cityLive.isTomorrow)
        assertTrue(!bvbUpcoming.isLive && !bvbUpcoming.isTomorrow)
        assertTrue(!barcaTomorrow.isLive && barcaTomorrow.isTomorrow)

        val aparatPrograms = listOf(
            BroadcastProgram(
                id = "ap_city",
                title = "منچسترسیتی - فولام",
                time = "16:00",
                isLive = true,
                source = BroadcastSource.APARAT,
                isTomorrow = false
            ),
            BroadcastProgram(
                id = "ap_barca",
                title = "بارسلونا - ویارئال",
                time = "16:30",
                isLive = true,
                source = BroadcastSource.APARAT,
                isTomorrow = false
            )
        )
        val merged = SportsRepository().mergeBroadcastPrograms(antenPrograms, aparatPrograms)
        val mergedCity = merged.first { it.title.contains("منچسترسیتی") }
        val mergedBarca = merged.first { it.title.contains("بارسلونا") }

        assertEquals("۱۶:۰۰", mergedCity.time)
        assertTrue(mergedCity.isLive && !mergedCity.isTomorrow)
        assertTrue(!mergedBarca.isLive && mergedBarca.isTomorrow)

        val tehran1700Ms = SportsRepository.parseHttpDateHeaderMs("Sat, 21 Nov 2026 13:30:00 GMT")!!
        val today2330 = SportsRepository.broadcastSortKeyMinutes("۲۳:۳۰", isTomorrow = false, nowMs = tehran1700Ms)
        val today0030 = SportsRepository.broadcastSortKeyMinutes("۰۰:۳۰", isTomorrow = false, nowMs = tehran1700Ms)
        assertTrue(today0030 > today2330)

        val tmrw0230 = SportsRepository.broadcastSortKeyMinutes("۰۲:۳۰", isTomorrow = true, nowMs = tehran1700Ms)
        val tmrw1630 = SportsRepository.broadcastSortKeyMinutes("۱۶:۳۰", isTomorrow = true, nowMs = tehran1700Ms)
        assertTrue(tmrw0230 < tmrw1630)
    }

    @Test
    fun `future 23_30 match is never marked live before kickoff even if section bucket or stale flags claim live`() {
        // 13:30 GMT == 17:00 Tehran time (UTC+3:30)
        val tehran1700Ms = SportsRepository.parseHttpDateHeaderMs("Sun, 22 Nov 2026 13:30:00 GMT")!!
        // 19:50 GMT == 23:20 Tehran time (10 min before 23:30 kickoff — allowed pre-match live window)
        val tehran2320Ms = SportsRepository.parseHttpDateHeaderMs("Sun, 22 Nov 2026 19:50:00 GMT")!!
        // 20:15 GMT == 23:45 Tehran time (15 min into the match)
        val tehran2345Ms = SportsRepository.parseHttpDateHeaderMs("Sun, 22 Nov 2026 20:15:00 GMT")!!
        // 21:00 GMT == 00:30 Tehran time next morning (60 min after 23:30 kickoff — still live 2nd half)
        val tehran0030Ms = SportsRepository.parseHttpDateHeaderMs("Sun, 22 Nov 2026 21:00:00 GMT")!!
        // 01:00 GMT == 04:30 Tehran time (5 hours after 23:30 — not live)
        val tehran0430Ms = SportsRepository.parseHttpDateHeaderMs("Mon, 23 Nov 2026 01:00:00 GMT")!!

        assertTrue(SportsRepository.isTehranKickoffTooFarInFutureToBeLive("۲۳:۳۰", false, tehran1700Ms))
        assertTrue(SportsRepository.isTehranKickoffTooFarInFutureToBeLive("۰۰:۳۰", false, tehran1700Ms))
        assertTrue(!SportsRepository.isTehranKickoffTooFarInFutureToBeLive("۲۳:۳۰", false, tehran2320Ms))
        assertTrue(!SportsRepository.isTehranKickoffTooFarInFutureToBeLive("۲۳:۳۰", false, tehran2345Ms))
        assertTrue(!SportsRepository.isTehranKickoffTooFarInFutureToBeLive("۲۳:۳۰", false, tehran0030Ms))
        assertTrue(SportsRepository.isTehranKickoffTooFarInFutureToBeLive("۲۳:۳۰", false, tehran0430Ms))

        // Aparat home_data "live" section containing a 23:30 match with is_live=false AND another with stale is_live=true
        val aparatHomeJson = """
            {
              "data": [
                {
                  "type": "live",
                  "data": [
                    {
                      "uuid": "ap_2330_false",
                      "title": "رئال مادرید - بارسلونا",
                      "start_time": "23:30",
                      "is_live": false
                    },
                    {
                      "uuid": "ap_2330_stale",
                      "title": "اینتر - میلان",
                      "start_time": "23:30",
                      "is_live": true
                    },
                    {
                      "uuid": "ap_1645_real",
                      "title": "آرسنال - تاتنهام",
                      "start_time": "16:45",
                      "is_live": true
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        // Without clockCheckNowMs, explicit is_live=false still blocks section forceLive
        val aparatWithoutClock = SportsRepository.parseAparatHomeData(
            raw = aparatHomeJson,
            todayIsoDate = "2026-11-22",
            todayJalaliDate = "1405/09/01"
        ).programs
        assertTrue(!aparatWithoutClock.first { it.id == "ap_2330_false" }.isLive)

        // With clockCheckNowMs = 17:00 Tehran, BOTH 23:30 games are blocked from being live, while 16:45 stays live
        val aparatWithClock = SportsRepository.parseAparatHomeData(
            raw = aparatHomeJson,
            todayIsoDate = "2026-11-22",
            todayJalaliDate = "1405/09/01",
            clockCheckNowMs = tehran1700Ms
        ).programs
        assertTrue(!aparatWithClock.first { it.id == "ap_2330_false" }.isLive)
        assertTrue(!aparatWithClock.first { it.id == "ap_2330_stale" }.isLive)
        assertTrue(aparatWithClock.first { it.id == "ap_1645_real" }.isLive)

        // Anten hasLive/isLiveBroadcast capability flags do NOT mark a 23:30 game live
        val antenJson = """
            {
              "today": [
                {
                  "programId": "ant_2330",
                  "titleProgram": "اینتر - میلان",
                  "startAt": "2026-11-22T23:30:00",
                  "hasLive": true,
                  "isLiveBroadcast": true
                }
              ]
            }
        """.trimIndent()
        val antenPrograms = SportsRepository.parseAntenProgramsFeed(
            raw = antenJson,
            todayIsoDate = "2026-11-22",
            todayJalaliDate = "1405/09/01",
            clockCheckNowMs = tehran1700Ms
        )
        assertTrue(!antenPrograms.first { it.id == "ant_2330" }.isLive)

        // Even during mergeBroadcastPrograms, a 23:30 game with a bogus live flag from one source is NOT live at 17:00
        val mergedAt1700 = SportsRepository().mergeBroadcastPrograms(
            antenItems = listOf(
                BroadcastProgram(id = "a1", title = "رئال مادرید - بارسلونا", time = "۲۳:۳۰", isLive = false, source = BroadcastSource.ANTEN)
            ),
            aparatItems = listOf(
                BroadcastProgram(id = "p1", title = "رئال مادرید - بارسلونا", time = "23:30", isLive = true, source = BroadcastSource.APARAT)
            ),
            nowMs = tehran1700Ms
        )
        assertTrue(!mergedAt1700.first().isLive)

        // At 23:45 Tehran time, the same 23:30 match IS allowed to be live
        val mergedAt2345 = SportsRepository().mergeBroadcastPrograms(
            antenItems = listOf(
                BroadcastProgram(id = "a1", title = "رئال مادرید - بارسلونا", time = "۲۳:۳۰", isLive = true, source = BroadcastSource.ANTEN)
            ),
            aparatItems = listOf(
                BroadcastProgram(id = "p1", title = "رئال مادرید - بارسلونا", time = "23:30", isLive = true, source = BroadcastSource.APARAT)
            ),
            nowMs = tehran2345Ms
        )
        assertTrue(mergedAt2345.first().isLive)
    }

    @Test
    fun `after midnight ongoing live matches started yesterday stay visible while finished yesterday matches are excluded`() {
        // 21:00 GMT on Nov 24 == 00:30 Tehran time on Nov 25 (UTC+3:30)
        val tehran0030Ms = SportsRepository.parseHttpDateHeaderMs("Tue, 24 Nov 2026 21:00:00 GMT")!!
        // 06:30 GMT on Nov 25 == 10:00 Tehran time on Nov 25
        val tehran1000Ms = SportsRepository.parseHttpDateHeaderMs("Wed, 25 Nov 2026 06:30:00 GMT")!!

        val antenJson = """
            {
              "livePrograms": [
                {
                  "programId": "ant_yest_live_bucket",
                  "titleProgram": "بایرن مونیخ - پاری سن ژرمن",
                  "status": 2,
                  "startAt": "2026-11-24T22:30:00"
                }
              ],
              "calendar": [
                {
                  "date": "2026/11/24",
                  "items": [
                    {
                      "program": {
                        "id": 9001,
                        "status": 2,
                        "isLive": false,
                        "remainingToStart": 0,
                        "startAt": "2026-11-24T23:30:00",
                        "title": "رئال مادرید - منچسترسیتی"
                      }
                    },
                    {
                      "program": {
                        "id": 9002,
                        "status": 3,
                        "isLive": false,
                        "startAt": "2026-11-24T19:00:00",
                        "title": "بازی تمام شده دیروز"
                      }
                    }
                  ]
                },
                {
                  "date": "2026/11/25",
                  "items": [
                    {
                      "program": {
                        "id": 9003,
                        "status": 2,
                        "isLive": false,
                        "startAt": "2026-11-25T00:15:00",
                        "title": "اینتر میامی - لس آنجلس"
                      }
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val antenAt0030 = SportsRepository.parseAntenProgramsFeed(
            raw = antenJson,
            todayIsoDate = "2026-11-25",
            todayJalaliDate = "1405/09/04",
            clockCheckNowMs = tehran0030Ms
        )
        assertTrue(antenAt0030.any { it.id == "9001" && it.isLive && !it.isTomorrow })
        assertTrue(antenAt0030.any { it.id == "ant_yest_live_bucket" && it.isLive && !it.isTomorrow })
        assertTrue(antenAt0030.any { it.id == "9003" && it.isLive && !it.isTomorrow })
        assertTrue(antenAt0030.none { it.id == "9002" })

        // By 10:00 AM the next morning, yesterday's stale live flags must NOT stay visible
        val antenAt1000 = SportsRepository.parseAntenProgramsFeed(
            raw = antenJson,
            todayIsoDate = "2026-11-25",
            todayJalaliDate = "1405/09/04",
            clockCheckNowMs = tehran1000Ms
        )
        assertTrue(antenAt1000.none { it.id == "9001" })
        assertTrue(antenAt1000.none { it.id == "ant_yest_live_bucket" })

        // Aparat home_data with ongoing match from yesterday 23:30 and finished match from yesterday 19:00
        val aparatHomeJson = """
            {
              "data": [
                {
                  "type": "live",
                  "data": [
                    {
                      "uuid": "ap_yest_2330_live",
                      "title": "رئال مادرید - منچسترسیتی",
                      "start_time_date": "2026-11-24 23:30:00",
                      "is_live": true
                    },
                    {
                      "uuid": "ap_yest_1900_done",
                      "title": "بازی تمام شده دیروز",
                      "start_time_date": "2026-11-24 19:00:00",
                      "is_live": false
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val aparatAt0030 = SportsRepository.parseAparatHomeData(
            raw = aparatHomeJson,
            todayIsoDate = "2026-11-25",
            todayJalaliDate = "1405/09/04",
            clockCheckNowMs = tehran0030Ms
        ).programs
        assertTrue(aparatAt0030.any { it.id == "ap_yest_2330_live" && it.isLive && !it.isTomorrow })
        assertTrue(aparatAt0030.none { it.id == "ap_yest_1900_done" })

        // Merge at 00:30 keeps shared yesterday carryover match AND rescues single-source ongoing carryover match
        val mergedAt0030 = SportsRepository().mergeBroadcastPrograms(
            antenItems = antenAt0030,
            aparatItems = aparatAt0030,
            nowMs = tehran0030Ms
        )
        assertTrue(mergedAt0030.any { it.title.contains("رئال مادرید") && it.isLive && it.sources.size == 2 })
        assertTrue(mergedAt0030.any { it.title.contains("بایرن مونیخ") && it.isLive && it.sources.size == 1 })

        // Post-midnight live score merge keeps yesterday's still-live matches without pulling finished matches
        val todayLeagues = listOf(
            LeagueGroup(
                title = "لیگ قهرمانان اروپا",
                sport = 1,
                matches = listOf(
                    MatchSummary(
                        id = "m_today_1",
                        host = TeamInfo("1", "آرسنال", ""),
                        guest = TeamInfo("2", "چلسی", ""),
                        goals = null,
                        isLive = false,
                        liveTime = "",
                        statusTitle = "",
                        time = "23:30",
                        date = "2026-11-25",
                        startOnUtc = "",
                        link = "",
                        liveStreamLink = ""
                    )
                )
            )
        )
        val yesterdayLeagues = listOf(
            LeagueGroup(
                title = "لیگ قهرمانان اروپا",
                sport = 1,
                matches = listOf(
                    MatchSummary(
                        id = "m_yest_live",
                        host = TeamInfo("3", "رئال مادرید", ""),
                        guest = TeamInfo("4", "منچسترسیتی", ""),
                        goals = MatchGoals(2, 1),
                        isLive = true,
                        liveTime = "62'",
                        statusTitle = "نیمه دوم",
                        time = "23:30",
                        date = "2026-11-24",
                        startOnUtc = "",
                        link = "",
                        liveStreamLink = ""
                    ),
                    MatchSummary(
                        id = "m_yest_done",
                        host = TeamInfo("5", "میلان", ""),
                        guest = TeamInfo("6", "اینتر", ""),
                        goals = MatchGoals(1, 0),
                        isLive = false,
                        liveTime = "",
                        statusTitle = "پایان",
                        time = "20:00",
                        date = "2026-11-24",
                        startOnUtc = "",
                        link = "",
                        liveStreamLink = ""
                    )
                )
            )
        )
        val mergedScores = SportsRepository.mergePostMidnightLiveScoreLeagues(todayLeagues, yesterdayLeagues)
        val uclMatches = mergedScores.first { it.title == "لیگ قهرمانان اروپا" }.matches
        assertEquals("m_yest_live", uclMatches.first().id)
        assertTrue(uclMatches.any { it.id == "m_today_1" })
        assertTrue(uclMatches.none { it.id == "m_yest_done" })

        // Chronological sort for live games at 00:30 puts 23:30 carryover before 00:15
        val key2330 = SportsRepository.broadcastSortKeyMinutes("۲۳:۳۰", isTomorrow = false, nowMs = tehran0030Ms, isLive = true)
        val key0015 = SportsRepository.broadcastSortKeyMinutes("۰۰:۱۵", isTomorrow = false, nowMs = tehran0030Ms, isLive = true)
        assertTrue(key2330 < key0015)
    }

    @Test
    fun `fullscreen landscape multi-view renders up to 4 simultaneous games with audio focus and layout toggle`() {
        var extraSlots by mutableStateOf<List<MultiViewSlot>>(emptyList())
        var layoutMode by mutableStateOf(MultiViewLayoutMode.GRID)
        var audioKey by mutableStateOf(MULTI_VIEW_PRIMARY_KEY)
        var pickerOpen by mutableStateOf(false)

        val liveGames = listOf(
            MergedBroadcastGame(
                key = "g1",
                title = "آرسنال - چلسی",
                time = "۲۱:۰۰",
                isLive = true,
                sources = mapOf(
                    BroadcastSource.APARAT to BroadcastProgram("p1", "آرسنال - چلسی", "۲۱:۰۰", true, BroadcastSource.APARAT)
                )
            ),
            MergedBroadcastGame(
                key = "g2",
                title = "رئال مادرید - بارسلونا",
                time = "۲۱:۳۰",
                isLive = true,
                sources = mapOf(
                    BroadcastSource.APARAT to BroadcastProgram("p2", "رئال مادرید - بارسلونا", "۲۱:۳۰", true, BroadcastSource.APARAT)
                )
            ),
            MergedBroadcastGame(
                key = "g3",
                title = "اینتر - میلان",
                time = "۲۲:۱۵",
                isLive = true,
                sources = mapOf(
                    BroadcastSource.APARAT to BroadcastProgram("p3", "اینتر - میلان", "۲۲:۱۵", true, BroadcastSource.APARAT)
                )
            )
        )

        composeTestRule.setContent {
            KhateBaziTheme(darkTheme = true) {
                val controller = rememberBroadcastPlayerController(
                    streamUrl = "https://example.com/live/arsenal.m3u8",
                    onPlayerError = {}
                )
                FullscreenBroadcastPlayerOverlay(
                    controller = controller,
                    programTitle = "آرسنال - چلسی",
                    onExitFullscreen = {},
                    enablePremierLeagueBroadcastHud = true,
                    activeProgramId = "p1",
                    multiViewSlots = extraSlots,
                    multiViewLayoutMode = layoutMode,
                    multiViewAudioSlotKey = audioKey,
                    isMultiViewPickerOpen = pickerOpen,
                    mergedGames = liveGames,
                    onOpenMultiViewPicker = { pickerOpen = true },
                    onCloseMultiViewPicker = { pickerOpen = false },
                    onAddOrToggleMultiViewGame = { game ->
                        if (extraSlots.any { it.slotKey == game.key }) {
                            extraSlots = extraSlots.filterNot { it.slotKey == game.key }
                        } else {
                            extraSlots = extraSlots + MultiViewSlot(
                                slotKey = game.key,
                                programId = game.sources.values.first().id,
                                title = game.title,
                                sourceLabel = "پخش از آپارات",
                                source = BroadcastSource.APARAT,
                                streamUrl = "https://example.com/live/${game.key}.m3u8",
                                isLoading = false
                            )
                        }
                    },
                    onRemoveMultiViewSlot = { key ->
                        extraSlots = extraSlots.filterNot { it.slotKey == key }
                    },
                    onSelectMultiViewAudioSlot = { key -> audioKey = key },
                    onToggleMultiViewLayout = {
                        layoutMode = if (layoutMode == MultiViewLayoutMode.GRID) {
                            MultiViewLayoutMode.FOCUS
                        } else {
                            MultiViewLayoutMode.GRID
                        }
                    },
                    onClearMultiView = { extraSlots = emptyList() }
                )
            }
        }

        // Single fullscreen exposes Multi-View trigger pill
        composeTestRule.onNodeWithTag("player_multiview_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("player_multiview_button").performClick()
        composeTestRule.onNodeWithTag("multiview_picker_dialog").assertIsDisplayed()

        // Add 2 extra matches -> 3 simultaneous games total
        composeTestRule.onNodeWithTag("multiview_picker_game_g2").performClick()
        composeTestRule.onNodeWithTag("multiview_picker_game_g3").performClick()
        composeTestRule.onNodeWithTag("multiview_picker_done_button").performClick()

        composeTestRule.onNodeWithTag("multiview_broadcast_grid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("multiview_tile_primary").assertIsDisplayed()
        composeTestRule.onNodeWithTag("multiview_tile_g2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("multiview_tile_g3").assertIsDisplayed()
        composeTestRule.onNodeWithTag("multiview_quick_add_fourth").assertIsDisplayed()

        // Toggle layout from GRID to FOCUS
        composeTestRule.onNodeWithTag("multiview_layout_toggle").performClick()
        assertEquals(MultiViewLayoutMode.FOCUS, layoutMode)

        // Return cleanly to single fullscreen
        composeTestRule.onNodeWithTag("multiview_exit_single_button").performClick()
        assertTrue(extraSlots.isEmpty())
        composeTestRule.onNodeWithTag("multiview_broadcast_grid").assertDoesNotExist()
    }
}
