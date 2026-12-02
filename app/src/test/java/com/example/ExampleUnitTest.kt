package com.example

import com.example.data.model.BroadcastProgram
import com.example.data.model.BroadcastSource
import com.example.data.model.LeagueGroup
import com.example.data.model.MatchEvent
import com.example.data.model.MatchGoals
import com.example.data.model.MatchSummary
import com.example.data.model.TeamInfo
import com.example.data.model.WorldTeamDirectory
import com.example.data.network.SportsRepository
import com.example.data.network.StoryRepository
import com.example.ui.components.resolveNewGoalEventForScore
import com.example.ui.components.stableGoalEventKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Font
import java.io.File

class ExampleUnitTest {
    @Test
    fun vazirmatnFontsSupportPersianGlyphs() {
        val weights = listOf(
            "vazirmatn.ttf",
            "vazirmatn_medium.ttf",
            "vazirmatn_semibold.ttf",
            "vazirmatn_bold.ttf",
            "vazirmatn_extrabold.ttf"
        )
        for (name in weights) {
            val file = File("src/main/res/font/$name")
            assertTrue("Missing font file: $name", file.exists())
            val font = Font.createFont(Font.TRUETYPE_FONT, file)
            val ok = font.canDisplay('\u06CC') && font.canDisplay('\u0627') && font.canDisplay('\u06F1')
            assertTrue("$name is missing Persian glyphs", ok)
        }
    }

    @Test
    fun broadcastSourcesContainOnlyAntenAndAparat() {
        assertEquals(
            listOf(BroadcastSource.ANTEN, BroadcastSource.APARAT),
            BroadcastSource.entries
        )
    }

    @Test
    fun normalizeRemoteImageUrlHandlesHttpProtocolRelativeAndPaths() {
        assertEquals(
            "https://news-cdn.varzesh3.ir/pictures/2025/photo.jpg",
            SportsRepository.normalizeRemoteImageUrl("http://news-cdn.varzesh3.ir/pictures/2025/photo.jpg")
        )
        assertEquals(
            "https://www.anten.ir/uploads/poster.webp",
            SportsRepository.normalizeRemoteImageUrl("uploads/poster.webp", "https://www.anten.ir")
        )
        assertEquals(
            "https://www.aparatsport.com/images/match.png",
            SportsRepository.normalizeRemoteImageUrl("//www.aparatsport.com/images/match.png")
        )
    }

    @Test
    fun extractOgImageAndNewsHtmlMapResolveRealImages() {
        val articleHtml = """
            <html><head>
            <meta property="og:image" content="http://news-cdn.varzesh3.ir/pictures/2025/05/10/hero.jpg" />
            </head></html>
        """.trimIndent()
        assertEquals(
            "https://news-cdn.varzesh3.ir/pictures/2025/05/10/hero.jpg",
            SportsRepository.extractOgImageUrl(articleHtml)
        )

        val newsListHtml = """
            <div class="news-item">
              <a href="/news/2104567/derby-report"><img data-src="http://news-cdn.varzesh3.ir/pictures/2025/05/10/derby.jpg" /></a>
              <div class="title">
                <a href="/news/2104567/derby-report">گزارش ویژه از آمادگی دو تیم پیش از دربی بزرگ تهران</a>
              </div>
            </div>
        """.trimIndent()

        val articles = SportsRepository.parseVarzesh3NewsPageHtml(newsListHtml)
        assertEquals(1, articles.size)
        assertEquals("2104567", articles[0].id)
        assertEquals(
            "https://news-cdn.varzesh3.ir/pictures/2025/05/10/derby.jpg",
            articles[0].imageUrl
        )
    }

