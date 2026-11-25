package com.example

import com.example.data.model.BroadcastProgram
import com.example.data.model.BroadcastSource
import com.example.data.model.LeagueGroup
import com.example.data.model.MatchGoals
import com.example.data.model.MatchSummary
import com.example.data.model.TeamInfo
import com.example.data.network.SportsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
