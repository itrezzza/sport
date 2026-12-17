package com.example.data.network

import androidx.core.text.HtmlCompat
import com.example.data.model.StoryChip
import com.example.data.model.StoryFeedPage
import com.example.data.model.StoryItem
import com.example.data.model.StoryVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException

class StoryApiException(
    val httpCode: Int? = null,
    override val message: String,
    cause: Throwable? = null
) : IOException(message, cause)

class StoryRepository(
    // Strictly uses default platform TLS/SSL verification — never disables certificate validation
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {

    suspend fun fetchStoryChips(): List<StoryChip> = withContext(Dispatchers.IO) {
        val raw = executeStrictGet(STORY_CHIPS_URL)
        parseStoryChipsJson(raw)
    }

    suspend fun fetchStoryFeed(url: String): StoryFeedPage = withContext(Dispatchers.IO) {
        val validatedUrl = validateStoryNextPageUrl(url)
            ?: throw StoryApiException(
                message = "آدرس دریافت استوری نامعتبر است (فقط HTTPS روی دامنهٔ football360.ir مجاز است)."
            )
        val raw = executeStrictGet(validatedUrl)
        parseStoryFeedJson(raw)
    }

    private fun executeStrictGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", STORY_ACCEPT_HEADER)
            .header("Accept-Language", "fa-IR,fa;q=0.9,en-US;q=0.8,en;q=0.7")
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            )
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                val code = response.code
                if (!response.isSuccessful) {
                    val serverDetail = extractServerErrorDetail(body)
                    val msg = when (code) {
                        401 -> buildString {
                            append("احراز هویت لازم است (کد ۴۰۱): سرور برای دسترسی به استوری‌ها نیاز به ورود یا توکن معتبر دارد.")
                            if (serverDetail.isNotBlank()) append(" ($serverDetail)")
                        }
                        403 -> buildString {
                            append("دسترسی غیرمجاز یا مسدود شده است (کد ۴۰۳): سرور اجازهٔ دریافت این بخش را نداد.")
                            if (serverDetail.isNotBlank()) append(" ($serverDetail)")
                        }
                        404 -> "مسیر استوری در سرور پیدا نشد (کد ۴۰۴)."
                        in 500..599 -> buildString {
                            append("خطای داخلی سرور (کد ${SportsRepository.toPersianDigits(code)}).")
                            if (serverDetail.isNotBlank()) append(" $serverDetail")
                        }
                        else -> buildString {
                            append("خطا در دریافت اطلاعات از سرور (کد ${SportsRepository.toPersianDigits(code)}).")
                            if (serverDetail.isNotBlank()) append(" $serverDetail")
                        }
                    }
                    throw StoryApiException(httpCode = code, message = msg)
                }

                val trimmed = body.trimStart()
                if (trimmed.isEmpty()) {
                    throw StoryApiException(httpCode = code, message = "سرور پاسخ خالی برگرداند.")
                }
                if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
                    throw StoryApiException(
                        httpCode = code,
                        message = "پاسخ سرور در قالب JSON معتبر نبود (احتمالاً صفحهٔ محدودیت یا خطا برگردانده شده است)."
                    )
                }
                return body
            }
        } catch (e: StoryApiException) {
            throw e
        } catch (e: SSLHandshakeException) {
            throw StoryApiException(
                message = "خطا در handshake امنیتی TLS با سرور: ${e.localizedMessage ?: "اتصال امن برقرار نشد."}",
                cause = e
            )
        } catch (e: SSLException) {
            throw StoryApiException(
                message = "خطای امنیتی TLS/SSL هنگام اتصال به سرور: ${e.localizedMessage ?: "گواهی یا اتصال نامعتبر است."}",
                cause = e
            )
        } catch (e: SocketTimeoutException) {
            throw StoryApiException(
                message = "زمان اتصال یا TLS handshake با سرور به پایان رسید (Timeout). لطفاً دوباره تلاش کن.",
                cause = e
            )
        } catch (e: UnknownHostException) {
            throw StoryApiException(
                message = "دسترسی به دامنهٔ سرور ممکن نیست؛ اتصال اینترنت را بررسی کن.",
                cause = e
            )
        } catch (e: ConnectException) {
            throw StoryApiException(
                message = "اتصال به سرور برقرار نشد؛ ممکن است دسترسی شبکه محدود باشد.",
                cause = e
            )
        } catch (e: IOException) {
            throw StoryApiException(
                message = "خطای شبکه هنگام اتصال به سرور: ${e.localizedMessage ?: "ارتباط قطع شد."}",
                cause = e
            )
        }
    }

    companion object {
        const val STORY_FEED_BASE_URL = "https://football360.ir/api/story/feed/?offset=0&limit=10"
        const val STORY_CHIPS_URL = "https://football360.ir/api/cms/v2/chips/story/items/"
        const val STORY_ACCEPT_HEADER = "application/json; version=1.0"
        private const val STORY_HOST = "football360.ir"

        /**
         * Validates that a feed or next_page URL uses strictly HTTPS and points to football360.ir
         * (or a valid subdomain). Rejects HTTP, protocol-relative URLs, and untrusted hosts.
         */
        fun validateStoryNextPageUrl(rawUrl: String?): String? {
            val trimmed = rawUrl?.trim().orEmpty()
            if (trimmed.isBlank()) return null

            val candidate = when {
                trimmed.startsWith("//") -> return null
                trimmed.startsWith("/") -> "https://$STORY_HOST$trimmed"
                else -> trimmed
            }

            val parsed = candidate.toHttpUrlOrNull() ?: return null
            if (!parsed.isHttps || !parsed.scheme.equals("https", ignoreCase = true)) {
                return null
            }
            val host = parsed.host.lowercase(Locale.US)
            val isAllowedHost = host == STORY_HOST || host.endsWith(".$STORY_HOST")
            if (!isAllowedHost) return null
            return parsed.toString()
        }

        /**
         * Builds the initial page URL from the base feed endpoint while appending the selected chip's
         * query_params cleanly and restarting pagination from the beginning.
         */
        fun buildStoryFeedUrl(chipQueryParams: Map<String, String>): String {
            val base = STORY_FEED_BASE_URL.toHttpUrlOrNull()
                ?: return STORY_FEED_BASE_URL
            if (chipQueryParams.isEmpty()) return base.toString()

            val builder = base.newBuilder()
            for ((rawKey, rawValue) in chipQueryParams) {
                val key = rawKey.trim()
                val value = rawValue.trim()
                if (key.isBlank() || value.isBlank()) continue
                builder.removeAllQueryParameters(key)
                builder.addQueryParameter(key, value)
            }
            return builder.build().toString()
        }

        fun validateSafeMediaUrl(rawUrl: String?): String? {
            val trimmed = rawUrl?.trim().orEmpty()
            if (trimmed.isBlank()) return null
            val candidate = when {
                trimmed.startsWith("//") -> "https:$trimmed"
                trimmed.startsWith("/") -> "https://$STORY_HOST$trimmed"
                else -> trimmed
            }
            val parsed = candidate.toHttpUrlOrNull() ?: return null
            if (!parsed.isHttps) return null
            return parsed.toString()
        }

        fun parseStoryFeedJson(raw: String): StoryFeedPage {
            val parsed = runCatching { JSONTokener(raw).nextValue() }.getOrNull()
                ?: throw StoryApiException(message = "ساختار JSON پاسخ استوری قابل خواندن نبود.")

            return when (parsed) {
                is JSONArray -> {
                    StoryFeedPage(
                        items = parseStoryItemsArray(parsed),
                        nextPage = null,
                        liteMode = null
                    )
                }
                is JSONObject -> {
                    val nestedDataObj = parsed.optJSONObject("data")
                    val itemsArray = parsed.optJSONArray("results")
                        ?: parsed.optJSONArray("data")
                        ?: parsed.optJSONArray("result")
                        ?: nestedDataObj?.optJSONArray("results")
                        ?: nestedDataObj?.optJSONArray("items")
                        ?: nestedDataObj?.optJSONArray("result")
                        ?: JSONArray()

                    val rawNextPage = optNullableString(parsed, "next_page")
                        ?: optNullableString(nestedDataObj, "next_page")
                        ?: optNullableString(parsed, "next")
                        ?: optNullableString(nestedDataObj, "next")

                    val validatedNextPage = validateStoryNextPageUrl(rawNextPage)

                    val liteMode = when {
                        parsed.has("lite_mode") && !parsed.isNull("lite_mode") -> parsed.optBoolean("lite_mode")
                        nestedDataObj != null && nestedDataObj.has("lite_mode") && !nestedDataObj.isNull("lite_mode") ->
                            nestedDataObj.optBoolean("lite_mode")
                        else -> null
                    }

                    StoryFeedPage(
                        items = parseStoryItemsArray(itemsArray),
                        nextPage = validatedNextPage,
                        liteMode = liteMode
                    )
                }
                else -> throw StoryApiException(message = "فرمت پاسخ استوری ناشناخته است.")
            }
        }

        fun parseStoryChipsJson(raw: String): List<StoryChip> {
            val parsed = runCatching { JSONTokener(raw).nextValue() }.getOrNull()
                ?: throw StoryApiException(message = "ساختار JSON فیلترهای استوری قابل خواندن نبود.")

            val array = when (parsed) {
                is JSONArray -> parsed
                is JSONObject -> {
                    val nestedData = parsed.optJSONObject("data")
                    parsed.optJSONArray("results")
                        ?: parsed.optJSONArray("data")
                        ?: parsed.optJSONArray("result")
                        ?: parsed.optJSONArray("items")
                        ?: nestedData?.optJSONArray("results")
                        ?: nestedData?.optJSONArray("items")
                        ?: JSONArray()
                }
                else -> JSONArray()
            }

            val chips = mutableListOf<StoryChip>()
            val seenIds = mutableSetOf<String>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val title = optNullableString(obj, "title")
                    ?: optNullableString(obj, "name")
                    ?: optNullableString(obj, "label")
                    ?: continue
                val id = optNullableString(obj, "id")
                    ?: optNullableString(obj, "slug")
                    ?: "chip_$i"
                val slug = optNullableString(obj, "slug")
                // Exclude «گزارش میدان» and «لایو ۳۶۰ / 360», and avoid duplicating our canonical «همه» chip
                if (isExcludedStoryChipTitle(title) || isExcludedStoryChipTitle(slug) || isAllStoryChipTitle(title)) continue
                if (!seenIds.add(id)) continue

                val queryParams = parseQueryParams(
                    obj.opt("query_params")
                        ?: obj.opt("queryParams")
                        ?: obj.opt("params")
                        ?: obj.opt("filters")
                )
                chips.add(
                    StoryChip(
                        id = id,
                        title = title,
                        queryParams = queryParams
                    )
                )
            }
            return chips
        }

        fun normalizePersianLabel(text: String?): String =
            text.orEmpty()
                .replace('ي', 'ی')
                .replace('ك', 'ک')
                .replace('ۀ', 'ه')
                .replace('ة', 'ه')
                .replace('\u200C', ' ')
                .replace('۰', '0').replace('۱', '1').replace('۲', '2').replace('۳', '3').replace('۴', '4')
                .replace('۵', '5').replace('۶', '6').replace('۷', '7').replace('۸', '8').replace('۹', '9')
                .replace('٠', '0').replace('١', '1').replace('٢', '2').replace('٣', '3').replace('٤', '4')
                .replace('٥', '5').replace('٦', '6').replace('٧', '7').replace('٨', '8').replace('٩', '9')
                .lowercase(Locale.US)
                .replace(Regex("[_\\-]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()

        fun isExcludedStoryChipTitle(title: String?): Boolean {
            val norm = normalizePersianLabel(title)
            if (norm.isBlank()) return false
            val compact = norm.replace(" ", "")
            return norm.contains("گزارش میدان") ||
                ((norm.contains("لایو") || norm.contains("live") || norm.contains("پخش زنده")) &&
                    (norm.contains("360") || compact.contains("360"))) ||
                compact.contains("لایو360") ||
                compact.contains("live360")
        }

        fun isAllStoryChipTitle(title: String?): Boolean {
            val norm = normalizePersianLabel(title)
            return norm == "همه" || norm == "همه استوری ها" || norm == "همه مطالب"
        }

        private fun parseStoryItemsArray(array: JSONArray): List<StoryItem> {
            val out = mutableListOf<StoryItem>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = optNullableString(obj, "id")
                    ?: optNullableString(obj, "post_id")
                    ?: "story_${i}_${obj.toString().hashCode()}"

                val rawDescription = optNullableString(obj, "description")
                val cleanDescription = optNullableString(obj, "clean_description")
                    ?: rawDescription?.let { stripHtmlSafely(it) }

                val imageUrl = extractFlexibleMediaUrl(obj.opt("image"))
                val createdAt = optNullableString(obj, "created_at")
                val category = extractFlexibleLabel(obj.opt("category"))
                val storyType = optNullableString(obj, "story_type")
                if (isExcludedStoryChipTitle(category) || isExcludedStoryChipTitle(storyType)) continue
                val postId = optNullableString(obj, "post_id")
                val commentCount = optNullableInt(obj, "comment_count")
                val video = parseStoryVideo(obj.optJSONObject("video"))

                out.add(
                    StoryItem(
                        id = id,
                        description = rawDescription,
                        cleanDescription = cleanDescription,
                        image = imageUrl,
                        createdAt = createdAt,
                        category = category,
                        storyType = storyType,
                        postId = postId,
                        commentCount = commentCount,
                        video = video
                    )
                )
            }
            return out
        }

        private fun parseStoryVideo(videoObj: JSONObject?): StoryVideo? {
            if (videoObj == null) return null
            val fileUrl = validateSafeMediaUrl(extractFlexibleMediaUrl(videoObj.opt("file")))
            val coverImage = extractFlexibleMediaUrl(videoObj.opt("cover_image"))
            val thumbnail = extractFlexibleMediaUrl(videoObj.opt("thumbnail"))
            val duration = parseDurationSeconds(videoObj.opt("duration"))
            val title = optNullableString(videoObj, "title")

            if (fileUrl == null && coverImage == null && thumbnail == null && title == null) {
                return null
            }
            return StoryVideo(
                file = fileUrl,
                coverImage = coverImage,
                thumbnail = thumbnail,
                durationSeconds = duration,
                title = title
            )
        }

        private fun parseQueryParams(raw: Any?): Map<String, String> {
            if (raw == null || raw === JSONObject.NULL) return emptyMap()
            val result = linkedMapOf<String, String>()
            when (raw) {
                is JSONObject -> {
                    val keys = raw.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()?.trim().orEmpty()
                        if (key.isBlank() || raw.isNull(key)) continue
                        when (val value = raw.opt(key)) {
                            is JSONArray -> {
                                val joined = buildList {
                                    for (idx in 0 until value.length()) {
                                        val item = value.opt(idx)
                                        if (item != null && item !== JSONObject.NULL) {
                                            val text = item.toString().trim()
                                            if (text.isNotBlank()) add(text)
                                        }
                                    }
                                }.joinToString(",")
                                if (joined.isNotBlank()) result[key] = joined
                            }
                            else -> {
                                val text = value?.toString()?.trim().orEmpty()
                                if (text.isNotBlank() && !text.equals("null", ignoreCase = true)) {
                                    result[key] = text
                                }
                            }
                        }
                    }
                }
                is JSONArray -> {
                    for (idx in 0 until raw.length()) {
                        val entry = raw.optJSONObject(idx) ?: continue
                        val key = (optNullableString(entry, "key") ?: optNullableString(entry, "name")).orEmpty()
                        val value = optNullableString(entry, "value").orEmpty()
                        if (key.isNotBlank() && value.isNotBlank()) {
                            result[key] = value
                        }
                    }
                }
                is String -> {
                    val cleaned = raw.trim().removePrefix("?")
                    if (cleaned.isNotBlank()) {
                        cleaned.split('&').forEach { pair ->
                            if (pair.isBlank()) return@forEach
                            val eq = pair.indexOf('=')
                            if (eq > 0) {
                                val key = runCatching {
                                    URLDecoder.decode(pair.substring(0, eq), "UTF-8")
                                }.getOrDefault(pair.substring(0, eq)).trim()
                                val value = runCatching {
                                    URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
                                }.getOrDefault(pair.substring(eq + 1)).trim()
                                if (key.isNotBlank() && value.isNotBlank()) {
                                    result[key] = value
                                }
                            }
                        }
                    }
                }
            }
            return result
        }

        private fun extractFlexibleMediaUrl(raw: Any?): String? {
            if (raw == null || raw === JSONObject.NULL) return null
            val candidate = when (raw) {
                is String -> raw
                is JSONObject -> {
                    optNullableString(raw, "url")
                        ?: optNullableString(raw, "file")
                        ?: optNullableString(raw, "image")
                        ?: optNullableString(raw, "original")
                        ?: optNullableString(raw, "medium")
                        ?: optNullableString(raw, "src")
                }
                else -> null
            }
            return validateSafeMediaUrl(candidate)
        }

        private fun extractFlexibleLabel(raw: Any?): String? {
            if (raw == null || raw === JSONObject.NULL) return null
            return when (raw) {
                is String -> raw.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                is JSONObject -> {
                    optNullableString(raw, "title")
                        ?: optNullableString(raw, "name")
                        ?: optNullableString(raw, "label")
                        ?: optNullableString(raw, "slug")
                }
                else -> raw.toString().trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            }
        }

        private fun parseDurationSeconds(raw: Any?): Int? {
            if (raw == null || raw === JSONObject.NULL) return null
            return when (raw) {
                is Number -> raw.toInt().takeIf { it >= 0 }
                is String -> {
                    val trimmed = raw.trim()
                    trimmed.toDoubleOrNull()?.toInt()?.takeIf { it >= 0 } ?: run {
                        val parts = trimmed.split(':').mapNotNull { it.trim().toIntOrNull() }
                        when (parts.size) {
                            2 -> parts[0] * 60 + parts[1]
                            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
                            else -> null
                        }
                    }
                }
                else -> null
            }
        }

        private fun optNullableString(obj: JSONObject?, key: String): String? {
            if (obj == null || !obj.has(key) || obj.isNull(key)) return null
            val value = obj.opt(key)?.toString()?.trim().orEmpty()
            return if (value.isBlank() || value.equals("null", ignoreCase = true)) null else value
        }

        private fun optNullableInt(obj: JSONObject?, key: String): Int? {
            if (obj == null || !obj.has(key) || obj.isNull(key)) return null
            val raw = obj.opt(key)
            return when (raw) {
                is Number -> raw.toInt()
                is String -> raw.trim().toIntOrNull()
                else -> null
            }
        }

        private fun stripHtmlSafely(raw: String): String {
            val text = runCatching {
                HtmlCompat.fromHtml(raw, HtmlCompat.FROM_HTML_MODE_COMPACT).toString()
            }.getOrElse {
                raw.replace(Regex("<[^>]+>"), " ")
            }
            return text.replace(Regex("\\s+"), " ").trim()
        }

        private fun extractServerErrorDetail(body: String): String {
            val trimmed = body.trim()
            if (!trimmed.startsWith("{")) return ""
            return runCatching {
                val obj = JSONObject(trimmed)
                optNullableString(obj, "detail")
                    ?: optNullableString(obj, "message")
                    ?: optNullableString(obj, "error")
                    ?: ""
            }.getOrDefault("")
        }

        fun formatDurationPersian(seconds: Int?): String {
            if (seconds == null || seconds <= 0) return ""
            val mins = seconds / 60
            val secs = seconds % 60
            val raw = String.format(Locale.US, "%02d:%02d", mins, secs)
            return SportsRepository.toPersianDigits(raw)
        }
    }
}