    @Test
    fun postMidnightCarryoverLogicPreservesYesterdayLiveMatches() {
        // 21:00 GMT Nov 24 == 00:30 Tehran Nov 25
        val tehran0030Ms = SportsRepository.parseHttpDateHeaderMs("Tue, 24 Nov 2026 21:00:00 GMT")!!
        // 06:30 GMT Nov 25 == 10:00 Tehran Nov 25
        val tehran1000Ms = SportsRepository.parseHttpDateHeaderMs("Wed, 25 Nov 2026 06:30:00 GMT")!!

        assertTrue(SportsRepository.isTehranPostMidnightCarryoverHour(tehran0030Ms))
        assertFalse(SportsRepository.isTehranPostMidnightCarryoverHour(tehran1000Ms))

        assertTrue(SportsRepository.isLateEveningCarryoverKickoff("۲۳:۳۰", tehran0030Ms))
        assertTrue(SportsRepository.isLateEveningCarryoverKickoff("22:30", tehran0030Ms))
        assertFalse(SportsRepository.isLateEveningCarryoverKickoff("18:00", tehran0030Ms))
        assertFalse(SportsRepository.isLateEveningCarryoverKickoff("23:30", tehran1000Ms))

        // Date text classification distinguishes YESTERDAY from OTHER
        assertEquals(
            SportsRepository.Companion.ScheduleDay.YESTERDAY,
            SportsRepository.classifyTextScheduleDay("2026-11-24T23:30:00", "2026-11-25", "1405/09/04")
        )
        assertEquals(
            SportsRepository.Companion.ScheduleDay.YESTERDAY,
            SportsRepository.classifyTextScheduleDay("دیروز", "2026-11-25", "1405/09/04")
        )
        assertEquals(
            SportsRepository.Companion.ScheduleDay.YESTERDAY,
            SportsRepository.classifyTextScheduleDay("1405/09/03", "2026-11-25", "1405/09/04")
        )
        assertEquals(
            SportsRepository.Companion.ScheduleDay.OTHER,
            SportsRepository.classifyTextScheduleDay("2026-11-22", "2026-11-25", "1405/09/04")
        )

        // Broadcast merge rescues ongoing late-evening live carryover when one upstream feed rolled over at midnight
        val repo = SportsRepository()
        val antenList = listOf(
            BroadcastProgram(id = "a1", title = "رئال مادرید - منچسترسیتی", time = "۲۳:۳۰", isLive = true, source = BroadcastSource.ANTEN),
            BroadcastProgram(id = "a2", title = "بایرن مونیخ - پاری سن ژرمن", time = "۲۲:۳۰", isLive = true, source = BroadcastSource.ANTEN),
            BroadcastProgram(id = "a3", title = "آرسنال - چلسی", time = "۲۰:۰۰", isLive = false, source = BroadcastSource.ANTEN)
        )
        val aparatList = listOf(
            BroadcastProgram(id = "p1", title = "رئال مادرید - منچسترسیتی", time = "23:30", isLive = true, source = BroadcastSource.APARAT)
        )
        val mergedAt0030 = repo.mergeBroadcastPrograms(antenList, aparatList, nowMs = tehran0030Ms)
        assertTrue(mergedAt0030.any { it.title.contains("رئال مادرید") && it.isLive && it.sources.size == 2 })
        assertTrue(mergedAt0030.any { it.title.contains("بایرن مونیخ") && it.isLive && it.sources.size == 1 })
        assertTrue(mergedAt0030.none { it.title.contains("آرسنال") })

        // During daytime (10:00), strict intersection still excludes unmatched games
        val mergedAt1000 = repo.mergeBroadcastPrograms(antenList, aparatList, nowMs = tehran1000Ms)
        assertTrue(mergedAt1000.none { it.title.contains("بایرن مونیخ") })

        // Live scores post-midnight merge keeps yesterday's ongoing matches and excludes finished ones
        val todayLeagues = listOf(
            LeagueGroup(
                title = "لیگ قهرمانان اروپا",
                sport = 1,
                matches = listOf(
                    MatchSummary("m_today", TeamInfo("1", "آرسنال", ""), TeamInfo("2", "چلسی", ""), null, false, "", "", "23:30", "2026-11-25", "", "", "")
                )
            )
        )
        val yesterdayLeagues = listOf(
            LeagueGroup(
                title = "لیگ قهرمانان اروپا",
                sport = 1,
                matches = listOf(
                    MatchSummary("m_yest_live", TeamInfo("3", "رئال مادرید", ""), TeamInfo("4", "منچسترسیتی", ""), MatchGoals(2, 1), true, "62'", "نیمه دوم", "23:30", "2026-11-24", "", "", ""),
                    MatchSummary("m_yest_done", TeamInfo("5", "میلان", ""), TeamInfo("6", "اینتر", ""), MatchGoals(1, 0), false, "", "پایان", "20:00", "2026-11-24", "", "", "")
                )
            )
        )
        val mergedScores = SportsRepository.mergePostMidnightLiveScoreLeagues(todayLeagues, yesterdayLeagues)
        val matches = mergedScores.first().matches
        assertEquals(listOf("m_yest_live", "m_today"), matches.map { it.id })

        // Chronological sort for live games at 00:30 puts 23:30 carryover before 00:15
        val key2330 = SportsRepository.broadcastSortKeyMinutes("۲۳:۳۰", isTomorrow = false, nowMs = tehran0030Ms, isLive = true)
        val key0015 = SportsRepository.broadcastSortKeyMinutes("۰۰:۱۵", isTomorrow = false, nowMs = tehran0030Ms, isLive = true)
        assertTrue(key2330 < key0015)
    }

