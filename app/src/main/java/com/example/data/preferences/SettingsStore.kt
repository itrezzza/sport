package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BroadcastSource
import com.example.data.model.ConnectionSettings
import com.example.data.model.FavoriteTeam
import com.example.data.model.NotificationSettings
import com.example.data.model.ProxyProtocol
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionProxyConfig
import com.example.data.model.WatchedMatch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "khatebazi_prefs")

class SettingsStore(private val context: Context) {

    private object Keys {
        val SELECTED_SOURCE = stringPreferencesKey("selected_source")
        val CUSTOM_ANTEN_URL = stringPreferencesKey("custom_anten_url")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val NOTIF_ENABLED = booleanPreferencesKey("notif_enabled")
        val NOTIF_KICKOFF = booleanPreferencesKey("notif_kickoff")
        val NOTIF_SCORE_CHANGE = booleanPreferencesKey("notif_score_change")
        val NOTIF_LEAD_MINUTES = intPreferencesKey("notif_lead_minutes")
        val WATCHED_MATCHES_JSON = stringPreferencesKey("watched_matches_json")
        val FAVORITE_TEAMS_JSON = stringPreferencesKey("favorite_teams_json")
        val AUTH_ONBOARDING_COMPLETED = booleanPreferencesKey("auth_onboarding_completed")
        val CHAT_NICKNAME = stringPreferencesKey("chat_nickname")
        val CHAT_AVATAR_ID = stringPreferencesKey("chat_avatar_id")
        val PROFILE_PHOTO_PATH = stringPreferencesKey("profile_photo_path")
        val SUBSCRIPTION_ACTIVE = booleanPreferencesKey("subscription_active")
        val SUBSCRIPTION_PLAN = stringPreferencesKey("subscription_plan")
        val SUBSCRIPTION_ACTIVATED_AT = longPreferencesKey("subscription_activated_at")
        val PROXY_PROTOCOL = stringPreferencesKey("proxy_protocol")
        val PROXY_HOST = stringPreferencesKey("proxy_host")
        val PROXY_PORT = intPreferencesKey("proxy_port")
        val PROXY_USERNAME = stringPreferencesKey("proxy_username")
        val PROXY_PASSWORD = stringPreferencesKey("proxy_password")
        val PROXY_API_REQUESTS = booleanPreferencesKey("proxy_api_requests")
    }

    val settingsFlow: Flow<ConnectionSettings> = context.dataStore.data.map { prefs ->
        val sourceId = prefs[Keys.SELECTED_SOURCE] ?: BroadcastSource.ANTEN.id
        val source = BroadcastSource.entries.firstOrNull { it.id == sourceId } ?: BroadcastSource.ANTEN
        val antenUrl = prefs[Keys.CUSTOM_ANTEN_URL]?.takeIf { it.isNotBlank() }
            ?: BroadcastSource.ANTEN.defaultUrl
        val isDark = prefs[Keys.DARK_THEME] ?: true
        ConnectionSettings(
            selectedSource = source,
            customAntenUrl = antenUrl,
            isDarkTheme = isDark
        )
    }

    val notificationSettingsFlow: Flow<NotificationSettings> = context.dataStore.data.map { prefs ->
        NotificationSettings(
            enabled = prefs[Keys.NOTIF_ENABLED] ?: true,
            notifyOnKickoff = prefs[Keys.NOTIF_KICKOFF] ?: true,
            notifyOnScoreChange = prefs[Keys.NOTIF_SCORE_CHANGE] ?: true,
            kickoffLeadMinutes = prefs[Keys.NOTIF_LEAD_MINUTES] ?: 5
        )
    }

    val watchedMatchesFlow: Flow<Map<String, WatchedMatch>> = context.dataStore.data.map { prefs ->
        decodeWatchedMatches(prefs[Keys.WATCHED_MATCHES_JSON])
    }

    val favoriteTeamsFlow: Flow<List<FavoriteTeam>> = context.dataStore.data.map { prefs ->
        decodeFavoriteTeams(prefs[Keys.FAVORITE_TEAMS_JSON])
    }

