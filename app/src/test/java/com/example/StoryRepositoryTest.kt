package com.example

import com.example.data.network.StoryRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StoryRepositoryTest {

    @Test
    fun storyJsonParsersHandleResultsDataResultNullablesUnknownFieldsAndChips() {
        val feedJson = """
            {
              "lite_mode": true,
              "next_page": "https://football360.ir/api/story/feed/?offset=10&limit=10&cursor=abc",
              "unknown_top_level": 999,
              "results": [
                {
                  "id": 101,
                  "description": "<p>متن <b>استوری</b> اول</p>",
                  "clean_description": "متن استوری اول",
                  "image": "https://cdn.football360.ir/img/story1.jpg",
                  "created_at": "1405/09/10 18:30",
                  "category": {"id": 5, "title": "فوتبال اروپا"},
                  "story_type": "video",
                  "post_id": 5521,
                  "comment_count": 12,
                  "extra_unknown_field": {"a": 1},
                  "video": {
                    "file": "https://cdn.football360.ir/vid/clip1.mp4",
                    "cover_image": "https://cdn.football360.ir/img/cover1.jpg",
                    "thumbnail": "https://cdn.football360.ir/img/thumb1.jpg",
                    "duration": 95,
                    "title": "گل دیدنی در دقیقه ۹۰",
                    "unknown_video_prop": true
                  }
                },
                {
                  "id": "102",
                  "description": "<p>متن <b>HTML</b> بدون clean</p>",
                  "clean_description": null,
                  "image": null,
                  "video": null
                }
              ]
            }
        """.trimIndent()

        val page = StoryRepository.parseStoryFeedJson(feedJson)
        assertEquals(true, page.liteMode)
        assertEquals("https://football360.ir/api/story/feed/?offset=10&limit=10&cursor=abc", page.nextPage)
        assertEquals(2, page.items.size)
        val first = page.items[0]
        assertEquals("101", first.id)
        assertEquals("متن استوری اول", first.displayText)
        assertEquals("فوتبال اروپا", first.category)
        assertEquals(12, first.commentCount)
        assertTrue(first.hasVideo)
        assertEquals("https://cdn.football360.ir/vid/clip1.mp4", first.playableVideoUrl)
        assertEquals(95, first.video?.durationSeconds)
        assertEquals("۰۱:۳۵", StoryRepository.formatDurationPersian(first.video?.durationSeconds))

        val second = page.items[1]
        assertEquals("102", second.id)
        assertFalse(second.hasVideo)
        assertEquals("متن HTML بدون clean", second.displayText)

        // Alternative envelope keys: "data" and "result" + rejecting unsafe next_page
        val altDataJson = """{"data": [{"id": "d1", "clean_description": "آیتم دیتا"}], "next_page": "http://insecure.example.com/page=2"}"""
        val altDataPage = StoryRepository.parseStoryFeedJson(altDataJson)
        assertEquals(1, altDataPage.items.size)
        assertEquals("d1", altDataPage.items[0].id)
        assertNull(altDataPage.nextPage)

        val altResultJson = """{"result": [{"id": "r1", "clean_description": "آیتم ریزالت"}]}"""
        val altResultPage = StoryRepository.parseStoryFeedJson(altResultJson)
        assertEquals(1, altResultPage.items.size)
        assertEquals("r1", altResultPage.items[0].id)

        // Chips parsing supporting object/query-string params, excluding «گزارش میدان», «لایو ۳۶۰ / 360», and duplicate «همه»
        val chipsJson = """
            {
              "results": [
                {"id": "c_all", "title": "همه", "query_params": {}},
                {"id": "c1", "title": "فوتبال ایران", "query_params": {"league": "iran", "type": "video"}},
                {"id": "c_field", "title": "گزارش میدان", "query_params": {"type": "field_report"}},
                {"id": "c_live_fa", "title": "لایو ۳۶۰", "query_params": {"type": "live_360"}},
                {"id": "c_live_en", "title": "لایو 360", "query_params": {"type": "live360"}},
                {"id": "c2", "title": "اروپا", "query_params": "?league=europe&featured=true"}
              ]
            }
        """.trimIndent()
        val chips = StoryRepository.parseStoryChipsJson(chipsJson)
        assertEquals(2, chips.size)
        assertEquals("فوتبال ایران", chips[0].title)
        assertEquals(mapOf("league" to "iran", "type" to "video"), chips[0].queryParams)
        assertEquals("اروپا", chips[1].title)
        assertEquals(mapOf("league" to "europe", "featured" to "true"), chips[1].queryParams)

        // Ensure stories categorized as «گزارش میدان» or «لایو ۳۶۰ / 360» are also filtered out
        val fieldFeedJson = """
            {
              "results": [
                {"id": "s_ok", "category": "فوتبال اروپا", "clean_description": "استوری عادی"},
                {"id": "s_drop", "category": "گزارش میدان", "clean_description": "باید حذف شود"},
                {"id": "s_drop_live", "category": "لایو ۳۶۰", "clean_description": "باید حذف شود"}
              ]
            }
        """.trimIndent()
        val filteredFeed = StoryRepository.parseStoryFeedJson(fieldFeedJson)
        assertEquals(listOf("s_ok"), filteredFeed.items.map { it.id })
    }
}