    @Test
    fun worldTeamDirectoryFindsPersianAndEnglishTeamsInstantly() {
        val barcaFa = WorldTeamDirectory.search("بارسلونا")
        assertTrue(barcaFa.isNotEmpty())
        assertEquals("بارسلونا", barcaFa.first().team.name)
        assertTrue(barcaFa.first().team.logoUrl.startsWith("https://"))

        val barcaPrefix = WorldTeamDirectory.search("بارس")
        assertTrue(barcaPrefix.any { it.team.name == "بارسلونا" })
        assertEquals("Barcelona", WorldTeamDirectory.resolveEnglishQuery("بارس"))

        val barcaEn = WorldTeamDirectory.search("barcelona")
        assertTrue(barcaEn.any { it.team.name == "بارسلونا" })

        val realFa = WorldTeamDirectory.search("رئال")
        assertTrue(realFa.any { it.team.name == "رئال مادرید" })

        val persepolisFa = WorldTeamDirectory.search("پرسپولیس")
        assertTrue(persepolisFa.any { it.team.name == "پرسپولیس" })

        assertTrue(WorldTeamDirectory.areTeamNamesEquivalent("بارسلونا", "Barcelona"))
        assertTrue(WorldTeamDirectory.areTeamNamesEquivalent("بارسلونا", "FC Barcelona"))
        assertTrue(WorldTeamDirectory.areTeamNamesEquivalent("آرسنال", "ارسنال"))
    }

    @Test
    fun goalEventResolutionNeverReturnsPreviousScorer() {
        val firstGoal = MatchEvent(
            id = "0_21_1",
            time = "21",
            rawTime = 21,
            eventType = 1,
            side = 0,
            description = "گل برای لیورپول",
            strikerName = "محمد صلاح",
            hostScore = 1,
            guestScore = 0
        )
        val secondGoal = MatchEvent(
            id = "1_54_1",
            time = "54",
            rawTime = 54,
            eventType = 1,
            side = 0,
            description = "گل برای لیورپول",
            strikerName = "لوئیس دیاز",
            hostScore = 2,
            guestScore = 0
        )

        val seenAfterFirst = setOf(stableGoalEventKey(firstGoal))

        // Score just became 2-0, but events feed still only contains the 1-0 goal: MUST return null (never Salah!)
        assertNull(
            resolveNewGoalEventForScore(
                events = listOf(firstGoal),
                hostGoals = 2,
                guestGoals = 0,
                scoringSide = 0,
                seenGoalKeys = seenAfterFirst
            )
        )
        // Even if seenGoalKeys was empty (e.g. cold open right before goal #2), stamped 1-0 event MUST be rejected for 2-0!
        assertNull(
            resolveNewGoalEventForScore(
                events = listOf(firstGoal),
                hostGoals = 2,
                guestGoals = 0,
                scoringSide = 0,
                seenGoalKeys = emptySet()
            )
        )

        // Once events feed updates with goal #2, MUST resolve Luis Diaz!
        val resolvedSecond = resolveNewGoalEventForScore(
            events = listOf(firstGoal, secondGoal),
            hostGoals = 2,
            guestGoals = 0,
            scoringSide = 0,
            seenGoalKeys = seenAfterFirst
        )
        assertEquals("لوئیس دیاز", resolvedSecond?.strikerName)

        // When matchResult is null on events, seenGoalKeys still blocks the previous goalscorer
        val firstNoScore = firstGoal.copy(hostScore = null, guestScore = null)
        val secondNoScore = secondGoal.copy(hostScore = null, guestScore = null)
        val seenNoScore = setOf(stableGoalEventKey(firstNoScore))
        assertNull(
            resolveNewGoalEventForScore(
                events = listOf(firstNoScore),
                hostGoals = 2,
                guestGoals = 0,
                scoringSide = 0,
                seenGoalKeys = seenNoScore
            )
        )
        assertEquals(
            "لوئیس دیاز",
            resolveNewGoalEventForScore(
                events = listOf(firstNoScore, secondNoScore),
                hostGoals = 2,
                guestGoals = 0,
                scoringSide = 0,
                seenGoalKeys = seenNoScore
            )?.strikerName
        )
    }