    val authOnboardingCompletedFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.AUTH_ONBOARDING_COMPLETED] ?: false
    }

    val chatNicknameFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.CHAT_NICKNAME].orEmpty()
    }

    val chatAvatarIdFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.CHAT_AVATAR_ID].orEmpty().ifBlank { "striker" }
    }

    val profilePhotoPathFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.PROFILE_PHOTO_PATH].orEmpty()
    }

    val subscriptionProxyFlow: Flow<SubscriptionProxyConfig> = context.dataStore.data.map { prefs ->
        SubscriptionProxyConfig(
            isSubscriptionActive = prefs[Keys.SUBSCRIPTION_ACTIVE] ?: false,
            plan = SubscriptionPlan.fromId(prefs[Keys.SUBSCRIPTION_PLAN]),
            activatedAtMs = prefs[Keys.SUBSCRIPTION_ACTIVATED_AT] ?: 0L,
            protocol = ProxyProtocol.fromId(prefs[Keys.PROXY_PROTOCOL]),
            host = prefs[Keys.PROXY_HOST].orEmpty(),
            port = prefs[Keys.PROXY_PORT] ?: 8080,
            username = prefs[Keys.PROXY_USERNAME].orEmpty(),
            password = prefs[Keys.PROXY_PASSWORD].orEmpty(),
            proxyApiRequests = prefs[Keys.PROXY_API_REQUESTS] ?: true
        )
    }

    suspend fun setSelectedSource(source: BroadcastSource) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_SOURCE] = source.id
        }
    }

    suspend fun setCustomAntenUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_ANTEN_URL] = url.trim().ifBlank { BroadcastSource.ANTEN.defaultUrl }
        }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = isDark
        }
    }

    suspend fun updateNotificationSettings(settings: NotificationSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIF_ENABLED] = settings.enabled
            prefs[Keys.NOTIF_KICKOFF] = settings.notifyOnKickoff
            prefs[Keys.NOTIF_SCORE_CHANGE] = settings.notifyOnScoreChange
            prefs[Keys.NOTIF_LEAD_MINUTES] = settings.kickoffLeadMinutes
        }
    }

    suspend fun saveWatchedMatches(matches: Map<String, WatchedMatch>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WATCHED_MATCHES_JSON] = encodeWatchedMatches(matches)
        }
    }

    suspend fun saveFavoriteTeams(teams: List<FavoriteTeam>) {
        context.dataStore.edit { prefs ->
            val arr = JSONArray()
            teams.forEach { t ->
                val obj = JSONObject()
                obj.put("name", t.name)
                obj.put("logoUrl", t.logoUrl)
                obj.put("leagueTitle", t.leagueTitle)
                obj.put("sport", t.sport)
                arr.put(obj)
            }
            prefs[Keys.FAVORITE_TEAMS_JSON] = arr.toString()
        }
    }

    suspend fun setAuthOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTH_ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setChatNickname(nickname: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHAT_NICKNAME] = nickname.trim().take(40)
        }
    }

    suspend fun setChatAvatarId(avatarId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHAT_AVATAR_ID] = avatarId.trim().take(32).ifBlank { "striker" }
        }
    }

    suspend fun setProfilePhotoPath(path: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PROFILE_PHOTO_PATH] = path.trim()
        }
    }

    suspend fun saveSubscriptionProxyConfig(config: SubscriptionProxyConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SUBSCRIPTION_ACTIVE] = config.isSubscriptionActive
            prefs[Keys.SUBSCRIPTION_PLAN] = config.plan.id
            prefs[Keys.SUBSCRIPTION_ACTIVATED_AT] = config.activatedAtMs
            prefs[Keys.PROXY_PROTOCOL] = config.protocol.id
            prefs[Keys.PROXY_HOST] = config.host.trim()
            prefs[Keys.PROXY_PORT] = config.port.coerceIn(1, 65535)
            prefs[Keys.PROXY_USERNAME] = config.username.trim()
            prefs[Keys.PROXY_PASSWORD] = config.password
            prefs[Keys.PROXY_API_REQUESTS] = config.proxyApiRequests
        }
    }

    private fun encodeWatchedMatches(map: Map<String, WatchedMatch>): String {
        val array = JSONArray()
        map.values.forEach { m ->
            val obj = JSONObject()
            obj.put("id", m.id)
            obj.put("hostName", m.hostName)
            obj.put("guestName", m.guestName)
            obj.put("leagueTitle", m.leagueTitle)
            obj.put("startOnUtc", m.startOnUtc)
            if (m.lastHostGoals != null) obj.put("lastHostGoals", m.lastHostGoals)
            if (m.lastGuestGoals != null) obj.put("lastGuestGoals", m.lastGuestGoals)
            obj.put("wasLive", m.wasLive)
            obj.put("wasFinished", m.wasFinished)
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeWatchedMatches(raw: String?): Map<String, WatchedMatch> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val array = JSONArray(raw)
            val map = linkedMapOf<String, WatchedMatch>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                if (id.isBlank()) continue
                map[id] = WatchedMatch(
                    id = id,
                    hostName = obj.optString("hostName", "میزبان"),
                    guestName = obj.optString("guestName", "میهمان"),
                    leagueTitle = obj.optString("leagueTitle", "مسابقه"),
                    startOnUtc = obj.optString("startOnUtc", ""),
                    lastHostGoals = if (obj.has("lastHostGoals") && !obj.isNull("lastHostGoals")) obj.optInt("lastHostGoals") else null,
                    lastGuestGoals = if (obj.has("lastGuestGoals") && !obj.isNull("lastGuestGoals")) obj.optInt("lastGuestGoals") else null,
                    wasLive = obj.optBoolean("wasLive", false),
                    wasFinished = obj.optBoolean("wasFinished", false)
                )
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun decodeFavoriteTeams(raw: String?): List<FavoriteTeam> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<FavoriteTeam>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                if (name.isBlank()) continue
                list.add(
                    FavoriteTeam(
                        name = name,
                        logoUrl = obj.optString("logoUrl", ""),
                        leagueTitle = obj.optString("leagueTitle", ""),
                        sport = obj.optInt("sport", 1)
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}