    @Test
    fun beinSplashLottieResourceIsBundledOfflineWithExactTiming() {
        val file = File("src/main/res/raw/bein_splash.json")
        assertTrue("Missing local Lottie splash resource", file.exists())
        val content = file.readText()
        assertTrue("Expected 25 fps", content.contains("\"fr\":25"))
        assertTrue("Expected op=102 (4.08s)", content.contains("\"op\":102"))
        assertTrue("Expected embedded base64 beIN logo", content.contains("\"id\":\"bein_logo\"") && content.contains("data:image/png;base64,"))
        assertTrue("Expected #1c1c1c background solid", content.contains("\"sc\":\"#1c1c1c\""))
    }

    @Test
    fun storyNextPageUrlValidationEnforcesHttpsAndAllowedDomain() {
        assertEquals(
            "https://football360.ir/api/story/feed/?offset=10&limit=10",
            StoryRepository.validateStoryNextPageUrl("https://football360.ir/api/story/feed/?offset=10&limit=10")
        )
        assertEquals(
            "https://api.football360.ir/api/story/feed/?offset=20&limit=10",
            StoryRepository.validateStoryNextPageUrl("https://api.football360.ir/api/story/feed/?offset=20&limit=10")
        )
        assertEquals(
            "https://football360.ir/api/story/feed/?offset=30&limit=10",
            StoryRepository.validateStoryNextPageUrl("/api/story/feed/?offset=30&limit=10")
        )
        // Reject HTTP, untrusted domains, spoofed suffix domains, and protocol-relative URLs
        assertNull(StoryRepository.validateStoryNextPageUrl("http://football360.ir/api/story/feed/?offset=10"))
        assertNull(StoryRepository.validateStoryNextPageUrl("https://evil-football360.ir/api/story/feed/"))
        assertNull(StoryRepository.validateStoryNextPageUrl("https://football360.ir.evil.com/api/story/feed/"))
        assertNull(StoryRepository.validateStoryNextPageUrl("//football360.ir/api/story/feed/"))
        assertNull(StoryRepository.validateStoryNextPageUrl("javascript:alert(1)"))
    }

    @Test
    fun storyFeedUrlBuilderMergesChipQueryParamsCleanly() {
        assertEquals(
            "https://football360.ir/api/story/feed/?offset=0&limit=10",
            StoryRepository.buildStoryFeedUrl(emptyMap())
        )
        val filtered = StoryRepository.buildStoryFeedUrl(
            linkedMapOf("category" to "football", "tag" to "iran")
        )
        assertTrue(filtered.startsWith("https://football360.ir/api/story/feed/?"))
        assertTrue(filtered.contains("offset=0"))
        assertTrue(filtered.contains("limit=10"))
        assertTrue(filtered.contains("category=football"))
        assertTrue(filtered.contains("tag=iran"))
    }
}
